/**
 * @author Luka Baturić
 * @date 29/11/2026
 */

package com.payments.integration.frame;

import org.junit.jupiter.api.Test;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.Charset;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

public class FrameCodecTest {

    private final FrameReader reader = new FrameReader();
    private final FrameWriter writer = new FrameWriter();
    private final IsoDecoder codec = new IsoDecoder();

    private List<String> readAllDecoded(String resourceName) throws IOException, FrameException {
        List<String> decodedMessages = new ArrayList<>();
        try (InputStream in = getClass().getClassLoader().getResourceAsStream(resourceName)) {
            assertNotNull(in, "Missing test resource: " + resourceName);
            while (true) {
                Optional<WireFrame> frame = reader.nextFrame(in);
                if (frame.isEmpty()) {
                    break;
                }
                decodedMessages.add(codec.decode(frame.get().payload()));
            }
        }
        return decodedMessages;
    }

    @Test
    void decodesAsciiSampleBinFile() throws Exception {
        List<String> lines = readAllDecoded("sample-input-ascii.bin");
        List<String> expected = List.of("PAYMENT|12345|100.50|HRK", "REFUND|98765|42.00|EUR", "END");

        assertEquals(expected, lines);
        String joined = String.join("\n", lines);
        assertArrayEquals(
                String.join("\n", expected).getBytes(StandardCharsets.UTF_8),
                joined.getBytes(StandardCharsets.UTF_8)
        );
    }

    @Test
    void decodesCroatianSampleBinFileAsUtf8() throws Exception {
        List<String> lines = readAllDecoded("sample-input-hr.bin");
        List<String> expected = List.of("UPLATA|ČĆŽŠĐ|100.50|HRK", "STORNO|žćčšđ|42.00|EUR", "KRAJ");

        assertEquals(expected, lines);
        String joined = String.join("\n", lines);
        assertArrayEquals(
                String.join("\n", expected).getBytes(StandardCharsets.UTF_8),
                joined.getBytes(StandardCharsets.UTF_8)
        );
    }

    @Test
    void roundTripsMinAndMaxFrameSizes() throws Exception {
        WireFrame minFrame = new WireFrame(new byte[]{'A'});
        assertEquals(1, minFrame.size());

        byte[] maxBytes = new byte[WireFrame.MAX_LENGTH];
        for (int i = 0; i < maxBytes.length; i++) {
            maxBytes[i] = (byte) ('a' + (i % 26));
        }
        WireFrame maxFrame = new WireFrame(maxBytes);
        assertEquals(4096, maxFrame.size());

        ByteArrayOutputStream out = new ByteArrayOutputStream();
        writer.write(out, minFrame);
        writer.write(out, maxFrame);

        try (ByteArrayInputStream in = new ByteArrayInputStream(out.toByteArray())) {
            assertEquals(minFrame, reader.nextFrame(in).orElseThrow());
            assertEquals(maxFrame, reader.nextFrame(in).orElseThrow());
            assertTrue(reader.nextFrame(in).isEmpty());
        }
    }

    @Test
    void rejectsZeroLengthFrame() {
        byte[] raw = new byte[]{0x00, 0x00};
        assertThrows(FrameException.class, () -> reader.nextFrame(new ByteArrayInputStream(raw)));
    }

    @Test
    void rejectsPayloadLargerThan4096Bytes() {
        byte[] raw = new byte[]{0x10, 0x01, 'x'};
        assertThrows(FrameException.class, () -> reader.nextFrame(new ByteArrayInputStream(raw)));
    }

    @Test
    void rejectsTruncatedHeader() {
        byte[] raw = new byte[]{0x00};
        assertThrows(FrameException.class, () -> reader.nextFrame(new ByteArrayInputStream(raw)));
    }

    @Test
    void rejectsTruncatedPayload() {
        byte[] raw = new byte[]{0x00, 0x05, 'A', 'B', 'C'};
        assertThrows(FrameException.class, () -> reader.nextFrame(new ByteArrayInputStream(raw)));
    }

    @Test
    void rejectsUnmappableCharacterWhenEncodingIso88592() {
        assertThrows(FrameException.class, () -> codec.encode("PAY|—|10.00|EUR"));
    }

    @Test
    void roundTripsIso88592Bytes() throws Exception {
        byte[] encoded = codec.encode("UPLATA|ČĆŽŠĐ|100.50|HRK");
        assertEquals("UPLATA|ČĆŽŠĐ|100.50|HRK", codec.decode(encoded));
    }

    @Test
    void emptyStreamReturnsEmptyOptional() throws IOException, FrameException {
        assertTrue(reader.nextFrame(new ByteArrayInputStream(new byte[0])).isEmpty());
    }
}
