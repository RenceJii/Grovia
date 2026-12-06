package com.javarice.gwds;

import com.javarice.gwds.data.DataStore;
import com.javarice.gwds.data.PersistenceException;
import com.javarice.gwds.data.db.Database;
import com.javarice.gwds.data.db.DatabaseConfig;
import com.javarice.gwds.data.db.MySqlServer;
import com.javarice.gwds.data.db.Persistence;
import com.javarice.gwds.service.Services;
import com.javarice.gwds.service.ValidationException;
import java.sql.SQLException;
import java.util.function.Consumer;

/**
 * Opens Grovia's data for this run: connects to MySQL (starting XAMPP's MySQL when it is off),
 * creates or upgrades the schema, loads every table, and fills a brand-new database with the
 * sample data once. Runs off the Swing thread; {@code progress} receives status lines.
 */
final class Startup {

    /** MySQL could not be used; the message says why and what to do. */
    static final class Failure extends Exception {
        private static final long serialVersionUID = 1L;

        Failure(String message, Throwable cause) {
            super(message, cause);
        }
    }

    private Startup() {
    }

    static Services openDatabase(Consumer<String> progress) throws Failure, InterruptedException {
        DatabaseConfig config;
        try {
            config = DatabaseConfig.load();
        } catch (RuntimeException e) {
            throw new Failure("The database settings are invalid: " + e.getMessage(), e);
        }
        if (!Database.driverAvailable()) {
            throw new Failure("The MySQL JDBC driver (mysql-connector-j) is missing. In NetBeans, run Clean and Build "
                    + "once so Maven downloads it, then start Grovia again.", null);
        }
        Database db = new Database(config);
        progress.accept("Connecting to MySQL…");
        SQLException down = db.probe();
        if (down != null && config.autoStart && MySqlServer.isInstalled(config)) {
            progress.accept("Starting MySQL from XAMPP…");
            String problem = MySqlServer.startAndWait(db);
            down = problem == null ? null : new SQLException(problem);
        }
        if (down != null) {
            String where = "MySQL is not reachable at " + config.host + ":" + config.port + ". ";
            String hint = MySqlServer.isInstalled(config) ? ""
                    : "XAMPP was not found in " + config.xamppHome + " (set xampp.home in " + DatabaseConfig.FILE_NAME + "). ";
            throw new Failure(where + hint + "Details: " + down.getMessage(), down);
        }
        Persistence persistence = new Persistence(db);
        try {
            progress.accept("Preparing the " + config.databaseName + " database…");
            db.prepare();
            DataStore store = new DataStore();
            Services services = new Services(store);
            boolean fresh = persistence.isEmpty();
            progress.accept(fresh ? "Creating the sample data…" : "Loading your data…");
            persistence.load(store);
            store.attach(persistence);
            services.attachDatabase(db);
            services.auth.reloadPersistedLockouts();
            if (fresh) {
                services.seedSampleData();
            } else {
                persistence.commit(store); // writes defaults the database lacks, if any
            }
            if (config.autoStart && config.autoStartApache) {
                MySqlServer.startApacheIfInstalled(config);
            }
            if (config.openPhpMyAdminOnStart) {
                MySqlServer.openPhpMyAdmin(config);
            }
            Runtime.getRuntime().addShutdownHook(new Thread(persistence::close, "grovia-db-close"));
            return services;
        } catch (SQLException | ValidationException | PersistenceException | IllegalStateException e) {
            persistence.close();
            throw new Failure("Grovia could not open the " + config.databaseName + " database: " + e.getMessage(), e);
        }
    }
}
