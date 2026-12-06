package com.javarice.gwds.data.db;

import java.io.IOException;
import java.io.InputStream;
import java.io.Reader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.Properties;
import java.util.regex.Pattern;

/**
 * Connection settings. Read in this order, later ones winning: the defaults bundled with the app
 * ({@code com/javarice/gwds/database.properties}), a {@code database.properties} file in the
 * working folder, then {@code -Dgrovia.<key>=...} system properties.
 */
public final class DatabaseConfig {

    public static final String FILE_NAME = "database.properties";
    private static final Pattern IDENTIFIER = Pattern.compile("[A-Za-z0-9_]{1,64}");
    private static final Pattern HOST = Pattern.compile("[A-Za-z0-9._:-]{1,253}");
    private static final Pattern SSL_MODES = Pattern.compile("DISABLED|PREFERRED|REQUIRED|VERIFY_CA|VERIFY_IDENTITY");

    public final String host;
    public final int port;
    public final String databaseName;
    public final String user;
    public final String password;
    public final String sslMode;
    public final boolean allowPublicKeyRetrieval;
    public final Path xamppHome;
    public final boolean autoStart;
    public final boolean autoStartApache;
    public final int apachePort;
    public final boolean openPhpMyAdminOnStart;
    public final int startTimeoutSeconds;

    private DatabaseConfig(Properties p) {
        host = text(p, "db.host", "localhost");
        if (!HOST.matcher(host).matches()) {
            throw new IllegalArgumentException("db.host contains invalid characters: " + host);
        }
        port = number(p, "db.port", 3306, 1, 65_535);
        databaseName = text(p, "db.name", "grovia");
        if (!IDENTIFIER.matcher(databaseName).matches()) {
            // the name goes into CREATE DATABASE, so only plain identifiers are accepted
            throw new IllegalArgumentException("db.name must be 1-64 letters, digits or underscores: " + databaseName);
        }
        user = text(p, "db.user", "root");
        password = p.getProperty("db.password", "");
        sslMode = text(p, "db.ssl.mode", "DISABLED").toUpperCase();
        if (!SSL_MODES.matcher(sslMode).matches()) {
            throw new IllegalArgumentException("db.ssl.mode is not a Connector/J sslMode: " + sslMode);
        }
        String defaultPkr = "DISABLED".equals(sslMode) ? "true" : "false";
        allowPublicKeyRetrieval = Boolean.parseBoolean(text(p, "db.allow.public.key.retrieval", defaultPkr));
        xamppHome = Paths.get(text(p, "xampp.home", "C:/xampp"));
        autoStart = Boolean.parseBoolean(text(p, "mysql.autostart", "true"));
        autoStartApache = Boolean.parseBoolean(text(p, "mysql.autostart.apache", "true"));
        apachePort = number(p, "db.apache.port", 80, 1, 65_535);
        openPhpMyAdminOnStart = Boolean.parseBoolean(text(p, "mysql.open.phpmyadmin.on.start", "false"));
        startTimeoutSeconds = number(p, "mysql.start.timeout.seconds", 30, 5, 300);
    }

    /** The settings for this run of the app. */
    public static DatabaseConfig load() {
        Properties p = new Properties();
        try (InputStream in = DatabaseConfig.class.getResourceAsStream("/com/javarice/gwds/" + FILE_NAME)) {
            if (in != null) {
                p.load(in);
            }
            Path local = Paths.get(FILE_NAME);
            if (Files.isRegularFile(local)) {
                try (Reader r = Files.newBufferedReader(local, StandardCharsets.UTF_8)) {
                    p.load(r);
                }
            }
        } catch (IOException e) {
            throw new IllegalStateException("Could not read " + FILE_NAME + ": " + e.getMessage(), e);
        }
        for (String key : p.stringPropertyNames()) {
            String override = System.getProperty("grovia." + key);
            if (override != null) {
                p.setProperty(key, override);
            }
        }
        return new DatabaseConfig(p);
    }

    /** Same settings with another database name (the test suite uses its own database). */
    public DatabaseConfig withDatabaseName(String name) {
        Properties p = toProperties();
        p.setProperty("db.name", name);
        return new DatabaseConfig(p);
    }

    private Properties toProperties() {
        Properties p = new Properties();
        p.setProperty("db.host", host);
        p.setProperty("db.port", String.valueOf(port));
        p.setProperty("db.name", databaseName);
        p.setProperty("db.user", user);
        p.setProperty("db.password", password);
        p.setProperty("db.ssl.mode", sslMode);
        p.setProperty("db.allow.public.key.retrieval", String.valueOf(allowPublicKeyRetrieval));
        p.setProperty("xampp.home", xamppHome.toString());
        p.setProperty("mysql.autostart", String.valueOf(autoStart));
        p.setProperty("mysql.autostart.apache", String.valueOf(autoStartApache));
        p.setProperty("db.apache.port", String.valueOf(apachePort));
        p.setProperty("mysql.open.phpmyadmin.on.start", String.valueOf(openPhpMyAdminOnStart));
        p.setProperty("mysql.start.timeout.seconds", String.valueOf(startTimeoutSeconds));
        return p;
    }

    private static String text(Properties p, String key, String fallback) {
        String v = p.getProperty(key, fallback).trim();
        return v.isEmpty() ? fallback : v;
    }

    private static int number(Properties p, String key, int fallback, int min, int max) {
        String v = text(p, key, String.valueOf(fallback));
        try {
            int n = Integer.parseInt(v);
            if (n < min || n > max) {
                throw new IllegalArgumentException(key + " must be between " + min + " and " + max + ": " + v);
            }
            return n;
        } catch (NumberFormatException e) {
            throw new IllegalArgumentException(key + " must be a whole number: " + v, e);
        }
    }
}
