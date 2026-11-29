/**
 * @author Luka Baturić
 * @date 29/11/2026
 */

package com.payments.integration.frame;

import java.io.IOException;
import java.io.InputStream;
import java.util.Optional;

public class FrameReader {

    public Optional<WireFrame> nextFrame(InputStream in) throws IOException, FrameException {
        int b1 = in.read();
        if (b1 == -1) {
            return Optional.empty();
        }
        int b2 = in.read();
        if (b2 == -1) {
            throw new FrameException("Incomplete frame header");
        }

        int len = ((b1 & 0xFF) << 8) | (b2 & 0xFF);
        if (len <= 0) {
            throw new FrameException("Frame payload cannot be empty");
        }

        byte[] data;
        try {
            data = in.readNBytes(len);
        } catch (IOException ex) {
            throw new FrameException("Failed reading frame payload", ex);
        }

        if (data.length < len) {
            throw new FrameException("Unexpected end of stream inside payload");
        }

        return Optional.of(new WireFrame(data));
    }
}
