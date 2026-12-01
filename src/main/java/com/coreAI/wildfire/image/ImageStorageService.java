package com.coreAI.wildfire.image;

import org.springframework.stereotype.Service;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.util.Optional;
import java.util.UUID;
import java.util.regex.Pattern;

/**
 * Alarm görüntülerini diske kaydeder ve okur.
 * Veritabanında sadece dosya adı tutulur.
 */
@Service
public class ImageStorageService {

    // Sadece bizim ürettiğimiz biçimdeki adları kabul et: <uuid>.jpg
    private static final Pattern FILE_NAME = Pattern.compile("^[0-9a-f-]{36}\\.jpg$");

    private final Path root;
    private final long maxBytes;

    public ImageStorageService(StorageProperties props) {
        this.root = Path.of(props.imageDir()).toAbsolutePath().normalize();
        this.maxBytes = props.maxImageBytes();
        try {
            Files.createDirectories(root); // Klasör yoksa oluştur
        } catch (IOException e) {
            throw new UncheckedIOException("Could not create image directory: " + root, e);
        }
    }

    /** JPEG'i doğrular, rastgele bir adla kaydeder ve dosya adını döner. */
    public String saveJpeg(byte[] bytes) {
        if (bytes.length > maxBytes) {
            throw new IllegalArgumentException("Image too large: " + bytes.length + " bytes");
        }
        if (!isJpeg(bytes)) {
            throw new IllegalArgumentException("Not a JPEG image");
        }
        String fileName = UUID.randomUUID() + ".jpg";
        try {
            // CREATE_NEW: aynı adda dosya varsa üzerine yazma, hata ver
            Files.write(root.resolve(fileName), bytes, StandardOpenOption.CREATE_NEW);
        } catch (IOException e) {
            throw new UncheckedIOException("Could not save image", e);
        }
        return fileName;
    }

    /** Dosyayı okur. Ad geçersizse veya dosya yoksa boş döner. */
    public Optional<byte[]> load(String fileName) {
        if (fileName == null || !FILE_NAME.matcher(fileName).matches()) {
            return Optional.empty();
        }
        Path file = root.resolve(fileName).normalize();
        // İkinci kontrol: çözülen yol hâlâ bizim klasörümüzün içinde mi?
        if (!file.startsWith(root) || !Files.isRegularFile(file)) {
            return Optional.empty();
        }
        try {
            return Optional.of(Files.readAllBytes(file));
        } catch (IOException e) {
            throw new UncheckedIOException("Could not read image", e);
        }
    }

    /** Hata durumunda geride yarım dosya kalmasın diye. */
    public void deleteQuietly(String fileName) {
        if (fileName == null || !FILE_NAME.matcher(fileName).matches()) {
            return;
        }
        try {
            Files.deleteIfExists(root.resolve(fileName));
        } catch (IOException ignored) {
            // Silinemezse kritik değil
        }
    }

    /** Her JPEG dosyası FF D8 FF byte'larıyla başlar ("magic number"). */
    private static boolean isJpeg(byte[] b) {
        return b.length >= 3
                && (b[0] & 0xFF) == 0xFF
                && (b[1] & 0xFF) == 0xD8
                && (b[2] & 0xFF) == 0xFF;
    }
}