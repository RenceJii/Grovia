import java.awt.*;
import java.awt.geom.*;
import java.awt.font.FontRenderContext;
import java.awt.image.BufferedImage;
import java.io.File;
import javax.imageio.ImageIO;

/** Draws the Grovia class diagram (Figure 2) in the style of the original: grey headers, black lines. */
public class ClassDiagram {

    static final int SCALE = 2, LH = 17;
    static final Font NAME = new Font("Arial", Font.BOLD, 15);
    static final Font NAME_ITALIC = new Font("Arial", Font.BOLD | Font.ITALIC, 15);
    static final Font MEMBER = new Font("Arial", Font.PLAIN, 13);
    static final Font SMALL = new Font("Arial", Font.PLAIN, 12);
    static final Color HEADER = new Color(0xD9, 0xD9, 0xD9);
    static Graphics2D g;
    static FontRenderContext frc;

    static final class Box {
        final String name, stereo;
        final boolean italic;
        final String[] attrs, ops;
        double cx, top, w, h;

        Box(String name, String stereo, boolean italic, String[] attrs, String[] ops) {
            this.name = name;
            this.stereo = stereo;
            this.italic = italic;
            this.attrs = attrs;
            this.ops = ops;
            double max = width(italic ? NAME_ITALIC : NAME, name);
            if (stereo != null) {
                max = Math.max(max, width(MEMBER, stereo));
            }
            for (String s : attrs) {
                max = Math.max(max, width(MEMBER, s));
            }
            if (ops != null) {
                for (String s : ops) {
                    max = Math.max(max, width(MEMBER, s));
                }
            }
            w = Math.max(200, Math.ceil(max) + 26);
            h = headerH() + attrs.length * LH + 10 + (ops == null ? 0 : ops.length * LH + 10);
        }

        double headerH() {
            return stereo != null ? 44 : 28;
        }

        Box at(double cx, double top) {
            this.cx = cx;
            this.top = top;
            return this;
        }

        double left() { return cx - w / 2; }
        double right() { return cx + w / 2; }
        double bottom() { return top + h; }
        double cy() { return top + h / 2; }
    }

    static double width(Font f, String s) {
        return f.getStringBounds(s, frc).getWidth();
    }

    public static void main(String[] args) throws Exception {
        frc = new FontRenderContext(null, true, true);

        Box user = new Box("User {abstract}", null, true,
                new String[]{"- userId: int", "- fullName: String", "- email: String", "- username: String",
                    "- passwordHash: String"},
                new String[]{"+ login(username, password): boolean", "+ getRole(): String {abstract}"});
        Box rider = new Box("Rider", null, false,
                new String[]{"- contactNumber: String", "- vehicle: String", "- active: boolean"},
                new String[]{"+ dispatchLabel(): String"});
        Box customer = new Box("Customer", null, false,
                new String[]{"- businessName: String", "- contactNumber: String", "- deliveryAddress: String",
                    "- membershipStatus: MembershipStatus", "- membershipDocuments: String"},
                new String[]{"+ applyMembership(documents)", "+ placeOrder(order): boolean", "+ isMember(): boolean"});
        Box admin = new Box("Administrator", null, false,
                new String[]{"- adminLevel: String"},
                new String[]{"+ approveMembership(customer)", "+ denyMembership(customer)", "+ verifySupplier(supplier)"});
        Box supplier = new Box("Supplier", null, false,
                new String[]{"- companyName: String", "- category: String", "- contactNumber: String",
                    "- address: String", "- verified: boolean"},
                new String[]{"+ addProduct(product)", "+ updateStock(product, newQuantity)"});
        Box area = new Box("ServiceArea", null, false,
                new String[]{"- areaId: int", "- barangay: String", "- district: String", "- distanceKm: double",
                    "- active: boolean"},
                new String[]{});
        Box order = new Box("Order", null, false,
                new String[]{"- orderId: int", "- orderDate: LocalDateTime", "- status: OrderStatus",
                    "- fulfillment: FulfillmentType", "- notes: String", "- totalAmount: double"},
                new String[]{"+ calculateTotal(): double"});
        Box item = new Box("OrderItem", null, false,
                new String[]{"- orderItemId: int", "- quantity: int", "- appliedUnitPrice: double",
                    "- pricingLabel: String"},
                new String[]{"+ getLineTotal(): double"});
        Box product = new Box("Product", null, false,
                new String[]{"- productId: int", "- name: String", "- category: String", "- unit: String",
                    "- retailPrice: double", "- wholesalePrice: double", "- wholesaleMinQty: int",
                    "- memberDiscountPercent: double", "- stockQuantity: int", "- reorderLevel: int"},
                new String[]{"+ calculateUnitPrice(quantity, member): double", "+ isWholesaleApplicable(quantity): boolean",
                    "+ isLowStock(): boolean"});
        Box delivery = new Box("Delivery", null, false,
                new String[]{"- deliveryId: int", "- address: String", "- distanceKm: double",
                    "- feeBeforeDiscount: double", "- memberDiscountAmount: double", "- deliveryFee: double",
                    "- status: DeliveryStatus", "- dispatchDetails: String"},
                new String[]{"+ isWithinCebuCity(maxDistanceKm): boolean", "+ computeDeliveryFee(settings, member): double",
                    "+ hasDispatch(): boolean"});
        Box settings = new Box("DeliverySettings", null, false,
                new String[]{"- baseFee: double", "- ratePerKm: double", "- maxDistanceKm: double",
                    "- memberDeliveryDiscountPercent: double"},
                new String[]{});
        Box restock = new Box("RestockTransaction", null, false,
                new String[]{"- restockId: int", "- quantityAdded: int", "- unitCost: double",
                    "- restockCost: double", "- restockDate: LocalDate", "- remarks: String"},
                new String[]{"+ recordRestock()", "+ computeRestockCost(): double"});
        Box eOrder = new Box("OrderStatus", "«enumeration»", false,
                new String[]{"PENDING", "PREPARING", "OUT_FOR_DELIVERY", "DELIVERED", "COMPLETED", "CANCELLED"}, null);
        Box eDelivery = new Box("DeliveryStatus", "«enumeration»", false,
                new String[]{"PENDING", "OUT_FOR_DELIVERY", "DELIVERED", "FAILED"}, null);
        Box eMember = new Box("MembershipStatus", "«enumeration»", false,
                new String[]{"NONE", "PENDING", "APPROVED", "DENIED"}, null);
        Box eFulfil = new Box("FulfillmentType", "«enumeration»", false,
                new String[]{"DELIVERY", "PICKUP"}, null);

        // ---- layout
        double c1 = 250, c2 = 640, c3 = 1030, c4 = 1420;
        user.at((c2 + c3) / 2, 20);
        double r2 = user.bottom() + 70;
        rider.at(c1, r2);
        customer.at(c2, r2);
        admin.at(c3, r2);
        supplier.at(c4, r2);
        double r2b = max(rider.bottom(), customer.bottom(), admin.bottom(), supplier.bottom());
        double r3 = r2b + 64;
        area.at(c1, r3);
        order.at(c2, r3);
        item.at(c3, r3);
        product.at(c4, r3);
        double r3b = max(area.bottom(), order.bottom(), item.bottom(), product.bottom());
        double gapX12 = (area.right() + order.left()) / 2;
        double r4 = r3b + 60;
        delivery.at((c1 + gapX12) / 2 + 10, r4);
        settings.at(0, 0);
        settings.at(delivery.right() + 80 + settings.w / 2, delivery.cy() - settings.h / 2);
        restock.at(c4, r4);
        double r4b = max(delivery.bottom(), settings.bottom(), restock.bottom());
        double r5 = r4b + 50;
        eOrder.at(c1, r5);
        eDelivery.at(c2, r5);
        eMember.at(c3, r5);
        eFulfil.at(c4, r5);
        double marginL = 46;
        double marginR = max(supplier.right(), product.right(), restock.right()) + 46;
        int W = (int) (marginR + 64);
        int H = (int) (max(eOrder.bottom(), eDelivery.bottom(), eMember.bottom(), eFulfil.bottom()) + 24);

        BufferedImage img = new BufferedImage(W * SCALE, H * SCALE, BufferedImage.TYPE_INT_RGB);
        g = img.createGraphics();
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        g.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
        g.setRenderingHint(RenderingHints.KEY_STROKE_CONTROL, RenderingHints.VALUE_STROKE_PURE);
        g.setRenderingHint(RenderingHints.KEY_FRACTIONALMETRICS, RenderingHints.VALUE_FRACTIONALMETRICS_ON);
        g.scale(SCALE, SCALE);
        g.setColor(Color.WHITE);
        g.fillRect(0, 0, W, H);

        // ---- generalization: shared triangle under User, bus, drops to each subclass
        double busY = r2 - 30;
        solid();
        line(user.cx, user.bottom() + 16, user.cx, busY);
        line(c1, busY, c4, busY);
        for (Box b : new Box[]{rider, customer, admin, supplier}) {
            line(b.cx, busY, b.cx, b.top);
        }
        triangleUp(user.cx, user.bottom());

        // ---- associations
        // Customer 1 -- 0..* Order (places)
        line(c2, customer.bottom(), c2, order.top);
        text("1", c2 + 7, customer.bottom() + 15);
        text("0..*", c2 + 7, order.top - 6);
        text("places", c2 + 7, (customer.bottom() + order.top) / 2 + 5);

        // Customer 0..* -- 1 ServiceArea (located in)
        double gapY23 = (r2b + r3) / 2;
        double cx0 = customer.left() + 28;
        poly(cx0, customer.bottom(), cx0, gapY23, c1, gapY23, c1, area.top);
        text("0..*", cx0 + 7, customer.bottom() + 15);
        text("1", c1 + 7, area.top - 6);
        textC("located in", (c1 + cx0) / 2, gapY23 - 6);

        // Rider 0..1 -- 0..* Delivery (delivers), round the left margin
        poly(rider.left(), rider.cy(), marginL, rider.cy(), marginL, delivery.cy(), delivery.left(), delivery.cy());
        text("0..1", rider.left() - 34, rider.cy() - 6);
        text("delivers", marginL + 6, rider.cy() + 17);
        text("0..*", delivery.left() - 34, delivery.cy() - 6);

        // ServiceArea 1 -- 0..* Delivery (destination)
        line(c1, area.bottom(), c1, delivery.top);
        text("1", c1 + 7, area.bottom() + 15);
        text("0..*", c1 + 7, delivery.top - 6);
        text("destination", c1 - 76, (area.bottom() + delivery.top) / 2 + 5);

        // Order 1 -- 0..1 Delivery
        double oy = order.top + 70;
        poly(order.left(), oy, gapX12, oy, gapX12, delivery.top);
        text("1", order.left() - 12, oy - 6);
        text("0..1", gapX12 + 7, delivery.top - 6);
        text("ships by", gapX12 + 7, (oy + delivery.top) / 2 + 5);

        // Order 1 <>-- 1..* OrderItem (composition)
        double iy = order.top + 44;
        line(order.right() + 18, iy, item.left(), iy);
        diamond(order.right(), iy);
        text("1", order.right() + 22, iy - 7);
        text("1..*", item.left() - 30, iy - 7);
        textC("contains", (order.right() + item.left()) / 2, iy + 18);

        // OrderItem 0..* -- 1 Product
        line(item.right(), iy, product.left(), iy);
        text("0..*", item.right() + 6, iy - 7);
        text("1", product.left() - 12, iy - 7);

        // Supplier 1 -- 0..* Product (supplies)
        line(c4, supplier.bottom(), c4, product.top);
        text("1", c4 + 7, supplier.bottom() + 15);
        text("0..*", c4 + 7, product.top - 6);
        text("supplies", c4 - 62, (supplier.bottom() + product.top) / 2 + 5);

        // Product 1 -- 0..* RestockTransaction
        line(c4, product.bottom(), c4, restock.top);
        text("1", c4 + 7, product.bottom() + 15);
        text("0..*", c4 + 7, restock.top - 6);
        text("restocked by", c4 - 88, (product.bottom() + restock.top) / 2 + 5);

        // Supplier 1 -- 0..* RestockTransaction, round the right margin
        poly(supplier.right(), supplier.cy(), marginR, supplier.cy(), marginR, restock.cy(), restock.right(), restock.cy());
        text("1", supplier.right() + 7, supplier.cy() - 6);
        text("0..*", restock.right() + 7, restock.cy() - 6);
        text("delivers", marginR + 6, (supplier.cy() + restock.cy()) / 2 - 8);
        text("stock", marginR + 6, (supplier.cy() + restock.cy()) / 2 + 8);

        // Delivery ..> DeliverySettings («use»)
        dashed();
        line(delivery.right(), delivery.cy(), settings.left(), delivery.cy());
        solid();
        openArrow(settings.left(), delivery.cy(), 0);
        textC("«use»", (delivery.right() + settings.left()) / 2, delivery.cy() - 7);

        for (Box b : new Box[]{user, rider, customer, admin, supplier, area, order, item, product, delivery,
            settings, restock, eOrder, eDelivery, eMember, eFulfil}) {
            draw(b);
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

    static void draw(Box b) {
        double x = b.left(), y = b.top;
        g.setColor(Color.WHITE);
        g.fill(new Rectangle2D.Double(x, y, b.w, b.h));
        g.setColor(HEADER);
        g.fill(new Rectangle2D.Double(x, y, b.w, b.headerH()));
        g.setColor(Color.BLACK);
        g.setStroke(new BasicStroke(1.4f));
        g.draw(new Rectangle2D.Double(x, y, b.w, b.h));
        if (b.stereo != null) {
            g.setFont(MEMBER);
            centre(b.stereo, b.cx, y + 17);
            g.setFont(NAME);
            centre(b.name, b.cx, y + 36);
        } else {
            g.setFont(b.italic ? NAME_ITALIC : NAME);
            centre(b.name, b.cx, y + 20);
        }
        double yy = y + b.headerH();
        g.draw(new Line2D.Double(x, yy, x + b.w, yy));
        g.setFont(MEMBER);
        for (int i = 0; i < b.attrs.length; i++) {
            g.drawString(b.attrs[i], (float) (x + 10), (float) (yy + 18 + i * LH));
        }
        if (b.ops != null) {
            yy += b.attrs.length * LH + 10;
            g.draw(new Line2D.Double(x, yy, x + b.w, yy));
            for (int i = 0; i < b.ops.length; i++) {
                g.drawString(b.ops[i], (float) (x + 10), (float) (yy + 18 + i * LH));
            }
        }
    }

    static void centre(String s, double cx, double baseline) {
        g.drawString(s, (float) (cx - g.getFontMetrics().stringWidth(s) / 2.0), (float) baseline);
    }

    static void solid() {
        g.setColor(Color.BLACK);
        g.setStroke(new BasicStroke(1.4f));
    }

    static void dashed() {
        g.setColor(Color.BLACK);
        g.setStroke(new BasicStroke(1.4f, BasicStroke.CAP_BUTT, BasicStroke.JOIN_MITER, 10f, new float[]{7f, 5f}, 0f));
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

    /** Hollow generalization triangle with its tip touching the parent's bottom edge. */
    static void triangleUp(double x, double y) {
        Path2D p = new Path2D.Double();
        p.moveTo(x, y);
        p.lineTo(x - 10, y + 16);
        p.lineTo(x + 10, y + 16);
        p.closePath();
        g.setColor(Color.WHITE);
        g.fill(p);
        solid();
        g.draw(p);
    }

    /** Filled composition diamond on the whole's right edge at (x,y), pointing left. */
    static void diamond(double x, double y) {
        Path2D p = new Path2D.Double();
        p.moveTo(x, y);
        p.lineTo(x + 9, y - 6);
        p.lineTo(x + 18, y);
        p.lineTo(x + 9, y + 6);
        p.closePath();
        g.setColor(Color.BLACK);
        g.fill(p);
        g.draw(p);
    }

    /** Open arrowhead at (x,y); angle 0 means the line arrives travelling right. */
    static void openArrow(double x, double y, double ang) {
        double len = 13, spread = Math.toRadians(26);
        line(x, y, x - len * Math.cos(ang - spread), y - len * Math.sin(ang - spread));
        line(x, y, x - len * Math.cos(ang + spread), y - len * Math.sin(ang + spread));
    }

    static void text(String s, double x, double baseline) {
        g.setFont(SMALL);
        g.setColor(Color.BLACK);
        g.drawString(s, (float) x, (float) baseline);
    }

    static void textC(String s, double cx, double baseline) {
        g.setFont(SMALL);
        g.setColor(Color.BLACK);
        centre(s, cx, baseline);
    }
}
