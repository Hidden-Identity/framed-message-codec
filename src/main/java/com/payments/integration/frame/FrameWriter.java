/**
 * @author Luka Baturić
 * @date 29/11/2026
 */

package com.payments.integration.frame;

import java.io.IOException;
import java.io.OutputStream;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.util.Objects;

public class FrameWriter {

    public byte[] toBytes(WireFrame frame) {
        Objects.requireNonNull(frame, "frame must not be null");
        byte[] payload = frame.payload();
        int len = payload.length;

        ByteBuffer buffer = ByteBuffer.allocate(2 + len).order(ByteOrder.BIG_ENDIAN);
        buffer.putShort((short) len);
        buffer.put(payload);
        return buffer.array();
    }

    public void write(OutputStream output, WireFrame frame) throws IOException {
        Objects.requireNonNull(output, "output must not be null");
        output.write(toBytes(frame));
    }
}
