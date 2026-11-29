package com.hotel.infrastructure.jdbc;

import com.hotel.common.DomainException;

import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.SQLException;
import java.sql.Statement;
import java.time.Instant;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;

/**
 * Opens connections to an H2 database and creates the tables from schema.sql.
 * Every repository opens a connection per call with try-with-resources, so nothing leaks.
 */
public final class JdbcDatabase {

    private final String url;

    public JdbcDatabase(String url) {
        this.url = url;
    }

    /** A private in-memory database that lives as long as the program (good for tests). */
    public static JdbcDatabase inMemory(String name) {
        return new JdbcDatabase("jdbc:h2:mem:" + name + ";DB_CLOSE_DELAY=-1");
    }

    /** A database stored in a file, e.g. "./data/hotel" -> ./data/hotel.mv.db */
    public static JdbcDatabase file(String path) {
        return new JdbcDatabase("jdbc:h2:file:" + path);
    }

    public Connection open() throws SQLException {
        return DriverManager.getConnection(url, "sa", "");
    }

    /** Runs schema.sql from the classpath. Safe to call on every start. */
    public void createSchema() {
        String script = readSchemaFile();
        try (Connection connection = open(); Statement statement = connection.createStatement()) {
            for (String sql : script.split(";")) {
                String withoutComments = sql.replaceAll("(?m)--.*$", "").trim();
                if (!withoutComments.isEmpty()) {
                    statement.execute(withoutComments);
                }
            }
        } catch (SQLException e) {
            throw new DomainException("Could not create database schema: " + e.getMessage());
        }
    }

    private String readSchemaFile() {
        try (InputStream in = JdbcDatabase.class.getResourceAsStream("/schema.sql")) {
            if (in == null) {
                throw new DomainException("schema.sql not found on the classpath");
            }
            return new String(in.readAllBytes(), StandardCharsets.UTF_8);
        } catch (IOException e) {
            throw new DomainException("Could not read schema.sql: " + e.getMessage());
        }
    }

    // ---- small helpers shared by the repositories ------------------------------------------

    static OffsetDateTime toDb(Instant instant) {
        return instant == null ? null : OffsetDateTime.ofInstant(instant, ZoneOffset.UTC);
    }

    static Instant fromDb(OffsetDateTime value) {
        return value == null ? null : value.toInstant();
    }

    /** True if the error means "unique constraint violated" (SQL state 23505). */
    static boolean isDuplicate(SQLException e) {
        return "23505".equals(e.getSQLState());
    }

    /** Wraps a checked SQLException in our unchecked DomainException, keeping the message. */
    static DomainException failure(String what, SQLException e) {
        return new DomainException(what + " failed: " + e.getMessage());
    }
}
