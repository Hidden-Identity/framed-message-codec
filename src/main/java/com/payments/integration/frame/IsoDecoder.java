/**
 * @author Luka Baturić
 * @date 29/11/2026
 */

package com.payments.integration.frame;

import java.nio.charset.Charset;
import java.nio.charset.StandardCharsets;

public class IsoDecoder {

    private static final Charset ISO_8859_2 = Charset.forName("ISO-8859-2");

    public String decode(byte[] rawPayload) {
        return new String(rawPayload, ISO_8859_2);
    }

    public byte[] encode(String text) {
        return text.getBytes(ISO_8859_2);
    }

    public String toUtf8String(byte[] rawPayload) {
        return new String(decode(rawPayload).getBytes(StandardCharsets.UTF_8), StandardCharsets.UTF_8);
    }
}
