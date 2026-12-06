package com.javarice.gwds.ui.components;

import com.javarice.gwds.data.db.Database;
import com.javarice.gwds.data.db.DatabaseConfig;
import com.javarice.gwds.data.db.MySqlServer;
import com.javarice.gwds.ui.theme.Theme;
import java.awt.BorderLayout;
import java.awt.Component;
import java.awt.Cursor;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.Font;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.Window;
import java.awt.event.KeyEvent;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.ResultSetMetaData;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.ArrayList;
import java.util.List;
import java.util.Vector;
import java.util.regex.Pattern;
import javax.swing.BorderFactory;
import javax.swing.Box;
import javax.swing.BoxLayout;
import javax.swing.DefaultListCellRenderer;
import javax.swing.DefaultListModel;
import javax.swing.JComponent;
import javax.swing.JDialog;
import javax.swing.JLabel;
import javax.swing.JList;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JTable;
import javax.swing.KeyStroke;
import javax.swing.ListSelectionModel;
import javax.swing.SwingWorker;
import javax.swing.border.EmptyBorder;
import javax.swing.table.DefaultTableModel;

/**
 * Live MySQL Database Viewer & phpMyAdmin Launcher for live demos:
 * displays real-time tables and rows queried straight from MySQL via JDBC,
 * and opens phpMyAdmin or XAMPP Control Panel in one click.
 */
public final class LiveDatabaseDialog extends JDialog {

    private static final Pattern SAFE_IDENTIFIER = Pattern.compile("[A-Za-z0-9_]{1,64}");

    private record TableEntry(String name, long rows) {
        @Override
        public String toString() {
            return name + " (" + rows + ")";
        }
    }

    private record TablePayload(List<String> columns, List<List<Object>> rows, long totalRows) {
    }

    private final Database db;
    private final DefaultListModel<TableEntry> tableListModel = new DefaultListModel<>();
    private final JList<TableEntry> tableList = new JList<>(tableListModel);
    private final DefaultTableModel gridModel = new DefaultTableModel() {
        @Override
        public boolean isCellEditable(int row, int column) {
            return false;
        }
    };
    private final JTable grid = new JTable(gridModel);
    private final JLabel statusLabel = new JLabel("Connecting to MySQL...");
    private final JLabel tableTitle = new JLabel("Select a table");
    private final AppButton refreshBtn = new AppButton("Refresh Live Data", AppButton.Variant.PRIMARY).compact();
    private final AppButton pmaBtn = new AppButton("Open phpMyAdmin", AppButton.Variant.SECONDARY).compact();
    private final AppButton xamppBtn = new AppButton("Open XAMPP", AppButton.Variant.SECONDARY).compact();

    private LiveDatabaseDialog(Window owner, Database db) {
        super(owner, "Grovia Live MySQL — " + db.config().databaseName, ModalityType.APPLICATION_MODAL);
        this.db = db;
        setDefaultCloseOperation(DISPOSE_ON_CLOSE);
        setSize(1120, 720);
        setMinimumSize(new Dimension(880, 560));
        setLocationRelativeTo(owner);

        JPanel root = new JPanel(new BorderLayout(0, 14)) {
            @Override
            protected void paintComponent(Graphics g) {
                Theme.paintCanvas((Graphics2D) g, getWidth(), getHeight());
            }
        };
        root.setBorder(new EmptyBorder(18, 22, 18, 22));

        // ---- Header
        Card header = new Card(new BorderLayout(14, 0), 16);
        header.setAccentBar(Theme.CHAMPAGNE);
        JPanel titleBox = new JPanel();
        titleBox.setOpaque(false);
        titleBox.setLayout(new BoxLayout(titleBox, BoxLayout.Y_AXIS));
        JLabel title = new JLabel("Live MySQL Database (" + db.config().databaseName + ")");
        title.setFont(Theme.display(22));
        title.setForeground(Theme.text());
        DatabaseConfig cfg = db.config();
        JLabel sub = new JLabel("jdbc:mysql://" + cfg.host + ":" + cfg.port + "/" + cfg.databaseName
                + "  •  Read-only live table snapshot (max 250 rows/table)");
        sub.setFont(Theme.font(Font.PLAIN, 12));
        sub.setForeground(Theme.muted());
        titleBox.add(title);
        titleBox.add(Box.createVerticalStrut(3));
        titleBox.add(sub);

        JPanel actions = new JPanel(new FlowLayout(FlowLayout.RIGHT, 8, 4));
        actions.setOpaque(false);
        refreshBtn.setName("db.refresh");
        pmaBtn.setName("db.phpmyadmin");
        xamppBtn.setName("db.xampp");
        xamppBtn.setVisible(MySqlServer.hasXamppControlPanel(cfg));
        AppButton closeBtn = new AppButton("Close", AppButton.Variant.SECONDARY).compact();
        refreshBtn.addActionListener(e -> reloadAllTables());
        pmaBtn.addActionListener(e -> launchPhpMyAdmin());
        xamppBtn.addActionListener(e -> launchXampp());
        closeBtn.addActionListener(e -> dispose());
        actions.add(refreshBtn);
        actions.add(pmaBtn);
        if (xamppBtn.isVisible()) {
            actions.add(xamppBtn);
        }
        actions.add(closeBtn);
        header.add(titleBox, BorderLayout.CENTER);
        header.add(actions, BorderLayout.EAST);

        // ---- Left table list
        Card leftCard = new Card(new BorderLayout(0, 8), 14);
        leftCard.setPreferredSize(new Dimension(255, 100));
        JLabel tablesHeading = new JLabel("MySQL Tables");
        tablesHeading.setFont(Theme.font(Font.BOLD, 14));
        tablesHeading.setForeground(Theme.text());
        tableList.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
        tableList.setOpaque(false);
        tableList.setBackground(Theme.surface());
        tableList.setFont(Theme.font(Font.PLAIN, 13));
        tableList.setFixedCellHeight(34);
        tableList.setCellRenderer(new DefaultListCellRenderer() {
            @Override
            public Component getListCellRendererComponent(JList<?> list, Object value, int index, boolean isSelected, boolean cellHasFocus) {
                JLabel lbl = (JLabel) super.getListCellRendererComponent(list, value, index, isSelected, cellHasFocus);
                lbl.setBorder(new EmptyBorder(4, 10, 4, 10));
                if (value instanceof TableEntry te) {
                    lbl.setText("<html><b>" + te.name() + "</b> &nbsp;<font color='" + Theme.hex(Theme.muted()) + "'>(" + te.rows() + ")</font></html>");
                }
                if (isSelected) {
                    lbl.setBackground(Theme.goldWash());
                    lbl.setForeground(Theme.text());
                } else {
                    lbl.setBackground(Theme.surface());
                    lbl.setForeground(Theme.text());
                }
                lbl.setOpaque(true);
                return lbl;
            }
        });
        tableList.addListSelectionListener(e -> {
            if (!e.getValueIsAdjusting()) {
                TableEntry sel = tableList.getSelectedValue();
                if (sel != null) {
                    loadSelectedTable(sel.name());
                }
            }
        });
        JScrollPane listScroll = new JScrollPane(tableList);
        listScroll.setBorder(BorderFactory.createLineBorder(Theme.border()));
        listScroll.getViewport().setBackground(Theme.surface());
        leftCard.add(tablesHeading, BorderLayout.NORTH);
        leftCard.add(listScroll, BorderLayout.CENTER);

        // ---- Right table grid
        Card rightCard = new Card(new BorderLayout(0, 10), 14);
        JPanel rightTop = new JPanel(new BorderLayout());
        rightTop.setOpaque(false);
        tableTitle.setFont(Theme.font(Font.BOLD, 15));
        tableTitle.setForeground(Theme.text());
        statusLabel.setFont(Theme.font(Font.PLAIN, 12));
        statusLabel.setForeground(Theme.muted());
        rightTop.add(tableTitle, BorderLayout.WEST);
        rightTop.add(statusLabel, BorderLayout.EAST);

        grid.setAutoResizeMode(JTable.AUTO_RESIZE_OFF);
        grid.setRowHeight(30);
        grid.setFont(Theme.font(Font.PLAIN, 12));
        grid.setForeground(Theme.text());
        grid.setBackground(Theme.surface());
        grid.setGridColor(Theme.hairline());
        grid.setSelectionBackground(Theme.goldWash());
        grid.setSelectionForeground(Theme.text());
        grid.getTableHeader().setDefaultRenderer((table, value, isSelected, hasFocus, row, col) -> {
            JLabel lbl = new JLabel(value == null ? "" : value.toString());
            lbl.setOpaque(true);
            lbl.setBackground(Theme.surfaceAlt());
            lbl.setForeground(Theme.brand());
            lbl.setFont(Theme.font(Font.BOLD, 12));
            lbl.setBorder(BorderFactory.createCompoundBorder(
                    BorderFactory.createMatteBorder(0, 0, 1, 1, Theme.border()),
                    new EmptyBorder(6, 10, 6, 10)));
            return lbl;
        });
        grid.setAutoCreateRowSorter(true);

        JScrollPane gridScroll = new JScrollPane(grid);
        gridScroll.setBorder(BorderFactory.createLineBorder(Theme.border()));
        com.javarice.gwds.ui.table.TableStyler.styleScrollPane(gridScroll);
        rightCard.add(rightTop, BorderLayout.NORTH);
        rightCard.add(gridScroll, BorderLayout.CENTER);

        JPanel body = new JPanel(new BorderLayout(Theme.SPACE_MD, 0));
        body.setOpaque(false);
        body.add(leftCard, BorderLayout.WEST);
        body.add(rightCard, BorderLayout.CENTER);

        root.add(header, BorderLayout.NORTH);
        root.add(body, BorderLayout.CENTER);
        setContentPane(root);
        getRootPane().registerKeyboardAction(e -> dispose(),
                KeyStroke.getKeyStroke(KeyEvent.VK_ESCAPE, 0), JComponent.WHEN_IN_FOCUSED_WINDOW);

        reloadAllTables();
    }

    public static void open(Window owner, Database db) {
        if (db == null) {
            Dialogs.error(owner, "Live MySQL", "Grovia is currently running in Demo Mode (no MySQL connection).");
            return;
        }
        new LiveDatabaseDialog(owner, db).setVisible(true);
    }

    private void reloadAllTables() {
        refreshBtn.setEnabled(false);
        statusLabel.setText("Querying MySQL...");
        setCursor(Cursor.getPredefinedCursor(Cursor.WAIT_CURSOR));
        String prevTable = tableList.getSelectedValue() == null ? null : tableList.getSelectedValue().name();

        new SwingWorker<List<TableEntry>, Void>() {
            @Override
            protected List<TableEntry> doInBackground() throws Exception {
                List<TableEntry> out = new ArrayList<>();
                try (Connection c = db.connect(); Statement st = c.createStatement(); ResultSet rs = st.executeQuery("SHOW TABLES")) {
                    List<String> names = new ArrayList<>();
                    while (rs.next()) {
                        String name = rs.getString(1);
                        if (name != null && SAFE_IDENTIFIER.matcher(name).matches()) {
                            names.add(name);
                        }
                    }
                    if (!names.isEmpty()) {
                        StringBuilder union = new StringBuilder();
                        for (int i = 0; i < names.size(); i++) {
                            if (i > 0) {
                                union.append(" UNION ALL ");
                            }
                            String n = names.get(i);
                            union.append("SELECT '").append(n).append("' AS tbl, COUNT(*) AS cnt FROM `").append(n).append('`');
                        }
                        try (Statement cst = c.createStatement(); ResultSet crs = cst.executeQuery(union.toString())) {
                            while (crs.next()) {
                                out.add(new TableEntry(crs.getString(1), crs.getLong(2)));
                            }
                        }
                    }
                }
                return out;
            }

            @Override
            protected void done() {
                setCursor(Cursor.getDefaultCursor());
                refreshBtn.setEnabled(true);
                try {
                    List<TableEntry> entries = get();
                    tableListModel.clear();
                    int selectIdx = 0;
                    for (int i = 0; i < entries.size(); i++) {
                        tableListModel.addElement(entries.get(i));
                        if (entries.get(i).name().equals(prevTable) || (prevTable == null && "orders".equals(entries.get(i).name()))) {
                            selectIdx = i;
                        }
                    }
                    if (!entries.isEmpty()) {
                        tableList.setSelectedIndex(selectIdx);
                    } else {
                        statusLabel.setText("No tables found.");
                    }
                } catch (Exception ex) {
                    statusLabel.setText("Error: " + rootMessage(ex));
                    Toast.error(LiveDatabaseDialog.this, "Could not query MySQL: " + rootMessage(ex));
                }
            }
        }.execute();
    }

    private void loadSelectedTable(String tableName) {
        if (tableName == null || !SAFE_IDENTIFIER.matcher(tableName).matches()) {
            return;
        }
        tableTitle.setText(tableName);
        statusLabel.setText("Loading rows...");
        setCursor(Cursor.getPredefinedCursor(Cursor.WAIT_CURSOR));

        new SwingWorker<TablePayload, Void>() {
            @Override
            protected TablePayload doInBackground() throws Exception {
                List<String> cols = new ArrayList<>();
                List<List<Object>> rows = new ArrayList<>();
                long total = 0;
                try (Connection c = db.connect()) {
                    try (Statement cst = c.createStatement();
                         ResultSet crs = cst.executeQuery("SELECT COUNT(*) FROM `" + tableName + "`")) {
                        crs.next();
                        total = crs.getLong(1);
                    }
                    try (PreparedStatement ps = c.prepareStatement("SELECT * FROM `" + tableName + "` LIMIT 250");
                         ResultSet rs = ps.executeQuery()) {
                        ResultSetMetaData meta = rs.getMetaData();
                        int count = meta.getColumnCount();
                        for (int i = 1; i <= count; i++) {
                            cols.add(meta.getColumnName(i));
                        }
                        while (rs.next()) {
                            List<Object> row = new ArrayList<>(count);
                            for (int i = 1; i <= count; i++) {
                                Object v = rs.getObject(i);
                                if ("password_hash".equalsIgnoreCase(cols.get(i - 1)) && v instanceof String s && !s.isEmpty()) {
                                    v = s.length() > 24 ? s.substring(0, 24) + "... (PBKDF2)" : "[PBKDF2 Protected]";
                                }
                                row.add(v == null ? "NULL" : v);
                            }
                            rows.add(row);
                        }
                    }
                }
                return new TablePayload(cols, rows, total);
            }

            @Override
            protected void done() {
                setCursor(Cursor.getDefaultCursor());
                try {
                    TablePayload payload = get();
                    Vector<String> colVec = new Vector<>(payload.columns());
                    Vector<Vector<Object>> dataVec = new Vector<>();
                    for (List<Object> r : payload.rows()) {
                        dataVec.add(new Vector<>(r));
                    }
                    gridModel.setDataVector(dataVec, colVec);
                    for (int i = 0; i < grid.getColumnCount(); i++) {
                        grid.getColumnModel().getColumn(i).setPreferredWidth(145);
                    }
                    statusLabel.setText("Showing " + payload.rows().size() + " of " + payload.totalRows() + " live row(s) in MySQL");
                } catch (Exception ex) {
                    statusLabel.setText("Error: " + rootMessage(ex));
                }
            }
        }.execute();
    }

    private void launchPhpMyAdmin() {
        pmaBtn.setEnabled(false);
        statusLabel.setText("Starting Apache & opening phpMyAdmin...");
        new SwingWorker<String, Void>() {
            @Override
            protected String doInBackground() {
                return MySqlServer.openPhpMyAdmin(db.config());
            }

            @Override
            protected void done() {
                pmaBtn.setEnabled(true);
                try {
                    String err = get();
                    if (err != null) {
                        statusLabel.setText(err);
                        Dialogs.error(LiveDatabaseDialog.this, "Open phpMyAdmin", err);
                    } else {
                        statusLabel.setText("Opened " + MySqlServer.phpMyAdminUrl(db.config()));
                        Toast.success(LiveDatabaseDialog.this, "Opened live database in phpMyAdmin.");
                    }
                } catch (Exception ex) {
                    statusLabel.setText("Error: " + rootMessage(ex));
                }
            }
        }.execute();
    }

    private void launchXampp() {
        String err = MySqlServer.openXamppControlPanel(db.config());
        if (err != null) {
            Dialogs.error(this, "Open XAMPP", err);
        } else {
            Toast.info(this, "Launched XAMPP Control Panel.");
        }
    }

    private static String rootMessage(Exception ex) {
        Throwable t = ex;
        while (t.getCause() != null) {
            t = t.getCause();
        }
        return t.getMessage() == null ? t.getClass().getSimpleName() : t.getMessage();
    }
}
