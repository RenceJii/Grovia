package com.javarice.gwds.data.db;

import java.sql.SQLException;

/**
 * Turns database errors into sentences for the person using the app. Every message ends by
 * saying that nothing was saved, because a failed commit is always rolled back completely.
 */
final class Messages {

    /** SQLState used for a row that was changed or deleted outside Grovia. */
    static final String CHANGED_OUTSIDE = "GRV01";
    private static final String NOTHING_SAVED = " Nothing was saved.";

    private Messages() {
    }

    static String forUser(Exception e, DatabaseConfig config) {
        SQLException sql = find(e);
        if (sql == null) {
            return "Grovia could not save the change (" + e.getMessage() + ")." + NOTHING_SAVED;
        }
        String state = sql.getSQLState() == null ? "" : sql.getSQLState();
        int code = sql.getErrorCode();
        if (CHANGED_OUTSIDE.equals(state)) {
            return "A record was changed or deleted directly in the database while Grovia was open. "
                    + "Restart Grovia to load the current data." + NOTHING_SAVED;
        }
        if (state.startsWith("08") || code == 0 && sql.getClass().getName().contains("Communications")) {
            return "Grovia lost its connection to MySQL at " + config.host + ":" + config.port
                    + ". Start MySQL in the XAMPP Control Panel and try again." + NOTHING_SAVED;
        }
        if (isDuplicatePrimaryKey(e)) {
            return "Another program added records to the database while Grovia was open and took the number "
                    + "Grovia was about to use. Grovia has moved past it: please save again." + NOTHING_SAVED;
        }
        switch (code) {
            case 1062:
                return "That value is already used by another record (" + detail(sql) + ")." + NOTHING_SAVED;
            case 1451:
                return "This record is still used by other records, so it cannot be removed." + NOTHING_SAVED;
            case 1452:
                return "This record refers to something that no longer exists." + NOTHING_SAVED;
            case 1406:
                return "A value is longer than the database allows (" + detail(sql) + ")." + NOTHING_SAVED;
            case 1264:
                return "A number is outside the range the database allows (" + detail(sql) + ")." + NOTHING_SAVED;
            case 3819: // MySQL: check constraint violated
            case 4025: // MariaDB: CONSTRAINT ... failed
                return "The database rejected a value that breaks one of its rules (" + detail(sql) + ")." + NOTHING_SAVED;
            case 1205:
            case 1213:
                return "The database was busy. Please try again." + NOTHING_SAVED;
            default:
                return "MySQL refused the change: " + detail(sql) + "." + NOTHING_SAVED;
        }
    }

    /** Error 1062 on the primary key: an id was taken by a row added outside the app. */
    static boolean isDuplicatePrimaryKey(Exception e) {
        SQLException sql = find(e);
        return sql != null && sql.getErrorCode() == 1062 && sql.getMessage() != null
                && sql.getMessage().contains("for key 'PRIMARY'");
    }

    private static SQLException find(Throwable t) {
        while (t != null) {
            if (t instanceof SQLException) {
                return (SQLException) t;
            }
            t = t.getCause();
        }
        return null;
    }

    private static String detail(SQLException e) {
        String m = e.getMessage() == null ? "no details" : e.getMessage().trim();
        return m.endsWith(".") ? m.substring(0, m.length() - 1) : m;
    }
}
