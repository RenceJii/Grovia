import java.awt.*;
import java.awt.font.FontRenderContext;
import java.awt.geom.*;
import java.awt.image.BufferedImage;
import java.io.File;
import java.util.ArrayList;
import java.util.List;
import javax.imageio.ImageIO;

/** Draws the Grovia database design (Part 6) in the original's draw.io style, with crow's-foot ends. */
public class ErdDiagram {

    static final int SCALE = 2, RH = 26, HEAD = 30, KEYW = 58;
    static final Font HEAD_FONT = new Font("Arial", Font.BOLD, 13);
    static final Font ROW = new Font("Arial", Font.PLAIN, 13);
    static final Font ROW_PK = new Font("Arial", Font.BOLD, 13);
    static final Font LABEL = new Font("Arial", Font.PLAIN, 12);
    static final Color[] BLUE = {new Color(0x1BA1E2), new Color(0x006EAF)};
    static final Color[] GREEN = {new Color(0x60A917), new Color(0x2D7600)};
    static final Color[] PURPLE = {new Color(0x6A00FF), new Color(0x3700CC)};
    static final Color[] ORANGE = {new Color(0xFA6800), new Color(0xC73500)};
    static final Color[] TEAL = {new Color(0x00ABA9), new Color(0x007B79)};
    static Graphics2D g;
    static final FontRenderContext FRC = new FontRenderContext(null, true, true);

    enum End { ONE_ONLY, ZERO_ONE, ONE_MANY, ZERO_MANY }

    static final class Table {
        final String name;
        final Color[] colour;
        final List<String[]> rows = new ArrayList<>(); // {key, text}
        int pkRows;
        double cx, top, w, h;

        Table(String name, Color[] colour, String... spec) {
            this.name = name;
            this.colour = colour;
            for (String s : spec) {
                int bar = s.indexOf('|');
                String key = s.substring(0, bar), text = s.substring(bar + 1);
                rows.add(new String[]{key, text});
                if (key.startsWith("PK")) {
                    pkRows++;
                }
            }
            double max = HEAD_FONT.getStringBounds(name, FRC).getWidth() + 20 - KEYW;
            for (String[] r : rows) {
                max = Math.max(max, ROW_PK.getStringBounds(r[1], FRC).getWidth());
            }
            w = Math.max(240, Math.ceil(max) + KEYW + 24);
            h = HEAD + rows.size() * RH;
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
        /** y of the middle of row i (0-based), for lines that should meet a key column. */
        double rowY(int i) { return top + HEAD + i * RH + RH / 2.0; }
    }

    public static void main(String[] args) throws Exception {
        Table user = new Table("USER", BLUE,
                "PK|userId : int", "|fullName : String", "|email : String", "UQ|username : String",
                "|passwordHash : String", "|role : String");
        Table rider = new Table("RIDER", GREEN,
                "PK,FK|userId : int", "|contactNumber : String", "|vehicle : String", "|isActive : boolean");
        Table customer = new Table("CUSTOMER", GREEN,
                "PK,FK|userId : int", "FK|serviceAreaId : int", "|businessName : String", "|contactNumber : String",
                "|deliveryAddress : String", "|membershipStatus : String", "|membershipDocuments : String",
                "|registeredOn : Date");
        Table admin = new Table("ADMINISTRATOR", GREEN,
                "PK,FK|userId : int", "|adminLevel : String");
        Table supplier = new Table("SUPPLIER", GREEN,
                "PK,FK|userId : int", "|companyName : String", "|category : String", "|contactNumber : String",
                "|address : String", "|isVerified : boolean");
        Table area = new Table("SERVICE_AREA", TEAL,
                "PK|areaId : int", "UQ|barangay : String", "|district : String", "|distanceKm : double",
                "|isActive : boolean");
        Table order = new Table("ORDER", ORANGE,
                "PK|orderId : int", "FK|customerId : int", "|orderDate : DateTime", "|status : String",
                "|fulfillment : String", "|notes : String", "|totalAmount : double");
        Table item = new Table("ORDERITEM", ORANGE,
                "PK|orderItemId : int", "FK|orderId : int", "FK|productId : int", "|quantity : int",
                "|appliedUnitPrice : double", "|pricingLabel : String");
        Table product = new Table("PRODUCT", PURPLE,
                "PK|productId : int", "FK|supplierId : int", "|name : String", "|category : String", "|unit : String",
                "|retailPrice : double", "|wholesalePrice : double", "|wholesaleMinQty : int",
                "|memberDiscountPercent : double", "|stockQuantity : int", "|reorderLevel : int");
        Table delivery = new Table("DELIVERY", ORANGE,
                "PK|deliveryId : int", "FK,UQ|orderId : int", "FK|serviceAreaId : int", "FK|riderId : int (nullable)",
                "|address : String", "|distanceKm : double", "|feeBeforeDiscount : double",
                "|memberDiscountAmount : double", "|deliveryFee : double", "|status : String",
                "|dispatchDetails : String", "|lastUpdated : DateTime");
        Table settings = new Table("DELIVERY_SETTINGS", TEAL,
                "PK|settingsId : int", "|baseFee : double", "|ratePerKm : double", "|maxDistanceKm : double",
                "|memberDeliveryDiscountPercent : double");
        Table restock = new Table("RESTOCKTRANSACTION", PURPLE,
                "PK|restockId : int", "FK|supplierId : int", "FK|productId : int", "|quantityAdded : int",
                "|unitCost : double", "|restockCost : double", "|restockDate : Date", "|remarks : String");

        // ---- layout (same arrangement as the class diagram)
        double c1 = 250, c2 = 640, c3 = 1030, c4 = 1420;
        user.at((c2 + c3) / 2, 20);
        double r2 = user.bottom() + 70;
        rider.at(c1, r2);
        customer.at(c2, r2);
        admin.at(c3, r2);
        supplier.at(c4, r2);
        double r2b = max(rider.bottom(), customer.bottom(), admin.bottom(), supplier.bottom());
        double r3 = r2b + 70;
        area.at(c1, r3);
        order.at(c2, r3);
        item.at(c3, r3);
        product.at(c4, r3);
        double r3b = max(area.bottom(), order.bottom(), item.bottom(), product.bottom());
        double gapX12 = (area.right() + order.left()) / 2;
        double r4 = Math.max(r3b, order.bottom()) + 70;
        delivery.at((c1 + gapX12) / 2 + 10, r4);
        restock.at(c4, Math.max(r4, product.bottom() + 70));
        settings.at(delivery.right() + 110 + settings.w / 2, r4 + 40);
        double marginL = 46;
        double marginR = max(supplier.right(), product.right(), restock.right()) + 46;
        int W = (int) (marginR + 64);
        int H = (int) (max(delivery.bottom(), settings.bottom() + 30, restock.bottom()) + 24);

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

        // ---- USER 1 : 0..1 each role table (table-per-subtype, shared key userId)
        double busY = r2 - 34;
        line(user.cx, user.bottom(), user.cx, busY);
        line(c1, busY, c4, busY);
        ends.add(() -> end(user.cx, user.bottom(), 0, 1, End.ONE_ONLY));
        for (Table t : new Table[]{rider, customer, admin, supplier}) {
            line(t.cx, busY, t.cx, t.top);
            ends.add(() -> end(t.cx, t.top, 0, -1, End.ZERO_ONE));
        }
        label("is a", user.cx + 8, busY - 8);

        // CUSTOMER 1 : 0..* ORDER (places)
        line(c2, customer.bottom(), c2, order.top);
        ends.add(() -> end(c2, customer.bottom(), 0, 1, End.ONE_ONLY));
        ends.add(() -> end(c2, order.top, 0, -1, End.ZERO_MANY));
        label("places", c2 + 8, (customer.bottom() + order.top) / 2 + 5);

        // SERVICE_AREA 1 : 0..* CUSTOMER (located in)
        double gapY23 = (r2b + r3) / 2;
        double cx0 = customer.left() + 28;
        poly(cx0, customer.bottom(), cx0, gapY23, c1, gapY23, c1, area.top);
        ends.add(() -> end(cx0, customer.bottom(), 0, 1, End.ZERO_MANY));
        ends.add(() -> end(c1, area.top, 0, -1, End.ONE_ONLY));
        labelC("located in", (c1 + cx0) / 2, gapY23 - 6);

        // RIDER 0..1 : 0..* DELIVERY, round the left margin
        double dRiderY = delivery.rowY(3);
        poly(rider.left(), rider.cy(), marginL, rider.cy(), marginL, dRiderY, delivery.left(), dRiderY);
        ends.add(() -> end(rider.left(), rider.cy(), -1, 0, End.ZERO_ONE));
        ends.add(() -> end(delivery.left(), dRiderY, -1, 0, End.ZERO_MANY));
        label("delivers", marginL + 6, rider.cy() + 17);

        // SERVICE_AREA 1 : 0..* DELIVERY
        line(c1, area.bottom(), c1, delivery.top);
        ends.add(() -> end(c1, area.bottom(), 0, 1, End.ONE_ONLY));
        ends.add(() -> end(c1, delivery.top, 0, -1, End.ZERO_MANY));
        label("destination", c1 - 76, (area.bottom() + delivery.top) / 2 + 5);

        // ORDER 1 : 0..1 DELIVERY
        double oy = order.rowY(0);
        poly(order.left(), oy, gapX12, oy, gapX12, delivery.top);
        ends.add(() -> end(order.left(), oy, -1, 0, End.ONE_ONLY));
        ends.add(() -> end(gapX12, delivery.top, 0, -1, End.ZERO_ONE));
        label("ships by", gapX12 + 8, (oy + delivery.top) / 2 + 5);

        // ORDER 1 : 1..* ORDERITEM
        double iy = item.rowY(1);
        line(order.right(), iy, item.left(), iy);
        ends.add(() -> end(order.right(), iy, 1, 0, End.ONE_ONLY));
        ends.add(() -> end(item.left(), iy, -1, 0, End.ONE_MANY));
        labelC("contains", (order.right() + item.left()) / 2, iy - 8);

        // PRODUCT 1 : 0..* ORDERITEM
        double py = item.rowY(2);
        line(item.right(), py, product.left(), py);
        ends.add(() -> end(item.right(), py, 1, 0, End.ZERO_MANY));
        ends.add(() -> end(product.left(), py, -1, 0, End.ONE_ONLY));

        // SUPPLIER 1 : 0..* PRODUCT
        line(c4, supplier.bottom(), c4, product.top);
        ends.add(() -> end(c4, supplier.bottom(), 0, 1, End.ONE_ONLY));
        ends.add(() -> end(c4, product.top, 0, -1, End.ZERO_MANY));
        label("supplies", c4 - 60, (supplier.bottom() + product.top) / 2 + 5);

        // PRODUCT 1 : 0..* RESTOCKTRANSACTION
        line(c4, product.bottom(), c4, restock.top);
        ends.add(() -> end(c4, product.bottom(), 0, 1, End.ONE_ONLY));
        ends.add(() -> end(c4, restock.top, 0, -1, End.ZERO_MANY));
        label("restocked by", c4 - 88, (product.bottom() + restock.top) / 2 + 5);

        // SUPPLIER 1 : 0..* RESTOCKTRANSACTION, round the right margin
        double ry = restock.rowY(1);
        poly(supplier.right(), supplier.cy(), marginR, supplier.cy(), marginR, ry, restock.right(), ry);
        ends.add(() -> end(supplier.right(), supplier.cy(), 1, 0, End.ONE_ONLY));
        ends.add(() -> end(restock.right(), ry, 1, 0, End.ZERO_MANY));
        label("delivers", marginR + 6, (supplier.cy() + ry) / 2 - 8);
        label("stock", marginR + 6, (supplier.cy() + ry) / 2 + 8);

        for (Table t : new Table[]{user, rider, customer, admin, supplier, area, order, item, product, delivery,
            settings, restock}) {
            draw(t);
        }
        g.setFont(new Font("Arial", Font.ITALIC, 12));
        g.setColor(Color.BLACK);
        centre("One row: the fee settings read whenever", settings.cx, settings.bottom() + 18);
        centre("a delivery fee is computed.", settings.cx, settings.bottom() + 33);
        for (Runnable r : ends) {
            r.run();
        }

        g.dispose();
        File out = new File(args[0]);
        out.getParentFile().mkdirs();
        ImageIO.write(img, "png", out);
        System.out.println("wrote " + out + " " + img.getWidth() + "x" + img.getHeight());
    }

    static double max(double... v) {
        double m = v[0];
        for (double d : v) {
            m = Math.max(m, d);
        }
        return m;
    }

    static void draw(Table t) {
        double x = t.left(), y = t.top;
        g.setColor(Color.WHITE);
        g.fill(new Rectangle2D.Double(x, y, t.w, t.h));
        g.setColor(t.colour[0]);
        g.fill(new Rectangle2D.Double(x, y, t.w, HEAD));
        g.setColor(Color.WHITE);
        g.setFont(HEAD_FONT);
        centre(t.name, t.cx, y + 20);
        g.setColor(t.colour[1]);
        g.setStroke(new BasicStroke(1.3f));
        g.draw(new Rectangle2D.Double(x, y, t.w, t.h));
        g.draw(new Line2D.Double(x, y + HEAD, x + t.w, y + HEAD));
        g.draw(new Line2D.Double(x + KEYW, y + HEAD, x + KEYW, y + t.h));
        double sep = y + HEAD + t.pkRows * RH;
        g.draw(new Line2D.Double(x, sep, x + t.w, sep));
        for (int i = 0; i < t.rows.size(); i++) {
            String[] r = t.rows.get(i);
            double base = y + HEAD + i * RH + 17;
            boolean pk = i < t.pkRows;
            g.setColor(Color.BLACK);
            g.setFont(ROW_PK);
            centre(r[0], x + KEYW / 2.0, base);
            g.setFont(pk ? ROW_PK : ROW);
            g.drawString(r[1], (float) (x + KEYW + 10), (float) base);
            if (pk) {
                double tw = g.getFontMetrics().stringWidth(r[1]);
                g.draw(new Line2D.Double(x + KEYW + 10, base + 2, x + KEYW + 10 + tw, base + 2));
            }
        }
    }

    /**
     * Crow's-foot end at (x,y) on a table edge; (dx,dy) points away from the table along the line.
     */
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
