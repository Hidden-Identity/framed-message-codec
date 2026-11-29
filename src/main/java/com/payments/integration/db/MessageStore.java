/**
 * @author Luka Baturić
 * @date 29/11/2026
 */

package com.payments.integration.db;

import java.sql.SQLException;

public interface MessageStore extends AutoCloseable {

    void initialize() throws SQLException;

    void recordMessage(String rawMessage) throws SQLException;

    @Override
    void close() throws SQLException;
}
