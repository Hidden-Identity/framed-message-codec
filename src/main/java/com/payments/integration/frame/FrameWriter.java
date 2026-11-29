/**
 * @author Luka Baturić
 * @date 29/11/2026
 */

package com.payments.integration.frame;

import java.io.IOException;
import java.io.OutputStream;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;

public class FrameWriter {

    public void write(OutputStream out, WireFrame frame) throws IOException {
        byte[] payload = frame.payload();
        ByteBuffer buf = ByteBuffer.allocate(2 + payload.length).order(ByteOrder.BIG_ENDIAN);
        buf.putShort((short) payload.length);
        buf.put(payload);
        out.write(buf.array());
    }
}
