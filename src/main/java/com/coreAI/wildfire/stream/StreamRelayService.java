package com.coreAI.wildfire.stream;

import com.coreAI.wildfire.camera.CameraRepository;
import com.coreAI.wildfire.common.error.NotFoundException;
import com.coreAI.wildfire.common.error.ServiceUnavailableException;
import com.coreAI.wildfire.common.error.TooManyRequestsException;
import com.coreAI.wildfire.flask.FlaskProperties;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.web.servlet.mvc.method.annotation.StreamingResponseBody;

import java.io.IOException;
import java.io.OutputStream;
import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicInteger;

/**
 * Canlı yayın: izleyici sınırlarını uygular, kameranın aktarıcısına bağlanır ve kareleri telefona yazar.
 */
@Service
public class StreamRelayService {

    private static final Logger log = LoggerFactory.getLogger(StreamRelayService.class);

    /** Telefona giden yayının ayracı. Content-Type: multipart/x-mixed-replace; boundary=frame */
    public static final String BOUNDARY = "frame";
    private static final Duration LIMIT_RETRY_AFTER = Duration.ofSeconds(5);

    private final StreamProperties props;
    private final FlaskProperties flaskProps;
    private final CameraRepository cameraRepository;

    private final Map<Integer, CameraRelay> relays = new ConcurrentHashMap<>();
    private final AtomicInteger totalViewers = new AtomicInteger();
    private final Map<String, Integer> viewersPerUser = new ConcurrentHashMap<>();

    public StreamRelayService(StreamProperties props, FlaskProperties flaskProps, CameraRepository cameraRepository) {
        this.props = props;
        this.flaskProps = flaskProps;
        this.cameraRepository = cameraRepository;
    }

    /**
     * Yayını hazırlar: ilk kare gelene kadar (en fazla firstFrameTimeout) bekler, böylece Flask kapalıysa
     * telefon boş bir yayın yerine düzgün bir 503 alır. Dönen gövdeyi Spring ayrı bir thread'de çalıştırır.
     */
    public StreamingResponseBody open(int cameraId, String username) {
        if (!cameraRepository.existsByIdAndActiveTrue(cameraId)) {
            throw new NotFoundException("Camera not found");
        }
        Viewer viewer = reserve(username);
        CameraRelay relay = relays.computeIfAbsent(cameraId,
                id -> new CameraRelay(id, feedUri(id), props));   // kamera başına bir aktarıcı, ilk istekte
        relay.addViewer();
        Runnable release = () -> {
            relay.removeViewer();
            viewer.release();
        };

        CameraRelay.Frame first = awaitQuietly(relay, 0, props.firstFrameTimeout());
        if (first == null) {
            release.run();
            throw new ServiceUnavailableException("Camera stream is unavailable",
                    "No frame from Flask for camera " + cameraId + " within " + props.firstFrameTimeout());
        }
        log.debug("{} started watching camera {}", username, cameraId);

        return out -> {
            try {
                pump(relay, first, out);
            } finally {
                release.run();
                log.debug("{} stopped watching camera {}", username, cameraId);
            }
        };
    }

    /** Kareleri sırayla yazar. Süre dolunca ya da Flask susunca düzgünce biter; telefon koparsa sessizce biter. */
    private void pump(CameraRelay relay, CameraRelay.Frame first, OutputStream out) {
        long deadline = System.nanoTime() + props.maxDuration().toNanos();
        CameraRelay.Frame frame = first;
        try {
            while (frame != null) {
                writePart(out, frame.jpeg());
                if (System.nanoTime() > deadline) {
                    break;   // en fazla maxDuration: uygulama yeniden bağlanırken token tekrar kontrol edilir
                }
                frame = awaitQuietly(relay, frame.seq(), props.readTimeout());   // null = Flask sustu
            }
        } catch (IOException e) {
            // Telefon bağlantıyı kapattı (ekrandan çıkıldı, ağ koptu). Hata değil, normal bitiş.
        }
    }

    // Kendi yayınımızda her parçaya Content-Length koyuyoruz: telefon kareyi işaret aramadan, tam boyuyla okur
    private static void writePart(OutputStream out, byte[] jpeg) throws IOException {
        String header = "--" + BOUNDARY + "\r\n"
                + "Content-Type: image/jpeg\r\n"
                + "Content-Length: " + jpeg.length + "\r\n\r\n";
        out.write(header.getBytes(StandardCharsets.US_ASCII));
        out.write(jpeg);
        out.write("\r\n".getBytes(StandardCharsets.US_ASCII));
        out.flush();   // tampon dolmasını bekleme, kareyi hemen gönder
    }

    private static CameraRelay.Frame awaitQuietly(CameraRelay relay, long afterSeq, Duration timeout) {
        try {
            return relay.awaitFrameAfter(afterSeq, timeout);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            return null;
        }
    }

    // Adresi kendimiz kuruyoruz (id bir sayı): JSON'daki stream_url'e güvenmiyoruz (SSRF koruması)
    private URI feedUri(int cameraId) {
        String base = flaskProps.baseUrl().replaceAll("/+$", "");
        return URI.create(base + "/video_feed/" + cameraId);
    }

    // --- İzleyici sınırları ---

    private Viewer reserve(String username) {
        if (totalViewers.incrementAndGet() > props.maxViewers()) {
            totalViewers.decrementAndGet();
            throw new TooManyRequestsException(LIMIT_RETRY_AFTER, "Too many camera streams are open, try again later",
                    "Global stream limit " + props.maxViewers() + " reached");
        }
        // merge: kullanıcının sayacını atomik olarak 1 artırır (yoksa 1 ile başlatır)
        if (viewersPerUser.merge(username, 1, Integer::sum) > props.maxViewersPerUser()) {
            decrementUser(username);
            totalViewers.decrementAndGet();
            throw new TooManyRequestsException(LIMIT_RETRY_AFTER, "You have too many camera streams open",
                    "User " + username + " reached the stream limit " + props.maxViewersPerUser());
        }
        return new Viewer(username);
    }

    private void decrementUser(String username) {
        viewersPerUser.computeIfPresent(username, (name, count) -> count == 1 ? null : count - 1);   // 0 olunca sil
    }

    /** Ayrılan bir yayın hakkı; release() kaç kez çağrılırsa çağrılsın bir kez geri verir. */
    private final class Viewer {
        private final String username;
        private final AtomicBoolean released = new AtomicBoolean();

        Viewer(String username) {
            this.username = username;
        }

        void release() {
            if (released.compareAndSet(false, true)) {
                decrementUser(username);
                totalViewers.decrementAndGet();
            }
        }
    }
}
