/**
 * @author Luka Baturić
 * @date 29/11/2026
 */

package com.payments.integration.frame;

import java.io.IOException;
import java.io.InputStream;
import java.util.Optional;
import java.util.Objects;

public class FrameReader {

    public Optional<WireFrame> nextFrame(InputStream input) throws IOException, FrameException {
        Objects.requireNonNull(input, "input must not be null");

        int firstByte = input.read();
        if (firstByte == -1) {
            return Optional.empty();
        }

        int secondByte = input.read();
        if (secondByte == -1) {
            throw new FrameException("Truncated 2-byte length header: missing second byte");
        }

        int payloadLength = ((firstByte & 0xFF) << 8) | (secondByte & 0xFF);
        if (payloadLength < WireFrame.MIN_LENGTH || payloadLength > WireFrame.MAX_LENGTH) {
            throw new FrameException(
                "Invalid frame length " + payloadLength + "; expected between " + WireFrame.MIN_LENGTH + " and " + WireFrame.MAX_LENGTH + " bytes"
            );
        }

        byte[] payload = new byte[payloadLength];
        int offset = 0;
        while (offset < payloadLength) {
            int bytesRead = input.read(payload, offset, payloadLength - offset);
            if (bytesRead == -1) {
                throw new FrameException(
                        "Truncated payload: expected " + payloadLength + " bytes, got " + offset
                );
            }
            offset += bytesRead;
        }

        try {
            return Optional.of(new WireFrame(payload));
        } catch (IllegalArgumentException exception) {
            throw new FrameException("Failed reading frame payload", exception);
        }
    }
}
