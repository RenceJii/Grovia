import java.awt.*;
import java.awt.font.FontRenderContext;
import java.awt.geom.*;
import java.awt.image.BufferedImage;
import java.io.File;
import java.sql.*;
import java.util.*;
import java.util.List;
import javax.imageio.ImageIO;

/**
 * Draws Grovia's physical ERD from the LIVE database: every table, column, type, key and
 * foreign key is read from information_schema, so the picture is the database as it is.
 * The layout and line routes are fixed; the program stops if the routes do not match the
 * database's foreign keys exactly.
 *
 * Run (MySQL running, database created by Grovia):
 *   java -cp mysql-connector-j-8.4.0.jar ErdFromSchema.java out.png [database] [user] [password]
 */
public class ErdFromSchema {

    static final int SCALE = 2, RH = 24, HEAD = 30, KEYW = 62;
    static final Font HEAD_FONT = new Font("Arial", Font.BOLD, 13);
    static final Font ROW = new Font("Arial", Font.PLAIN, 12);
    static final Font ROW_BOLD = new Font("Arial", Font.BOLD, 12);
    static final Font LABEL = new Font("Arial", Font.PLAIN, 12);
    static final Color TYPE_GREY = new Color(0x55, 0x5F, 0x6D);
    static final Color[] BLUE = {new Color(0x1BA1E2), new Color(0x006EAF)};
    static final Color[] GREEN = {new Color(0x60A917), new Color(0x2D7600)};
    static final Color[] PURPLE = {new Color(0x6A00FF), new Color(0x3700CC)};
    static final Color[] ORANGE = {new Color(0xFA6800), new Color(0xC73500)};
    static final Color[] TEAL = {new Color(0x00ABA9), new Color(0x007B79)};
    static final FontRenderContext FRC = new FontRenderContext(null, true, true);
    static Graphics2D g;

    enum End { ONE_ONLY, ZERO_ONE, ONE_MANY, ZERO_MANY }

    static final class Col {
        String name, type, key = "";
        boolean nullable;
    }

    static final class Table {
        final String name;
        final Color[] colour;
        final List<Col> cols = new ArrayList<>();
        int pkRows;
        double cx, top, w, h;

        Table(String name, Color[] colour) {
            this.name = name;
            this.colour = colour;
        }

        void size() {
            double max = HEAD_FONT.getStringBounds(name.toUpperCase(), FRC).getWidth() + 20 - KEYW;
            for (Col c : cols) {
                max = Math.max(max, ROW_BOLD.getStringBounds(c.name + "  ", FRC).getWidth()
                        + ROW.getStringBounds(typeText(c), FRC).getWidth());
            }
            w = Math.max(250, Math.ceil(max) + KEYW + 24);
            h = HEAD + cols.size() * RH;
        }

        Table at(double cx, double top) {
            this.cx = cx;
            this.top = top;
            return this;
        }

        double left() { return cx - w / 2; }
        double right() { return cx + w / 2; }
        double bottom() { return top + h; }
        double cy() { return top + h / 2; }

        double rowY(String column) {
            for (int i = 0; i < cols.size(); i++) {
                if (cols.get(i).name.equals(column)) {
                    return top + HEAD + i * RH + RH / 2.0;
                }
            }
            throw new IllegalArgumentException(name + "." + column);
        }
    }

    static String typeText(Col c) {
        String t = c.type.toUpperCase().replace("TINYINT(1)", "BOOLEAN").replaceAll("INT\\(\\d+\\)", "INT");
        if (t.startsWith("ENUM(")) {
            int n = t.split("','").length;
            t = t.length() <= 30 ? "ENUM(" + c.type.substring(5).replace("','", "', '") : "ENUM (" + n + " values)";
        }
        return t + (c.nullable ? "  NULL" : "");
    }

    public static void main(String[] args) throws Exception {
        String dbName = args.length > 1 ? args[1] : "grovia";
        String user = args.length > 2 ? args[2] : "root";
        String password = args.length > 3 ? args[3] : "";
        Map<String, Table> t = new LinkedHashMap<>();
        Color[][] colours = {BLUE, GREEN, GREEN, GREEN, GREEN, TEAL, ORANGE, ORANGE, PURPLE, ORANGE, PURPLE, TEAL};
        String[] names = {"users", "riders", "customers", "administrators", "suppliers", "service_areas", "orders",
            "order_items", "products", "deliveries", "restock_transactions", "delivery_settings"};
        for (int i = 0; i < names.length; i++) {
            t.put(names[i], new Table(names[i], colours[i]));
        }
        Set<String> foreignKeys = new TreeSet<>();
        try (Connection c = DriverManager.getConnection("jdbc:mysql://localhost:3306/" + dbName
                + "?sslMode=DISABLED&allowPublicKeyRetrieval=true", user, password)) {
            readColumns(c, t);
            readKeys(c, t, foreignKeys);
        }
        for (Table x : t.values()) {
            if (x.cols.isEmpty()) {
                throw new IllegalStateException("table " + x.name + " not found in " + dbName);
            }
            x.size();
        }
        draw(t, foreignKeys, new File(args[0]));
    }

    static void readColumns(Connection c, Map<String, Table> t) throws SQLException {
        try (PreparedStatement ps = c.prepareStatement("SELECT table_name, column_name, column_type, is_nullable"
                + " FROM information_schema.columns WHERE table_schema = DATABASE() ORDER BY table_name, ordinal_position");
             ResultSet rs = ps.executeQuery()) {
            while (rs.next()) {
                Table x = t.get(rs.getString(1));
                if (x != null) {
                    Col col = new Col();
                    col.name = rs.getString(2);
                    col.type = rs.getString(3);
                    col.nullable = "YES".equals(rs.getString(4));
                    x.cols.add(col);
                }
            }
        }
    }

    /** PK, FK and UQ markers from the real constraints; key columns are listed first. */
    static void readKeys(Connection c, Map<String, Table> t, Set<String> foreignKeys) throws SQLException {
        Map<String, Set<String>> marks = new HashMap<>();
        Map<String, Integer> uniqueWidth = new HashMap<>(); // constraint -> number of columns
        try (PreparedStatement ps = c.prepareStatement("SELECT table_name, constraint_name, COUNT(*)"
                + " FROM information_schema.key_column_usage WHERE table_schema = DATABASE()"
                + " GROUP BY table_name, constraint_name");
             ResultSet rs = ps.executeQuery()) {
            while (rs.next()) {
                uniqueWidth.put(rs.getString(1) + "." + rs.getString(2), rs.getInt(3));
            }
        }
        Map<String, String> groupName = new HashMap<>(); // composite unique constraint -> U1, U2 ...
        try (PreparedStatement ps = c.prepareStatement("SELECT k.table_name, k.column_name, tc.constraint_type,"
                + " k.referenced_table_name, k.constraint_name"
                + " FROM information_schema.key_column_usage k JOIN information_schema.table_constraints tc"
                + "   ON tc.constraint_schema = k.constraint_schema AND tc.table_name = k.table_name"
                + "  AND tc.constraint_name = k.constraint_name"
                + " WHERE k.table_schema = DATABASE()");
             ResultSet rs = ps.executeQuery()) {
            while (rs.next()) {
                String table = rs.getString(1), column = rs.getString(2), type = rs.getString(3);
                if (!t.containsKey(table)) {
                    continue;
                }
                String mark = switch (type) {
                    case "PRIMARY KEY" -> "PK";
                    case "FOREIGN KEY" -> "FK";
                    case "UNIQUE" -> "UQ";
                    default -> null;
                };
                if (mark == null) {
                    continue;
                }
                // (user_id, role) is UNIQUE only to be the target of the subtype keys; not a business key
                if (mark.equals("UQ") && rs.getString(5).equals("uq_users_id_role")) {
                    continue;
                }
                if (mark.equals("UQ") && uniqueWidth.getOrDefault(table + "." + rs.getString(5), 1) > 1) {
                    String constraint = table + "." + rs.getString(5);
                    mark = groupName.computeIfAbsent(constraint, k -> "U" + (1 + groupName.keySet().stream()
                            .filter(x -> x.startsWith(table + ".")).count()));
                }
                marks.computeIfAbsent(table + "." + column, k -> new TreeSet<>(Comparator.comparing(
                        m -> List.of("PK", "FK", "UQ", "U1", "U2").indexOf(m)))).add(mark);
                if (mark.equals("FK") && !column.equals("role")) {
                    foreignKeys.add(table + "." + column + "->" + rs.getString(4));
                }
            }
        }
        for (Table x : t.values()) {
            for (Col col : x.cols) {
                Set<String> m = marks.getOrDefault(x.name + "." + col.name, Set.of());
                col.key = String.join(",", m);
            }
            // primary key first, then foreign keys, then the rest in table order
            x.cols.sort(Comparator.comparingInt(col -> col.key.startsWith("PK") ? 0 : col.key.contains("FK") ? 1 : 2));
            x.pkRows = (int) x.cols.stream().filter(col -> col.key.startsWith("PK")).count();
        }
    }

    static void draw(Map<String, Table> t, Set<String> foreignKeys, File out) throws Exception {
        Table users = t.get("users"), riders = t.get("riders"), customers = t.get("customers"),
                admins = t.get("administrators"), suppliers = t.get("suppliers"), areas = t.get("service_areas"),
                orders = t.get("orders"), items = t.get("order_items"), products = t.get("products"),
                deliveries = t.get("deliveries"), restocks = t.get("restock_transactions"), settings = t.get("delivery_settings");

        // ---- layout: four columns sized to their widest table
        double gap = 70, margin = 120;
        double w1 = max(riders.w, areas.w), w2 = max(customers.w, orders.w), w3 = max(admins.w, items.w),
                w4 = max(suppliers.w, products.w, restocks.w);
        double c1 = margin + w1 / 2, c2 = c1 + w1 / 2 + gap + w2 / 2, c3 = c2 + w2 / 2 + gap + w3 / 2,
                c4 = c3 + w3 / 2 + gap + w4 / 2;
        users.at((c2 + c3) / 2, 24);
        double r2 = users.bottom() + 80;
        riders.at(c1, r2);
        customers.at(c2, r2);
        admins.at(c3, r2);
        suppliers.at(c4, r2);
        double r2b = max(riders.bottom(), customers.bottom(), admins.bottom(), suppliers.bottom());
        double r3 = r2b + 80;
        areas.at(c1, r3);
        orders.at(c2, r3);
        items.at(c3, r3);
        products.at(c4, r3);
        double r3b = max(areas.bottom(), orders.bottom(), items.bottom());
        double gapX12 = (areas.right() + orders.left()) / 2;
        double r4 = r3b + 80;
        deliveries.at(Math.max((c1 + gapX12) / 2 + 10, margin + deliveries.w / 2 - 10), r4);
        restocks.at(c4, Math.max(r4, products.bottom() + 80));
        settings.at(deliveries.right() + 120 + settings.w / 2, r4 + 40);
        double marginL = 30;
        double marginR = max(suppliers.right(), products.right(), restocks.right()) + 50;
        int W = (int) (marginR + 70);
        int H = (int) (max(deliveries.bottom(), settings.bottom() + 140, restocks.bottom()) + 30);

        BufferedImage img = new BufferedImage(W * SCALE, H * SCALE, BufferedImage.TYPE_INT_RGB);
        g = img.createGraphics();
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        g.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
        g.setRenderingHint(RenderingHints.KEY_STROKE_CONTROL, RenderingHints.VALUE_STROKE_PURE);
        g.setRenderingHint(RenderingHints.KEY_FRACTIONALMETRICS, RenderingHints.VALUE_FRACTIONALMETRICS_ON);
        g.scale(SCALE, SCALE);
        g.setColor(Color.WHITE);
        g.fillRect(0, 0, W, H);
        g.setColor(Color.BLACK);
        g.setStroke(new BasicStroke(1.3f));

        List<Runnable> ends = new ArrayList<>();
        Set<String> drawn = new TreeSet<>();

        // users 1 : 0..1 each role table, sharing user_id
        double busY = r2 - 38;
        line(users.cx, users.bottom(), users.cx, busY);
        line(c1, busY, c4, busY);
        ends.add(() -> end(users.cx, users.bottom(), 0, 1, End.ONE_ONLY));
        for (Table x : new Table[]{riders, customers, admins, suppliers}) {
            line(x.cx, busY, x.cx, x.top);
            ends.add(() -> end(x.cx, x.top, 0, -1, End.ZERO_ONE));
            drawn.add(x.name + ".user_id->users");
        }
        label("is a  (user_id, role)", users.cx + 8, busY - 8);

        // customers 1 : 0..* orders
        line(c2, customers.bottom(), c2, orders.top);
        ends.add(() -> end(c2, customers.bottom(), 0, 1, End.ONE_ONLY));
        ends.add(() -> end(c2, orders.top, 0, -1, End.ZERO_MANY));
        label("places", c2 + 8, (customers.bottom() + orders.top) / 2 + 5);
        drawn.add("orders.customer_id->customers");

        // service_areas 1 : 0..* customers
        double gapY23 = (r2b + r3) / 2;
        double cx0 = customers.left() + 30;
        poly(cx0, customers.bottom(), cx0, gapY23, c1, gapY23, c1, areas.top);
        ends.add(() -> end(cx0, customers.bottom(), 0, 1, End.ZERO_MANY));
        ends.add(() -> end(c1, areas.top, 0, -1, End.ONE_ONLY));
        labelC("located in", (c1 + cx0) / 2, gapY23 - 6);
        drawn.add("customers.service_area_id->service_areas");

        // riders 0..1 : 0..* deliveries (rider_id is NULL until assigned)
        double dRiderY = deliveries.rowY("rider_id");
        poly(riders.left(), riders.cy(), marginL, riders.cy(), marginL, dRiderY, deliveries.left(), dRiderY);
        ends.add(() -> end(riders.left(), riders.cy(), -1, 0, End.ZERO_ONE));
        ends.add(() -> end(deliveries.left(), dRiderY, -1, 0, End.ZERO_MANY));
        label("delivers", marginL + 6, riders.cy() + 17);
        drawn.add("deliveries.rider_id->riders");

        // service_areas 1 : 0..* deliveries
        line(c1, areas.bottom(), c1, deliveries.top);
        ends.add(() -> end(c1, areas.bottom(), 0, 1, End.ONE_ONLY));
        ends.add(() -> end(c1, deliveries.top, 0, -1, End.ZERO_MANY));
        label("destination", c1 - 78, (areas.bottom() + deliveries.top) / 2 + 5);
        drawn.add("deliveries.service_area_id->service_areas");

        // orders 1 : 0..1 deliveries (order_id is UNIQUE)
        double oy = orders.rowY(orders.cols.get(0).name);
        poly(orders.left(), oy, gapX12, oy, gapX12, deliveries.top);
        ends.add(() -> end(orders.left(), oy, -1, 0, End.ONE_ONLY));
        ends.add(() -> end(gapX12, deliveries.top, 0, -1, End.ZERO_ONE));
        g.setFont(LABEL);
        label("ships by", gapX12 - 8 - g.getFontMetrics().stringWidth("ships by"),
                (Math.max(areas.bottom(), oy) + deliveries.top) / 2 + 5);
        drawn.add("deliveries.order_id->orders");

        // orders 1 : 1..* order_items
        double iy = items.rowY("order_id");
        line(orders.right(), iy, items.left(), iy);
        ends.add(() -> end(orders.right(), iy, 1, 0, End.ONE_ONLY));
        ends.add(() -> end(items.left(), iy, -1, 0, End.ONE_MANY));
        labelC("contains", (orders.right() + items.left()) / 2, iy - 8);
        drawn.add("order_items.order_id->orders");

        // products 1 : 0..* order_items
        double py = items.rowY("product_id");
        line(items.right(), py, products.left(), py);
        ends.add(() -> end(items.right(), py, 1, 0, End.ZERO_MANY));
        ends.add(() -> end(products.left(), py, -1, 0, End.ONE_ONLY));
        labelC("sold as", (items.right() + products.left()) / 2, py - 8);
        drawn.add("order_items.product_id->products");

        // suppliers 1 : 0..* products
        line(c4, suppliers.bottom(), c4, products.top);
        ends.add(() -> end(c4, suppliers.bottom(), 0, 1, End.ONE_ONLY));
        ends.add(() -> end(c4, products.top, 0, -1, End.ZERO_MANY));
        label("supplies", c4 - 60, (suppliers.bottom() + products.top) / 2 + 5);
        drawn.add("products.supplier_id->suppliers");

        // products 1 : 0..* restock_transactions
        line(c4, products.bottom(), c4, restocks.top);
        ends.add(() -> end(c4, products.bottom(), 0, 1, End.ONE_ONLY));
        ends.add(() -> end(c4, restocks.top, 0, -1, End.ZERO_MANY));
        label("restocked by", c4 - 88, (products.bottom() + restocks.top) / 2 + 5);
        drawn.add("restock_transactions.product_id->products");

        // suppliers 1 : 0..* restock_transactions, round the right margin
        double ry = restocks.rowY("supplier_id");
        poly(suppliers.right(), suppliers.cy(), marginR, suppliers.cy(), marginR, ry, restocks.right(), ry);
        ends.add(() -> end(suppliers.right(), suppliers.cy(), 1, 0, End.ONE_ONLY));
        ends.add(() -> end(restocks.right(), ry, 1, 0, End.ZERO_MANY));
        label("delivers", marginR + 6, (suppliers.cy() + ry) / 2 - 8);
        label("stock", marginR + 6, (suppliers.cy() + ry) / 2 + 8);
        drawn.add("restock_transactions.supplier_id->suppliers");

        if (!drawn.equals(foreignKeys)) {
            Set<String> missing = new TreeSet<>(foreignKeys);
            missing.removeAll(drawn);
            Set<String> extra = new TreeSet<>(drawn);
            extra.removeAll(foreignKeys);
            throw new IllegalStateException("diagram and database disagree. Not drawn: " + missing + "  Not in DB: " + extra);
        }

        for (Table x : t.values()) {
            drawTable(x);
        }
        g.setFont(new Font("Arial", Font.ITALIC, 12));
        g.setColor(Color.BLACK);
        centre("Single row (settings_id = 1): the fee rules", settings.cx, settings.bottom() + 18);
        centre("read whenever a delivery fee is computed.", settings.cx, settings.bottom() + 33);
        g.setFont(LABEL);
        String[] legend = {"PK primary key    FK foreign key    UQ unique    U1 unique together (one composite key)",
            "NULL optional column    all others NOT NULL    ENUM values: see the data dictionary",
            "||  exactly one     o|  zero or one     |<  one or many     o<  zero or many",
            "Drawn from the live database (information_schema): 12 tables, 14 foreign keys."};
        for (int i = 0; i < legend.length; i++) {
            centre(legend[i], settings.cx, settings.bottom() + 70 + i * 17);
        }
        for (Runnable r : ends) {
            r.run();
        }
        g.dispose();
        out.getAbsoluteFile().getParentFile().mkdirs();
        ImageIO.write(img, "png", out);
        System.out.println("wrote " + out + " " + img.getWidth() + "x" + img.getHeight() + "; foreign keys drawn: " + drawn.size());
    }

    static void drawTable(Table x) {
        double l = x.left(), y = x.top;
        g.setColor(Color.WHITE);
        g.fill(new Rectangle2D.Double(l, y, x.w, x.h));
        g.setColor(x.colour[0]);
        g.fill(new Rectangle2D.Double(l, y, x.w, HEAD));
        g.setColor(Color.WHITE);
        g.setFont(HEAD_FONT);
        centre(x.name.toUpperCase(), x.cx, y + 20);
        g.setColor(x.colour[1]);
        g.setStroke(new BasicStroke(1.3f));
        g.draw(new Rectangle2D.Double(l, y, x.w, x.h));
        g.draw(new Line2D.Double(l, y + HEAD, l + x.w, y + HEAD));
        g.draw(new Line2D.Double(l + KEYW, y + HEAD, l + KEYW, y + x.h));
        double sep = y + HEAD + x.pkRows * RH;
        g.draw(new Line2D.Double(l, sep, l + x.w, sep));
        for (int i = 0; i < x.cols.size(); i++) {
            Col c = x.cols.get(i);
            double base = y + HEAD + i * RH + 16;
            boolean pk = c.key.startsWith("PK");
            g.setColor(Color.BLACK);
            g.setFont(ROW_BOLD);
            centre(c.key, l + KEYW / 2.0, base);
            g.setFont(pk ? ROW_BOLD : ROW);
            float tx = (float) (l + KEYW + 10);
            g.drawString(c.name, tx, (float) base);
            double nameW = g.getFontMetrics().stringWidth(c.name);
            if (pk) {
                g.draw(new Line2D.Double(tx, base + 2, tx + nameW, base + 2));
            }
            g.setFont(ROW);
            g.setColor(TYPE_GREY);
            g.drawString(typeText(c), (float) (tx + nameW + g.getFontMetrics().stringWidth("  ")), (float) base);
        }
    }

    static void end(double x, double y, double dx, double dy, End kind) {
        double px = -dy, py = dx;
        g.setColor(Color.BLACK);
        g.setStroke(new BasicStroke(1.3f));
        switch (kind) {
            case ONE_ONLY -> {
                bar(x, y, dx, dy, px, py, 7);
                bar(x, y, dx, dy, px, py, 13);
            }
            case ZERO_ONE -> {
                bar(x, y, dx, dy, px, py, 7);
                circle(x + dx * 19, y + dy * 19);
            }
            case ONE_MANY -> {
                crow(x, y, dx, dy, px, py);
                bar(x, y, dx, dy, px, py, 19);
            }
            case ZERO_MANY -> {
                crow(x, y, dx, dy, px, py);
                circle(x + dx * 21, y + dy * 21);
            }
        }
    }

    static void bar(double x, double y, double dx, double dy, double px, double py, double t) {
        double bx = x + dx * t, by = y + dy * t;
        line(bx + px * 7, by + py * 7, bx - px * 7, by - py * 7);
    }

    static void crow(double x, double y, double dx, double dy, double px, double py) {
        double tx = x + dx * 14, ty = y + dy * 14;
        line(tx, ty, x + px * 8, y + py * 8);
        line(tx, ty, x, y);
        line(tx, ty, x - px * 8, y - py * 8);
    }

    static void circle(double cx, double cy) {
        Ellipse2D e = new Ellipse2D.Double(cx - 5, cy - 5, 10, 10);
        g.setColor(Color.WHITE);
        g.fill(e);
        g.setColor(Color.BLACK);
        g.draw(e);
    }

    static double max(double... v) {
        double m = v[0];
        for (double d : v) {
            m = Math.max(m, d);
        }
        return m;
    }

    static void centre(String s, double cx, double baseline) {
        g.drawString(s, (float) (cx - g.getFontMetrics().stringWidth(s) / 2.0), (float) baseline);
    }

    static void line(double x1, double y1, double x2, double y2) {
        g.draw(new Line2D.Double(x1, y1, x2, y2));
    }

    static void poly(double... p) {
        Path2D path = new Path2D.Double();
        path.moveTo(p[0], p[1]);
        for (int i = 2; i < p.length; i += 2) {
            path.lineTo(p[i], p[i + 1]);
        }
        g.draw(path);
    }

    static void label(String s, double x, double baseline) {
        g.setFont(LABEL);
        g.setColor(Color.BLACK);
        g.drawString(s, (float) x, (float) baseline);
    }

    static void labelC(String s, double cx, double baseline) {
        g.setFont(LABEL);
        g.setColor(Color.BLACK);
        centre(s, cx, baseline);
    }
}
