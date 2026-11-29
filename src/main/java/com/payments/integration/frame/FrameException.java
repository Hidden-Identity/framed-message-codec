/**
 * @author Luka Baturić
 * @date 29/11/2026
 */

package com.payments.integration.frame;

public class FrameException extends Exception {
    public FrameException(String message) {
        super(message);
    }

    public FrameException(String message, Throwable cause) {
        super(message, cause);
    }
}
