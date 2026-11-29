/**
 * @author Luka Baturić
 * @date 29/11/2026
 */

package com.payments.integration.frame;

import java.nio.ByteBuffer;
import java.nio.CharBuffer;
import java.nio.charset.CharacterCodingException;
import java.nio.charset.Charset;
import java.nio.charset.CharsetDecoder;
import java.nio.charset.CharsetEncoder;
import java.nio.charset.CodingErrorAction;
import java.util.Objects;

public class IsoDecoder {

    private static final Charset ISO_8859_2 = Charset.forName("ISO-8859-2");

    public String decode(byte[] rawPayload) throws FrameException {
        Objects.requireNonNull(rawPayload, "rawPayload must not be null");
        if (rawPayload.length == 0) {
            throw new FrameException("Cannot decode empty payload");
        }

        CharsetDecoder decoder = ISO_8859_2
                .newDecoder()
                .onMalformedInput(CodingErrorAction.REPORT)
                .onUnmappableCharacter(CodingErrorAction.REPORT);

        try {
            CharBuffer decoded = decoder.decode(ByteBuffer.wrap(rawPayload));
            return decoded.toString();
        } catch (CharacterCodingException exception) {
            throw new FrameException("Invalid ISO-8859-2 byte sequence in payload", exception);
        }
    }

    public byte[] encode(String text) throws FrameException {
        Objects.requireNonNull(text, "text must not be null");

        CharsetEncoder encoder = ISO_8859_2
                .newEncoder()
                .onMalformedInput(CodingErrorAction.REPORT)
                .onUnmappableCharacter(CodingErrorAction.REPORT);

        try {
            ByteBuffer encoded = encoder.encode(CharBuffer.wrap(text));
            byte[] out = new byte[encoded.remaining()];
            encoded.get(out);
            return out;
        } catch (CharacterCodingException exception) {
            throw new FrameException("Text contains characters not representable in ISO-8859-2", exception);
        }
    }
}
