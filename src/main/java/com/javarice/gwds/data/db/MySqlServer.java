package com.javarice.gwds.data.db;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.SQLException;
import java.util.concurrent.TimeUnit;

/**
 * Starts XAMPP's MySQL (MariaDB) when it is not running, the same way XAMPP's mysql_start.bat
 * does ({@code mysqld --defaults-file=mysql\bin\my.ini --standalone}). The server is started
 * as a separate, hidden Windows process: it keeps running after Grovia closes, and the XAMPP
 * Control Panel shows it and can stop it as usual.
 */
public final class MySqlServer {

    private MySqlServer() {
    }

    /** True when this computer has XAMPP's MySQL where the settings say. */
    public static boolean isInstalled(DatabaseConfig config) {
        return isWindows() && Files.isRegularFile(mysqld(config)) && Files.isRegularFile(myIni(config));
    }

    /**
     * Starts XAMPP's MySQL and waits until it accepts connections.
     *
     * @return {@code null} when MySQL is up, otherwise why it is not
     */
    public static String startAndWait(Database db) throws InterruptedException {
        DatabaseConfig config = db.config();
        if (!isInstalled(config)) {
            return "XAMPP's MySQL was not found in " + config.xamppHome + ".";
        }
        try {
            // Start-Process detaches mysqld from Grovia, so closing Grovia does not stop MySQL
            String command = "Start-Process -FilePath " + quote(mysqld(config).toString())
                    + " -ArgumentList " + quote("--defaults-file=\"" + myIni(config) + "\"") + "," + quote("--standalone")
                    + " -WorkingDirectory " + quote(config.xamppHome.toString()) + " -WindowStyle Hidden";
            Process launcher = new ProcessBuilder("powershell.exe", "-NoProfile", "-NonInteractive", "-Command", command)
                    .redirectErrorStream(true)
                    .redirectOutput(ProcessBuilder.Redirect.DISCARD)
                    .start();
            if (!launcher.waitFor(20, TimeUnit.SECONDS)) {
                launcher.destroyForcibly();
                return "Starting MySQL took too long.";
            }
            if (launcher.exitValue() != 0) {
                return "Windows could not start " + mysqld(config) + ".";
            }
        } catch (IOException e) {
            return "Could not start MySQL: " + e.getMessage();
        }
        long deadline = System.nanoTime() + TimeUnit.SECONDS.toNanos(config.startTimeoutSeconds);
        SQLException last = null;
        while (System.nanoTime() < deadline) {
            last = db.probe();
            if (last == null) {
                return null;
            }
            Thread.sleep(500);
        }
        return "MySQL did not answer within " + config.startTimeoutSeconds + " seconds"
                + (last == null ? "." : ": " + last.getMessage())
                + " Check " + config.xamppHome.resolve("mysql/data/mysql_error.log") + ".";
    }

    private static Path mysqld(DatabaseConfig c) {
        return c.xamppHome.resolve("mysql").resolve("bin").resolve("mysqld.exe");
    }

    private static Path myIni(DatabaseConfig c) {
        return c.xamppHome.resolve("mysql").resolve("bin").resolve("my.ini");
    }

    private static boolean isWindows() {
        return System.getProperty("os.name", "").toLowerCase().startsWith("windows");
    }

    /** A PowerShell single-quoted string (a ' inside becomes ''). */
    private static String quote(String s) {
        return "'" + s.replace("'", "''") + "'";
    }
}
