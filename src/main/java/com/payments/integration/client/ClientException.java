/**
 * @author Luka Baturić
 * @date 29/11/2026
 */

package com.payments.integration.client;

public class ClientException extends RuntimeException {

    public ClientException(String message) {
        super(message);
    }

    public ClientException(String message, Throwable cause) {
        super(message, cause);
    }
}
