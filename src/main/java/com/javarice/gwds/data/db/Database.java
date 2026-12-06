package com.javarice.gwds.data.db;

import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.ArrayList;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * JDBC access to the Grovia MySQL / MariaDB database: opens connections, creates the database,
 * and brings its schema up to date with versioned migrations (table {@code schema_version}).
 */
public final class Database {

    /** Strict mode: too-long text, out-of-range numbers and bad dates are errors, never trimmed. */
    static final String SQL_MODE =
            "STRICT_ALL_TABLES,NO_ZERO_IN_DATE,NO_ZERO_DATE,ERROR_FOR_DIVISION_BY_ZERO,NO_ENGINE_SUBSTITUTION";

    /** Schema migrations, oldest first. Add new ones at the end; never edit one that has shipped. */
    private static final String[][] MIGRATIONS = {
        {"1", "Create the Grovia schema", "V1__create_schema.sql"},
        {"2", "Role refactor and feature handoff extensions", "V2__role_refactor.sql"},
        {"3", "Role-scoped direct chat messages", "V3__chat_messages.sql"},
        {"4", "Issue reports with administrator feedback", "V4__issue_reports.sql"},
    };

    private final DatabaseConfig config;

    public Database(DatabaseConfig config) {
        this.config = config;
    }

    public DatabaseConfig config() {
        return config;
    }

    /** False when the MySQL JDBC driver (mysql-connector-j) is not on the classpath. */
    public static boolean driverAvailable() {
        try {
            Class.forName("com.mysql.cj.jdbc.Driver");
            return true;
        } catch (ClassNotFoundException e) {
            return false;
        }
    }

    /** A connection to the Grovia database, in strict mode. The caller closes it. */
    public Connection connect() throws SQLException {
        return open(true);
    }

    /** {@code null} when the server answers, otherwise the reason it does not. */
    public SQLException probe() {
        try {
            open(false).close();
            return null;
        } catch (SQLException e) {
            return e;
        }
    }

    /**
     * Creates the database if it is missing, checks the server version, and applies every
     * migration not applied yet.
     *
     * @return the schema version now in place
     */
    public int prepare() throws SQLException {
        try (Connection c = open(false); Statement st = c.createStatement()) {
            requireSupportedServer(c);
            st.execute("CREATE DATABASE IF NOT EXISTS `" + config.databaseName + "`"
                    + " CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci");
        }
        try (Connection c = connect()) {
            c.setAutoCommit(true); // MySQL commits DDL immediately anyway
            try (Statement st = c.createStatement()) {
                st.execute("CREATE TABLE IF NOT EXISTS schema_version ("
                        + " version INT UNSIGNED NOT NULL,"
                        + " description VARCHAR(200) NOT NULL,"
                        + " applied_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,"
                        + " CONSTRAINT pk_schema_version PRIMARY KEY (version)"
                        + ") ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COLLATE = utf8mb4_unicode_ci"
                        + " COMMENT = 'Applied schema migrations'");
            }
            int current = currentVersion(c);
            for (String[] m : MIGRATIONS) {
                int version = Integer.parseInt(m[0]);
                if (version > current) {
                    // every statement is idempotent (IF NOT EXISTS), so a migration interrupted
                    // half-way is safe to run again; it is recorded only after it completes
                    try (Statement st = c.createStatement()) {
                        for (String sql : statements(m[2])) {
                            st.execute(sql);
                        }
                    }
                    try (PreparedStatement ps = c.prepareStatement(
                            "INSERT INTO schema_version (version, description) VALUES (?, ?)")) {
                        ps.setInt(1, version);
                        ps.setString(2, m[1]);
                        ps.executeUpdate();
                    }
                    current = version;
                }
            }
            // Keep existing rows aligned with the rule that successfully delivered orders go directly to COMPLETED.
            try (Statement st = c.createStatement()) {
                st.executeUpdate("UPDATE orders o LEFT JOIN deliveries d ON d.order_id = o.order_id "
                        + "SET o.status = 'COMPLETED' "
                        + "WHERE o.status = 'DELIVERED' "
                        + "OR (d.status = 'DELIVERED' AND o.status <> 'CANCELLED' AND o.status <> 'COMPLETED')");
            }
            return current;
        }
    }

    /** Drops the database. Used only by the test suite on its own test database. */
    public void dropDatabase() throws SQLException {
        try (Connection c = open(false); Statement st = c.createStatement()) {
            st.execute("DROP DATABASE IF EXISTS `" + config.databaseName + "`");
        }
    }

    /** The SQL statements of a migration script, comments removed. */
    static List<String> statements(String resource) throws SQLException {
        String script;
        try (InputStream in = Database.class.getResourceAsStream("/com/javarice/gwds/db/" + resource)) {
            if (in == null) {
                throw new SQLException("Migration script " + resource + " is missing from the app.");
            }
            script = new String(in.readAllBytes(), StandardCharsets.UTF_8);
        } catch (IOException e) {
            throw new SQLException("Could not read migration " + resource + ": " + e.getMessage(), e);
        }
        StringBuilder sql = new StringBuilder();
        for (String line : script.split("\\R")) {
            if (!line.trim().startsWith("--")) {
                sql.append(line).append('\n');
            }
        }
        List<String> out = new ArrayList<>();
        for (String s : sql.toString().split(";\\s*\\n")) {
            if (!s.isBlank()) {
                out.add(s.trim());
            }
        }
        return out;
    }

    private Connection open(boolean withDatabase) throws SQLException {
        String url = "jdbc:mysql://" + config.host + ":" + config.port + "/" + (withDatabase ? config.databaseName : "");
        java.util.Properties props = new java.util.Properties();
        props.setProperty("user", config.user);
        props.setProperty("password", config.password);
        props.setProperty("characterEncoding", "UTF-8");
        props.setProperty("connectionCollation", "utf8mb4_unicode_ci");
        props.setProperty("sslMode", config.sslMode);
        props.setProperty("allowPublicKeyRetrieval", String.valueOf(config.allowPublicKeyRetrieval));
        props.setProperty("connectTimeout", "3000");
        props.setProperty("socketTimeout", "60000");
        props.setProperty("tcpKeepAlive", "true");
        Connection c;
        try {
            c = DriverManager.getConnection(url, props);
        } catch (SQLException e) {
            if (e.getMessage() != null && e.getMessage().startsWith("No suitable driver")) {
                throw new SQLException("The MySQL JDBC driver (mysql-connector-j) is not on the classpath. "
                        + "Build the project with Maven (NetBeans: Clean and Build) so it is downloaded.", "08001", e);
            }
            throw e;
        }
        try (Statement st = c.createStatement()) {
            st.execute("SET SESSION sql_mode = '" + SQL_MODE + "'");
        } catch (SQLException e) {
            try {
                c.close();
            } catch (SQLException closeEx) {
                e.addSuppressed(closeEx);
            }
            throw e;
        }
        return c;
    }

    private static int currentVersion(Connection c) throws SQLException {
        try (Statement st = c.createStatement(); ResultSet rs = st.executeQuery("SELECT MAX(version) FROM schema_version")) {
            rs.next();
            return rs.getInt(1);
        }
    }

    /** CHECK constraints are enforced from MariaDB 10.2.1 and MySQL 8.0.16; refuse anything older. */
    private static void requireSupportedServer(Connection c) throws SQLException {
        String version;
        try (Statement st = c.createStatement(); ResultSet rs = st.executeQuery("SELECT VERSION()")) {
            rs.next();
            version = rs.getString(1);
        }
        Matcher m = Pattern.compile("(\\d+)\\.(\\d+)\\.(\\d+)").matcher(version);
        if (!m.find()) {
            return; // unknown format: let the migration itself report any problem
        }
        int major = Integer.parseInt(m.group(1)), minor = Integer.parseInt(m.group(2)), patch = Integer.parseInt(m.group(3));
        boolean mariadb = version.toLowerCase().contains("mariadb");
        int v = major * 10_000 + minor * 100 + patch;
        boolean ok = mariadb ? v >= 10_02_01 : v >= 8_00_16;
        if (!ok) {
            throw new SQLException("Grovia needs MariaDB 10.2.1+ or MySQL 8.0.16+ (for CHECK constraints); "
                    + "this server is " + version + ".");
        }
    }
}
