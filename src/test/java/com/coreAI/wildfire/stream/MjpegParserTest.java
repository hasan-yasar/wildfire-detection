package com.coreAI.wildfire.stream;

import org.junit.jupiter.api.Test;

import java.io.ByteArrayOutputStream;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

// Spring'i ayağa kaldırmayan düz birim testi (veritabanı gerekmez, milisaniyeler sürer)
class MjpegParserTest {

    private static final byte[] JPEG_A = {(byte) 0xFF, (byte) 0xD8, 1, 2, (byte) 0xFF, 0x00, 3, (byte) 0xFF, (byte) 0xD9};
    private static final byte[] JPEG_B = {(byte) 0xFF, (byte) 0xD8, 9, 8, 7, (byte) 0xFF, (byte) 0xD9};

    private final List<byte[]> frames = new ArrayList<>();

    @Test
    void extractsFramesFromFlaskStyleStream() {
        byte[] stream = flaskStream(JPEG_A, JPEG_B);
        new MjpegParser(1024, frames::add).feed(stream, stream.length);

        assertThat(frames).containsExactly(JPEG_A, JPEG_B);
    }

    @Test
    void handlesFramesSplitAcrossReads() {
        byte[] stream = flaskStream(JPEG_A, JPEG_B);
        MjpegParser parser = new MjpegParser(1024, frames::add);
        // Ağdan bayt bayt gelse bile (FF ile D9 farklı okumalarda) kareler bozulmamalı
        for (byte b : stream) {
            parser.feed(new byte[]{b}, 1);
        }

        assertThat(frames).containsExactly(JPEG_A, JPEG_B);
    }

    @Test
    void dropsFrameLargerThanLimitAndRecovers() {
        byte[] big = new byte[50];
        big[0] = (byte) 0xFF;
        big[1] = (byte) 0xD8;   // bitişi hiç gelmeyen, sınırdan büyük "kare"
        byte[] stream = concat(big, flaskStream(JPEG_B));
        new MjpegParser(20, frames::add).feed(stream, stream.length);

        assertThat(frames).containsExactly(JPEG_B);
    }

    private static byte[] flaskStream(byte[]... jpegs) {
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        for (byte[] jpeg : jpegs) {
            out.writeBytes("--frame\r\nContent-Type: image/jpeg\r\n\r\n".getBytes(StandardCharsets.US_ASCII));
            out.writeBytes(jpeg);
            out.writeBytes("\r\n".getBytes(StandardCharsets.US_ASCII));
        }
        return out.toByteArray();
    }

    private static byte[] concat(byte[] a, byte[] b) {
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        out.writeBytes(a);
        out.writeBytes(b);
        return out.toByteArray();
    }
}
