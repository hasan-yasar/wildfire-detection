package com.coreAI.wildfire.stream;

import java.io.ByteArrayOutputStream;
import java.util.function.Consumer;

/**
 * MJPEG akışından tek tek JPEG kareleri çıkarır.
 *
 * Flask'ın yayınında parçaların Content-Length'i yok, o yüzden sınırları JPEG'in kendi işaretlerinden buluyoruz:
 * her JPEG FF D8 ile başlar, FF D9 ile biter. Aradaki "--frame" ve başlık satırları kendiliğinden atlanır.
 * (JPEG'in sıkıştırılmış verisinde FF baytından sonra hep 00 gelir, yani FF D9 sadece gerçek bitişte görülür.
 * OpenCV'nin imencode çıktısında küçük önizleme resmi (thumbnail) yok; olsaydı iç içe işaret sorun çıkarırdı.)
 *
 * Thread-safe değil: her Flask bağlantısının kendi parser'ı var.
 */
final class MjpegParser {

    private final int maxFrameBytes;
    private final Consumer<byte[]> onFrame;
    private final ByteArrayOutputStream frame = new ByteArrayOutputStream(128 * 1024);

    private boolean inFrame;   // FF D8 görüldü, FF D9 bekleniyor
    private int previous = -1; // bir önceki bayt (FF xx çiftlerini yakalamak için)

    MjpegParser(int maxFrameBytes, Consumer<byte[]> onFrame) {
        this.maxFrameBytes = maxFrameBytes;
        this.onFrame = onFrame;
    }

    /** Ağdan okunan parçayı işler; içinde biten her kare için onFrame çağrılır. Bir kare iki parçaya bölünebilir. */
    void feed(byte[] buffer, int length) {
        for (int i = 0; i < length; i++) {
            int b = buffer[i] & 0xFF;   // Java'da byte işaretli (-128..127); 0..255'e çevir
            if (!inFrame) {
                if (previous == 0xFF && b == 0xD8) {   // kare başladı
                    inFrame = true;
                    frame.reset();
                    frame.write(0xFF);
                    frame.write(0xD8);
                    b = -1;
                }
            } else {
                frame.write(b);
                if (previous == 0xFF && b == 0xD9) {   // kare bitti
                    inFrame = false;
                    onFrame.accept(frame.toByteArray());
                    b = -1;
                } else if (frame.size() > maxFrameBytes) {
                    inFrame = false;                   // bitişi kaçırdık ya da veri bozuk: baştan ara
                    frame.reset();
                }
            }
            previous = b;
        }
    }
}
