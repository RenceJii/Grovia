package com.javarice.gwds.data.db;

import com.javarice.gwds.data.DataStore;
import com.javarice.gwds.data.PersistenceException;
import com.javarice.gwds.data.UnitOfWork;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.List;
import java.util.Map;
import java.util.logging.Level;
import java.util.logging.Logger;

/**
 * Saves the store to MySQL, one service call at a time (unit of work with change tracking).
 * <p>
 * The store is the working copy. {@link #snapshot} holds the rows as they are in the database.
 * On {@link #commit}, the store is turned into rows again and only the difference is written,
 * in one transaction: deletes first (children before parents), then inserts and updates
 * (parents before children). If anything fails, the database transaction is rolled back and
 * {@link #rollback} puts the store back to the snapshot, so memory and database never disagree.
 */
public final class Persistence implements UnitOfWork, AutoCloseable {

    private static final Logger LOG = Logger.getLogger(Persistence.class.getName());

    private final Database db;
    private Connection connection;
    private Mapping.Rows snapshot = new Mapping.Rows();

    public Persistence(Database db) {
        this.db = db;
    }

    /** True when the database holds no accounts yet (a new database). */
    public synchronized boolean isEmpty() throws SQLException {
        try (Statement st = connection().createStatement(); ResultSet rs = st.executeQuery("SELECT COUNT(*) FROM users")) {
            rs.next();
            boolean empty = rs.getLong(1) == 0;
            connection().commit();
            return empty;
        }
    }

    /**
     * Loads every table into the store. Afterwards the snapshot holds only the rows that were in
     * the database and that the store represents: a row the app does not model (for example a
     * users row typed into phpMyAdmin without its role row) is never deleted, and a value the
     * database lacks (the fee settings of a new database) is written by the next commit.
     */
    public synchronized void load(DataStore store) throws SQLException {
        Mapping.Rows dbRows = fetchRows();
        applyRows(store, dbRows);
    }

    /** Reads every table in one consistent REPEATABLE READ transaction without mutating DataStore. */
    public synchronized Mapping.Rows fetchRows() throws SQLException {
        Mapping.Rows dbRows = new Mapping.Rows();
        Connection c = connection();
        try {
            for (Table t : Mapping.TABLES) {
                try (Statement st = c.createStatement(); ResultSet rs = st.executeQuery(t.selectSql())) {
                    while (rs.next()) {
                        dbRows.of(t.name).put(rs.getInt(1), t.read(rs));
                    }
                }
            }
            c.commit(); // ends the read transaction (consistent snapshot under REPEATABLE READ)
        } catch (SQLException e) {
            rollbackQuietly(c, e);
            throw e;
        }
        return dbRows;
    }

    /** Applies fetched database rows into DataStore and updates the change-tracking snapshot. */
    public synchronized void applyRows(DataStore store, Mapping.Rows dbRows) {
        Mapping.apply(store, dbRows);
        Mapping.Rows inMemory = Mapping.capture(store);
        snapshot = new Mapping.Rows();
        for (Table t : Mapping.TABLES) {
            Map<Integer, List<Object>> present = dbRows.of(t.name);
            for (Map.Entry<Integer, List<Object>> e : inMemory.of(t.name).entrySet()) {
                if (present.containsKey(e.getKey())) {
                    snapshot.of(t.name).put(e.getKey(), present.get(e.getKey()));
                }
            }
        }
    }

    @Override
    public synchronized void commit(DataStore store) {
        Mapping.Rows current = Mapping.capture(store);
        if (current.equals(snapshot)) {
            return;
        }
        Connection c = null;
        try {
            c = connection();
            write(c, snapshot, current);
            c.commit();
            snapshot = current;
        } catch (SQLException | RuntimeException e) {
            if (c != null) {
                rollbackQuietly(c, e);
                if (Messages.isDuplicatePrimaryKey(e) && isConnectionUsable(c)) {
                    catchUpIds(c, store);
                }
            }
            LOG.log(Level.WARNING, "Saving to MySQL failed; the change was rolled back", e);
            throw new PersistenceException(Messages.forUser(e, db.config()), e);
        }
    }

    private static boolean isConnectionUsable(Connection c) {
        try {
            return c != null && !c.isClosed() && c.isValid(2);
        } catch (SQLException e) {
            return false;
        }
    }

    /**
     * Records were added outside Grovia (phpMyAdmin) and took ids Grovia was about to use:
     * move every id sequence past the database's highest id, so saving again succeeds.
     */
    private static void catchUpIds(Connection c, DataStore store) {
        try (Statement st = c.createStatement()) {
            for (Table t : Mapping.TABLES) {
                try (ResultSet rs = st.executeQuery("SELECT COALESCE(MAX(`" + t.key + "`), 0) FROM `" + t.name + "`")) {
                    rs.next();
                    Mapping.advanceIds(store, t.name, rs.getInt(1));
                }
            }
            c.commit();
        } catch (SQLException e) {
            LOG.log(Level.WARNING, "Could not read the highest ids after an id clash", e);
        }
    }

    @Override
    public synchronized void rollback(DataStore store) {
        if (!Mapping.capture(store).equals(snapshot)) {
            Mapping.apply(store, snapshot);
        }
    }

    @Override
    public synchronized boolean sync(DataStore store) {
        if (store.inTransaction()) {
            return false;
        }
        try {
            load(store);
            return true;
        } catch (SQLException e) {
            LOG.log(Level.FINE, "Background sync from MySQL failed", e);
            return false;
        }
    }

    @Override
    public synchronized Object fetchSyncSnapshot() {
        try {
            return fetchRows();
        } catch (SQLException e) {
            LOG.log(Level.FINE, "Background fetch from MySQL failed", e);
            return null;
        }
    }

    @Override
    public synchronized boolean applySyncSnapshot(DataStore store, Object rawSnapshot) {
        if (store.inTransaction() || !(rawSnapshot instanceof Mapping.Rows dbRows)) {
            return false;
        }
        applyRows(store, dbRows);
        return true;
    }

    /** True when two stores hold exactly the same records, field for field (used by the tests). */
    public static boolean sameRecords(DataStore a, DataStore b) {
        return Mapping.capture(a).equals(Mapping.capture(b));
    }

    @Override
    public synchronized void close() {
        if (connection != null) {
            try {
                connection.close();
            } catch (SQLException e) {
                LOG.log(Level.FINE, "closing the MySQL connection", e);
            }
            connection = null;
        }
    }

    private static void write(Connection c, Mapping.Rows before, Mapping.Rows after) throws SQLException {
        List<Table> tables = Mapping.TABLES;
        for (int i = tables.size() - 1; i >= 0; i--) {
            Table t = tables.get(i);
            Map<Integer, List<Object>> now = after.of(t.name);
            PreparedStatement delPs = null;
            try {
                for (Integer id : before.of(t.name).keySet()) {
                    if (!now.containsKey(id)) {
                        if (delPs == null) {
                            delPs = c.prepareStatement(t.deleteSql());
                        }
                        delPs.setInt(1, id);
                        expectOneRow(delPs.executeUpdate(), t, id);
                    }
                }
            } finally {
                closeQuietly(delPs);
            }
        }
        for (Table t : tables) {
            Map<Integer, List<Object>> was = before.of(t.name);
            PreparedStatement insPs = null;
            PreparedStatement updPs = null;
            try {
                for (Map.Entry<Integer, List<Object>> e : after.of(t.name).entrySet()) {
                    List<Object> old = was.get(e.getKey());
                    if (old == null) {
                        if (insPs == null) {
                            insPs = c.prepareStatement(t.insertSql());
                        }
                        insPs.setInt(1, e.getKey());
                        t.bind(insPs, 2, e.getValue());
                        insPs.executeUpdate();
                    } else if (!old.equals(e.getValue())) {
                        if (updPs == null) {
                            updPs = c.prepareStatement(t.casUpdateSql());
                        }
                        t.bind(updPs, 1, e.getValue());
                        updPs.setInt(t.columns.size() + 1, e.getKey());
                        t.bind(updPs, t.columns.size() + 2, old);
                        expectOneRow(updPs.executeUpdate(), t, e.getKey());
                    }
                }
            } finally {
                closeQuietly(insPs);
                closeQuietly(updPs);
            }
        }
    }

    private static void closeQuietly(PreparedStatement ps) {
        if (ps != null) {
            try {
                ps.close();
            } catch (SQLException e) {
                LOG.log(Level.FINE, "closing prepared statement", e);
            }
        }
    }

    /** 0 rows: the record was removed outside Grovia (for example in phpMyAdmin). */
    private static void expectOneRow(int count, Table t, int id) throws SQLException {
        if (count != 1) {
            throw new SQLException("Row " + t.key + " = " + id + " in " + t.name + " was changed outside Grovia.",
                    Messages.CHANGED_OUTSIDE);
        }
    }

    /** The open connection, reopened when MySQL was restarted or the link dropped. */
    private Connection connection() throws SQLException {
        if (connection != null && !connection.isValid(2)) {
            close();
        }
        if (connection == null) {
            connection = db.connect();
            connection.setAutoCommit(false);
            connection.setTransactionIsolation(Connection.TRANSACTION_REPEATABLE_READ);
        }
        return connection;
    }

    private static void rollbackQuietly(Connection c, Exception cause) {
        try {
            c.rollback();
        } catch (SQLException e) {
            cause.addSuppressed(e);
        }
    }
}
