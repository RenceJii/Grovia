package com.javarice.gwds.data.db;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Types;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.StringJoiner;

/**
 * One database table as the persistence layer sees it: its key column and the columns the app
 * owns, with their Java types. Rows are {@code List<Object>} in column order (key excluded),
 * holding Integer, BigDecimal (scale 2), String, Boolean, LocalDate or LocalDateTime (whole
 * seconds), so a row read from MySQL equals the row built from the same record in memory.
 */
final class Table {

    enum Type { INT, DECIMAL, TEXT, BOOL, DATE, DATETIME }

    record Column(String name, Type type) {
    }

    final String name;
    final String key;
    final List<Column> columns;
    private final String selectSql;
    private final String insertSql;
    private final String updateSql;
    private final String casUpdateSql;
    private final String deleteSql;

    Table(String name, String key, Object... nameTypePairs) {
        this.name = name;
        this.key = key;
        List<Column> cols = new ArrayList<>();
        for (int i = 0; i < nameTypePairs.length; i += 2) {
            cols.add(new Column((String) nameTypePairs[i], (Type) nameTypePairs[i + 1]));
        }
        this.columns = Collections.unmodifiableList(cols);
        this.selectSql = buildSelectSql();
        this.insertSql = buildInsertSql();
        this.updateSql = buildUpdateSql();
        this.casUpdateSql = buildCasUpdateSql();
        this.deleteSql = "DELETE FROM " + q(name) + " WHERE " + q(key) + " = ?";
    }

    String selectSql() {
        return selectSql;
    }

    String insertSql() {
        return insertSql;
    }

    String updateSql() {
        return updateSql;
    }

    /** Compare-and-swap UPDATE matching every column's last-seen snapshot value (NULL-safe). */
    String casUpdateSql() {
        return casUpdateSql;
    }

    String deleteSql() {
        return deleteSql;
    }

    private String buildSelectSql() {
        StringJoiner cols = new StringJoiner(", ");
        cols.add(q(key));
        for (Column c : columns) {
            cols.add(q(c.name()));
        }
        return "SELECT " + cols + " FROM " + q(name) + " ORDER BY " + q(key);
    }

    private String buildInsertSql() {
        StringJoiner cols = new StringJoiner(", ");
        StringJoiner marks = new StringJoiner(", ");
        cols.add(q(key));
        marks.add("?");
        for (Column c : columns) {
            cols.add(q(c.name()));
            marks.add("?");
        }
        return "INSERT INTO " + q(name) + " (" + cols + ") VALUES (" + marks + ")";
    }

    private String buildUpdateSql() {
        StringJoiner set = new StringJoiner(", ");
        for (Column c : columns) {
            set.add(q(c.name()) + " = ?");
        }
        return "UPDATE " + q(name) + " SET " + set + " WHERE " + q(key) + " = ?";
    }

    private String buildCasUpdateSql() {
        StringJoiner set = new StringJoiner(", ");
        StringJoiner where = new StringJoiner(" AND ");
        where.add(q(key) + " = ?");
        for (Column c : columns) {
            String col = q(c.name());
            set.add(col + " = ?");
            where.add(col + " <=> ?");
        }
        return "UPDATE " + q(name) + " SET " + set + " WHERE " + where;
    }

    /** Reads the current row of {@code rs} (key first, as in selectSql). */
    List<Object> read(ResultSet rs) throws SQLException {
        List<Object> row = new ArrayList<>(columns.size());
        for (int i = 0; i < columns.size(); i++) {
            int col = i + 2;
            Object v;
            switch (columns.get(i).type()) {
                case INT -> {
                    int n = rs.getInt(col);
                    v = rs.wasNull() ? null : n;
                }
                case DECIMAL -> v = money(rs.getBigDecimal(col));
                case TEXT -> v = rs.getString(col);
                case BOOL -> {
                    boolean b = rs.getBoolean(col);
                    v = rs.wasNull() ? null : b;
                }
                case DATE -> v = rs.getObject(col, LocalDate.class);
                case DATETIME -> v = rs.getObject(col, LocalDateTime.class);
                default -> throw new IllegalStateException("unknown column type");
            }
            row.add(v);
        }
        return row;
    }

    /** Binds the row's values to parameters {@code first, first + 1, ...}. */
    void bind(PreparedStatement ps, int first, List<Object> row) throws SQLException {
        for (int i = 0; i < columns.size(); i++) {
            int p = first + i;
            Object v = row.get(i);
            switch (columns.get(i).type()) {
                case INT -> {
                    if (v == null) {
                        ps.setNull(p, Types.INTEGER);
                    } else {
                        ps.setInt(p, (Integer) v);
                    }
                }
                case DECIMAL -> ps.setBigDecimal(p, (BigDecimal) v);
                case TEXT -> {
                    if (v == null) {
                        ps.setNull(p, Types.VARCHAR);
                    } else {
                        ps.setString(p, (String) v);
                    }
                }
                case BOOL -> ps.setBoolean(p, (Boolean) v);
                // java.time values go to DATE / DATETIME as they are: no time-zone conversion
                case DATE, DATETIME -> ps.setObject(p, v);
                default -> throw new IllegalStateException("unknown column type");
            }
        }
    }

    /** The form every DECIMAL value takes: two decimal places. */
    static BigDecimal money(BigDecimal v) {
        return v == null ? null : v.setScale(2, RoundingMode.HALF_UP);
    }

    static BigDecimal money(double v) {
        return BigDecimal.valueOf(v).setScale(2, RoundingMode.HALF_UP);
    }

    private static String q(String identifier) {
        return "`" + identifier + "`";
    }
}
