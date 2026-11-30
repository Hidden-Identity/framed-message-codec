/**
 * @author Luka Baturić
 * @date 29/11/2026
 */

package com.payments.integration.db;

import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.PreparedStatement;
import java.sql.SQLException;
import java.sql.Statement;
import java.sql.Types;
import java.time.Instant;
import java.util.Objects;

public class SqliteMessageStore implements MessageStore {

    private static final String SCHEMA_RESOURCE = "/schema.sql";
    private static final String INSERT_SQL = """
            INSERT INTO received_messages (
                raw_message, tx_type, tx_id, amount, currency, received_at
            ) VALUES (?, ?, ?, ?, ?, ?)
            """;

    private final String jdbcUrl;
    private volatile Connection connection;

    public SqliteMessageStore(Path dbFile) throws IOException {
        Objects.requireNonNull(dbFile, "dbFile must not be null");
        if (!":memory:".equals(dbFile.toString())) {
            Path parent = dbFile.toAbsolutePath().getParent();
            if (parent != null) {
                Files.createDirectories(parent);
            }
            this.jdbcUrl = "jdbc:sqlite:" + dbFile.toAbsolutePath();
        } else {
            this.jdbcUrl = "jdbc:sqlite::memory:";
        }
    }

    @Override
    public synchronized void initialize() throws SQLException {
        if (this.connection == null || this.connection.isClosed()) {
            this.connection = DriverManager.getConnection(jdbcUrl);
        }
        String schemaSql = loadSchemaSql();
        try (Statement stmt = connection.createStatement()) {
            for (String statement : schemaSql.split(";")) {
                String trimmed = statement.trim();
                if (!trimmed.isEmpty()) {
                    stmt.execute(trimmed);
                }
            }
        }
    }

    @Override
    public synchronized void recordMessage(String rawMessage) throws SQLException {
        Connection conn = this.connection;
        if (conn == null || conn.isClosed()) {
            throw new SQLException("SQLite connection is not open");
        }

        ParsedMessage parsed = ParsedMessage.parse(rawMessage);
        String receivedAt = Instant.now().toString();

        try (PreparedStatement ps = conn.prepareStatement(INSERT_SQL)) {
            ps.setString(1, parsed.rawMessage());

            if (parsed.txType() != null) {
                ps.setString(2, parsed.txType());
            } else {
                ps.setNull(2, Types.VARCHAR);
            }

            if (parsed.txId() != null) {
                ps.setString(3, parsed.txId());
            } else {
                ps.setNull(3, Types.VARCHAR);
            }

            if (parsed.amount() != null) {
                ps.setBigDecimal(4, parsed.amount());
            } else {
                ps.setNull(4, Types.NUMERIC);
            }

            if (parsed.currency() != null) {
                ps.setString(5, parsed.currency());
            } else {
                ps.setNull(5, Types.VARCHAR);
            }

            ps.setString(6, receivedAt);
            ps.executeUpdate();
        }
    }

    @Override
    public synchronized void close() throws SQLException {
        Connection conn = this.connection;
        this.connection = null;
        if (conn != null && !conn.isClosed()) {
            conn.close();
        }
    }

    private static String loadSchemaSql() throws SQLException {
        try (InputStream input = SqliteMessageStore.class.getResourceAsStream(SCHEMA_RESOURCE)) {
            if (input == null) {
                throw new SQLException("Missing classpath resource: " + SCHEMA_RESOURCE);
            }
            return new String(input.readAllBytes(), StandardCharsets.UTF_8);
        } catch (IOException exception) {
            throw new SQLException("Failed to read schema resource: " + SCHEMA_RESOURCE, exception);
        }
    }
}
