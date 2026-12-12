package com.coreAI.wildfire.stream;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.IOException;
import java.io.InputStream;
import java.net.HttpURLConnection;
import java.net.URI;
import java.time.Duration;

/**
 * Bir kameranın paylaşılan aktarıcısı: Flask'a TEK bağlantı açar, kareleri ayıklar ve son kareyi tutar.
 * Kaç kişi izlerse izlesin Flask'a bu kamera için tek bağlantı gider.
 *
 * Yaşam döngüsü: ilk izleyici gelince okuyucu thread başlar, son izleyici gidince Flask bağlantısı kapanır.
 * Her izleyici kendi hızında "son kareyi" alır: yavaş telefon kare atlar ama hep güncel görüntüyü görür
 * (düz boruda olduğu gibi gecikme birikmez).
 */
final class CameraRelay {

    private static final Logger log = LoggerFactory.getLogger(CameraRelay.class);
    private static final Duration RETRY_DELAY = Duration.ofSeconds(1);

    /** Bir kare + sıra numarası (izleyici "bundan yenisini ver" diyebilsin diye). */
    record Frame(long seq, byte[] jpeg) {}

    private final int cameraId;
    private final URI feedUri;
    private final StreamProperties props;

    // Aşağıdaki dört alan sadece "lock" tutulurken okunur/yazılır: okuyucu thread ile izleyici thread'leri
    // aynı anda erişiyor. wait/notifyAll de bu kilit üzerinden: izleyiciler yeni kare gelene kadar uyur.
    private final Object lock = new Object();
    private int viewers;
    private Upstream upstream;  // null = Flask'a bağlı değiliz
    private Frame latest;
    private long lastSeq;       // hiç geri sayılmaz (bağlantı yenilense de)

    CameraRelay(int cameraId, URI feedUri, StreamProperties props) {
        this.cameraId = cameraId;
        this.feedUri = feedUri;
        this.props = props;
    }

    void addViewer() {
        synchronized (lock) {
            viewers++;
            if (upstream == null) {
                upstream = new Upstream();
                // Bloklayan okuma yapacak, uzun yaşayan tek bir thread: havuz yerine kendi thread'i.
                // daemon: Spring kapanırken bu thread uygulamanın kapanmasını engellemesin
                Thread.ofPlatform().daemon().name("relay-camera-" + cameraId).start(upstream);
            }
        }
    }

    void removeViewer() {
        Upstream toStop = null;
        synchronized (lock) {
            viewers--;
            if (viewers == 0 && upstream != null) {
                toStop = upstream;
                upstream = null;
                latest = null;   // eski kare bir sonraki izleyiciye gösterilmesin
            }
        }
        if (toStop != null) {
            toStop.stop();   // kilidin dışında: soket kapatmak yavaş olabilir, kimseyi bekletmesin
        }
    }

    /**
     * seq numarası afterSeq'ten büyük bir kare gelene kadar bekler.
     * @return yeni kare; timeout içinde gelmezse null
     */
    Frame awaitFrameAfter(long afterSeq, Duration timeout) throws InterruptedException {
        long deadline = System.nanoTime() + timeout.toNanos();
        synchronized (lock) {
            while (latest == null || latest.seq() <= afterSeq) {
                long remainingMs = (deadline - System.nanoTime()) / 1_000_000;
                if (remainingMs <= 0) {
                    return null;
                }
                lock.wait(remainingMs);   // kilidi bırakıp uyur; publish() notifyAll ile uyandırır
            }
            return latest;
        }
    }

    private void publish(Upstream source, byte[] jpeg) {
        synchronized (lock) {
            if (upstream != source) {
                return;   // durdurulmuş eski bağlantıdan son anda gelen kare: yok say
            }
            latest = new Frame(++lastSeq, jpeg);
            lock.notifyAll();   // bekleyen bütün izleyicileri uyandır
        }
    }

    /** Flask'tan okuyan thread'in işi. Bağlantı koparsa izleyici olduğu sürece 1 sn arayla yeniden dener. */
    private final class Upstream implements Runnable {

        private volatile boolean stopped;
        private volatile HttpURLConnection connection;
        private boolean failing;   // sadece bu thread kullanıyor: hata logunu her denemede tekrarlamamak için

        void stop() {
            stopped = true;
            HttpURLConnection c = connection;
            if (c != null) {
                c.disconnect();   // soketi kapatır → read()'de bekleyen thread hemen IOException alır
            }
        }

        @Override
        public void run() {
            log.info("Relay for camera {} started", cameraId);
            while (!stopped) {
                try {
                    readStream();
                } catch (IOException e) {
                    if (!stopped && !failing) {
                        log.warn("Stream from Flask failed for camera {}: {}", cameraId, e.toString());
                        failing = true;
                    }
                }
                if (!stopped) {
                    sleep(RETRY_DELAY);
                }
            }
            log.info("Relay for camera {} stopped", cameraId);
        }

        private void readStream() throws IOException {
            // Spring'in RestClient'ı yerine düz HttpURLConnection: (1) setReadTimeout HER okuma için geçerli,
            // Flask donarsa fark ederiz; (2) Spring'in sarmalayıcısı kapanırken akışı sonuna kadar okumaya
            // çalışıyor, bitmeyen bir yayında sonsuza kadar asılı kalırdı. disconnect() soketi doğrudan kapatır.
            HttpURLConnection c = (HttpURLConnection) feedUri.toURL().openConnection();
            c.setConnectTimeout((int) props.connectTimeout().toMillis());
            c.setReadTimeout((int) props.readTimeout().toMillis());
            c.setUseCaches(false);
            connection = c;
            try {
                if (stopped) {
                    return;   // stop() bu bağlantıyı görmeden çağrıldı
                }
                int code = c.getResponseCode();
                if (code != 200) {
                    throw new IOException("Flask answered HTTP " + code);
                }
                MjpegParser parser = new MjpegParser((int) props.maxFrameSize().toBytes(), jpeg -> {
                    if (failing) {
                        log.info("Stream from Flask recovered for camera {}", cameraId);
                        failing = false;
                    }
                    publish(this, jpeg);
                });
                InputStream in = c.getInputStream();
                byte[] buffer = new byte[16 * 1024];
                int n;
                while (!stopped && (n = in.read(buffer)) != -1) {
                    parser.feed(buffer, n);
                }
            } finally {
                c.disconnect();
            }
        }

        private void sleep(Duration duration) {
            try {
                Thread.sleep(duration);
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
                stopped = true;
            }
        }
    }
}
