/**
 * @author Luka Baturić
 * @date 29/11/2026
 */

package com.payments.integration.db;

import java.math.BigDecimal;
import java.util.Objects;

public record ParsedMessage(
        String rawMessage,
        String txType,
        String txId,
        BigDecimal amount,
        String currency
) {
    public ParsedMessage {
        Objects.requireNonNull(rawMessage, "rawMessage must not be null");
    }

    public static ParsedMessage parse(String rawMessage) {
        Objects.requireNonNull(rawMessage, "rawMessage must not be null");
        String trimmed = rawMessage.strip();
        String[] parts = trimmed.split("\\|", -1);

        if (parts.length != 4) {
            return new ParsedMessage(rawMessage, null, null, null, null);
        }

        String type = parts[0].trim();
        String id = parts[1].trim();
        String amountRaw = parts[2].trim();
        String currencyCode = parts[3].trim();

        if (type.isEmpty() || id.isEmpty() || amountRaw.isEmpty() || currencyCode.isEmpty()) {
            return new ParsedMessage(rawMessage, null, null, null, null);
        }

        try {
            BigDecimal parsedAmount = new BigDecimal(amountRaw);
            return new ParsedMessage(rawMessage, type, id, parsedAmount, currencyCode);
        } catch (NumberFormatException ex) {
            return new ParsedMessage(rawMessage, null, null, null, null);
        }
    }
}
