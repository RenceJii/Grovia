package com.javarice.gwds.data.db;

import java.awt.Desktop;
import java.io.IOException;
import java.net.InetSocketAddress;
import java.net.Socket;
import java.net.URI;
import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.SQLException;
import java.util.StringJoiner;
import java.util.concurrent.TimeUnit;
import java.util.function.BooleanSupplier;

/**
 * Manages XAMPP's MySQL (MariaDB), Apache (phpMyAdmin), and XAMPP Control Panel processes
 * on Windows so Grovia can auto-start and expose the live database during demos.
 */
public final class MySqlServer {

    private MySqlServer() {
    }

    // ------------------------------------------------------------------ Availability checks

    /** True when XAMPP's MySQL binary and configuration exist at {@code config.xamppHome}. */
    public static boolean isInstalled(DatabaseConfig config) {
        return isWindows() && config != null && Files.isRegularFile(mysqld(config)) && Files.isRegularFile(myIni(config));
    }

    public static boolean isApacheInstalled(DatabaseConfig config) {
        return isWindows() && config != null && Files.isRegularFile(httpd(config));
    }

    public static boolean hasXamppControlPanel(DatabaseConfig config) {
        return isWindows() && config != null && Files.isRegularFile(xamppControl(config));
    }

    public static boolean isPortListening(String host, int port) {
        try (Socket s = new Socket()) {
            s.connect(new InetSocketAddress(host, port), 450);
            return true;
        } catch (IOException e) {
            return false;
        }
    }

    public static String phpMyAdminUrl(DatabaseConfig config) {
        String portSuffix = config.apachePort == 80 ? "" : ":" + config.apachePort;
        return "http://" + config.host + portSuffix
                + "/phpmyadmin/index.php?route=/database/structure&db=" + config.databaseName;
    }

    // ------------------------------------------------------------------ Process launchers

    /**
     * Starts XAMPP's MySQL detached and waits until it accepts JDBC connections.
     *
     * @return {@code null} when MySQL answers, otherwise a user-readable failure reason
     */
    public static String startAndWait(Database db) throws InterruptedException {
        DatabaseConfig config = db.config();
        if (!isInstalled(config)) {
            return "XAMPP's MySQL was not found in " + config.xamppHome + ".";
        }
        String launchError = launchDetached(
                mysqld(config),
                config.xamppHome,
                true,
                20,
                "--defaults-file=\"" + myIni(config) + "\"",
                "--standalone");
        if (launchError != null) {
            return launchError;
        }
        SQLException[] last = new SQLException[1];
        boolean up = waitUntil(() -> {
            last[0] = db.probe();
            return last[0] == null;
        }, config.startTimeoutSeconds, 500);
        if (up) {
            return null;
        }
        return "MySQL did not answer within " + config.startTimeoutSeconds + " seconds"
                + (last[0] == null ? "." : ": " + last[0].getMessage())
                + " Check " + config.xamppHome.resolve("mysql/data/mysql_error.log") + ".";
    }

    /** Starts XAMPP's Apache (phpMyAdmin host) in the background if installed and not listening. */
    public static boolean startApacheIfInstalled(DatabaseConfig config) {
        if (!isApacheInstalled(config)) {
            return false;
        }
        if (isPortListening(config.host, config.apachePort)) {
            return true;
        }
        try {
            return launchDetached(httpd(config), config.xamppHome.resolve("apache"), true, 10) == null;
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            return false;
        }
    }

    /** Ensures Apache is up (if configured) and opens the live database in phpMyAdmin. */
    public static String openPhpMyAdmin(DatabaseConfig config) {
        if (config == null) {
            return "No database configuration is loaded.";
        }
        if (!isPortListening(config.host, config.apachePort) && config.autoStartApache && isApacheInstalled(config)) {
            startApacheIfInstalled(config);
            try {
                waitUntil(() -> isPortListening(config.host, config.apachePort), 5, 250);
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
            }
        }
        if (!Desktop.isDesktopSupported() || !Desktop.getDesktop().isSupported(Desktop.Action.BROWSE)) {
            return "Desktop browser launch is not supported. Open " + phpMyAdminUrl(config) + " manually.";
        }
        try {
            Desktop.getDesktop().browse(URI.create(phpMyAdminUrl(config)));
            return null;
        } catch (IOException | RuntimeException e) {
            return "Could not open phpMyAdmin in the browser: " + e.getMessage();
        }
    }

    /** Opens the XAMPP Control Panel GUI window so MySQL and Apache services are visible. */
    public static String openXamppControlPanel(DatabaseConfig config) {
        if (!hasXamppControlPanel(config)) {
            return "XAMPP Control Panel was not found in " + (config == null ? "C:/xampp" : config.xamppHome) + ".";
        }
        try {
            return launchDetached(xamppControl(config), config.xamppHome, false, 5);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            return "Interrupted while launching XAMPP Control Panel.";
        }
    }

    // ------------------------------------------------------------------ Internal helpers

    private static String launchDetached(Path exe, Path workingDir, boolean hidden, int waitSeconds, String... args)
            throws InterruptedException {
        StringBuilder command = new StringBuilder("Start-Process -FilePath ").append(psQuote(exe.toString()));
        if (args.length > 0) {
            StringJoiner joined = new StringJoiner(",");
            for (String arg : args) {
                joined.add(psQuote(arg));
            }
            command.append(" -ArgumentList ").append(joined);
        }
        if (workingDir != null) {
            command.append(" -WorkingDirectory ").append(psQuote(workingDir.toString()));
        }
        if (hidden) {
            command.append(" -WindowStyle Hidden");
        }
        try {
            Process p = new ProcessBuilder("powershell.exe", "-NoProfile", "-NonInteractive", "-Command", command.toString())
                    .redirectErrorStream(true)
                    .redirectOutput(ProcessBuilder.Redirect.DISCARD)
                    .start();
            if (!p.waitFor(waitSeconds, TimeUnit.SECONDS)) {
                p.destroyForcibly();
                return "Starting " + exe.getFileName() + " took too long.";
            }
            return p.exitValue() == 0 ? null : "Windows could not start " + exe + ".";
        } catch (IOException e) {
            return "Could not start " + exe.getFileName() + ": " + e.getMessage();
        }
    }

    private static boolean waitUntil(BooleanSupplier ready, int timeoutSeconds, long pollMillis)
            throws InterruptedException {
        long deadline = System.nanoTime() + TimeUnit.SECONDS.toNanos(timeoutSeconds);
        while (System.nanoTime() < deadline) {
            if (ready.getAsBoolean()) {
                return true;
            }
            Thread.sleep(pollMillis);
        }
        return false;
    }

    private static boolean isWindows() {
        return System.getProperty("os.name", "").toLowerCase().startsWith("windows");
    }

    private static String psQuote(String s) {
        return "'" + s.replace("'", "''") + "'";
    }

    private static Path mysqld(DatabaseConfig c) {
        return c.xamppHome.resolve("mysql").resolve("bin").resolve("mysqld.exe");
    }

    private static Path myIni(DatabaseConfig c) {
        return c.xamppHome.resolve("mysql").resolve("bin").resolve("my.ini");
    }

    private static Path httpd(DatabaseConfig c) {
        return c.xamppHome.resolve("apache").resolve("bin").resolve("httpd.exe");
    }

    private static Path xamppControl(DatabaseConfig c) {
        return c.xamppHome.resolve("xampp-control.exe");
    }
}
