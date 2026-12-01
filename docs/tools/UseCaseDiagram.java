import java.awt.*;
import java.awt.geom.*;
import java.awt.image.BufferedImage;
import java.io.File;
import javax.imageio.ImageIO;

/** Draws the Grovia use case diagram (four actors, UML, black on white) to a PNG at 2x. */
public class UseCaseDiagram {

    static final int W = 1800, H = 1250, SCALE = 2;
    static final int AX = 520, BX = 900, CX = 1290;   // column centres
    static final int AW = 290, BW = 270, CW = 300, EH = 50;
    static Graphics2D g;

    public static void main(String[] args) throws Exception {
        BufferedImage img = new BufferedImage(W * SCALE, H * SCALE, BufferedImage.TYPE_INT_RGB);
        g = img.createGraphics();
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        g.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
        g.setRenderingHint(RenderingHints.KEY_STROKE_CONTROL, RenderingHints.VALUE_STROKE_PURE);
        g.scale(SCALE, SCALE);
        g.setColor(Color.WHITE);
        g.fillRect(0, 0, W, H);
        g.setColor(Color.BLACK);

        // system boundary
        int bx = 300, by = 195, bw = 1200, bh = 1020;
        g.setStroke(new BasicStroke(1.6f));
        g.drawRect(bx, by, bw, bh);
        g.setFont(new Font("Arial", Font.BOLD, 20));
        g.drawString("Grovia: Grocery Wholesale Distribution System", bx + 20, by + 33);

        // ---- actors
        int ux = 900, uy = 70;                 // abstract User, above the boundary
        stickFigure(ux, uy);
        g.setFont(new Font("Arial", Font.ITALIC, 18));
        centerText("User {abstract}", ux, uy + 92);

        int lx = 150, clientY = 550, supplierY = 920, riderY = 1100;
        int adminX = 1650, adminY = 696;
        actor("Client", lx, clientY);
        actor("Supplier", lx, supplierY);
        actor("Rider", lx, riderY);
        actor("Administrator", adminX, adminY);

        // ---- generalization (shared-target style): every role is a User
        int headY = uy - 36;
        g.setStroke(new BasicStroke(1.4f));
        int trunkL = 50, trunkR = 1755;
        for (int y : new int[]{clientY, supplierY, riderY}) {
            g.draw(new Line2D.Double(lx - 18, y - 36, trunkL, y - 36));
        }
        g.draw(new Line2D.Double(trunkL, riderY - 36, trunkL, headY));
        g.draw(new Line2D.Double(trunkL, headY, ux - 18 - 16, headY));
        triangle(ux - 18, headY, 1);
        g.draw(new Line2D.Double(adminX + 18, adminY - 36, trunkR, adminY - 36));
        g.draw(new Line2D.Double(trunkR, adminY - 36, trunkR, headY));
        g.draw(new Line2D.Double(trunkR, headY, ux + 18 + 16, headY));
        triangle(ux + 18, headY, -1);

        // ---- use cases
        int signInY = 262;
        useCase("Sign In", BX, signInY, BW);
        g.setStroke(new BasicStroke(1.3f));
        g.draw(new Line2D.Double(ux, uy + 98, BX, signInY - EH / 2.0));

        String[] client = {"Browse Products", "Place Order", "Request Delivery", "Track Order", "Cancel Order",
            "Apply for Membership"};
        int[] clientYs = {330, 410, 530, 610, 690, 770};
        String[] supplier = {"Update Listings & Stock", "Prepare Order"};
        int[] supplierYs = {880, 960};
        String[] rider = {"Update Delivery Status"};
        int[] riderYs = {1100};
        String[] admin = {"View Dashboard", "Manage Products", "Manage Orders", "Manage Deliveries",
            "Manage Pricing & Discounts", "Record Restock", "Manage Customers", "Approve Membership",
            "Manage Suppliers", "Manage Riders", "Manage Service Areas", "Manage Administrators"};
        int[] adminYs = new int[admin.length];
        for (int i = 0; i < admin.length; i++) {
            adminYs[i] = 300 + i * 72;
        }

        // associations: plain lines, drawn before the ellipses so the ellipses sit on top
        g.setStroke(new BasicStroke(1.3f));
        double aLeft = AX - AW / 2.0, cRight = CX + CW / 2.0;
        for (int y : clientYs) {
            g.draw(new Line2D.Double(lx + 26, clientY + 6, aLeft, y));
        }
        for (int y : supplierYs) {
            g.draw(new Line2D.Double(lx + 26, supplierY + 6, aLeft, y));
        }
        for (int y : riderYs) {
            g.draw(new Line2D.Double(lx + 26, riderY + 6, aLeft, y));
        }
        for (int y : adminYs) {
            g.draw(new Line2D.Double(adminX - 26, adminY + 6, cRight, y));
        }

        for (int i = 0; i < client.length; i++) {
            useCase(client[i], AX, clientYs[i], AW);
        }
        for (int i = 0; i < supplier.length; i++) {
            useCase(supplier[i], AX, supplierYs[i], AW);
        }
        useCase(rider[0], AX, riderYs[0], AW);
        for (int i = 0; i < admin.length; i++) {
            useCase(admin[i], CX, adminYs[i], CW);
        }
        int stockY = 410, feeY = 530;
        useCase("Check Stock Availability", BX, stockY, BW);
        useCase("Calculate Delivery Fee", BX, feeY, BW);

        // ---- include / extend (dashed, open arrowhead)
        double aRight = AX + AW / 2.0, bLeft = BX - BW / 2.0, bRight = BX + BW / 2.0, cLeft = CX - CW / 2.0;
        int placeY = clientYs[1], requestY = clientYs[2];
        int ordersY = adminYs[2], deliveriesY = adminYs[3];
        dep(aRight, placeY, bLeft, stockY);
        label("«include»", (aRight + bLeft) / 2, placeY - 9, false);
        dep(aRight, requestY, bLeft, feeY);
        label("«include»", (aRight + bLeft) / 2, requestY - 9, false);
        dep(cLeft, ordersY, bRight, stockY);
        label("«include»", (cLeft + bRight) / 2 + 6, stockY - 6, false);
        dep(cLeft, deliveriesY, bRight, feeY);
        label("«include»", (cLeft + bRight) / 2, feeY + 20, false);
        // Request Delivery extends Place Order when the client chooses delivery
        dep(AX, requestY - EH / 2.0, AX, placeY + EH / 2.0);
        labelLeft("«extend»", AX + 12, 466, false);
        labelLeft("{client chooses delivery}", AX + 12, 484, true);

        // ---- notes (dashed anchors, no arrowheads)
        int nx = 715, nw = 370;
        int feeNoteY = 625;
        anchor(BX, feeNoteY, BX, feeY + EH / 2.0);
        note(nx, feeNoteY, nw, new String[]{
            "Delivery fee = base fee + rate per km × the",
            "barangay's distance from the Cebu City hub",
            "(entered by the Administrator in Service",
            "Areas). Members get the delivery discount.",
            "Barangays beyond the maximum distance",
            "are refused."});
        int statusNoteY = 875;
        int[] prepY = {960, 1100};
        for (int y : prepY) {
            anchor(nx, statusNoteY + 50, aRight, y);
        }
        note(nx, statusNoteY, nw, new String[]{
            "Order status: Pending → Preparing (Supplier)",
            "→ Out for Delivery → Delivered (Rider)",
            "→ Completed (Administrator).",
            "The client may cancel only while Pending."});

        g.dispose();
        File out = new File(args[0]);
        out.getParentFile().mkdirs();
        ImageIO.write(img, "png", out);
        System.out.println("wrote " + out + " " + img.getWidth() + "x" + img.getHeight());
    }

    static void actor(String name, int x, int y) {
        stickFigure(x, y);
        g.setFont(new Font("Arial", Font.PLAIN, 18));
        centerText(name, x, y + 92);
    }

    static void useCase(String text, int cx, int cy, int w) {
        Ellipse2D e = new Ellipse2D.Double(cx - w / 2.0, cy - EH / 2.0, w, EH);
        g.setColor(Color.WHITE);
        g.fill(e);
        g.setColor(Color.BLACK);
        g.setStroke(new BasicStroke(1.6f));
        g.draw(e);
        g.setFont(new Font("Arial", Font.PLAIN, 17));
        centerText(text, cx, cy + 5);
    }

    static void stickFigure(int x, int y) {
        g.setColor(Color.BLACK);
        g.setStroke(new BasicStroke(2f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
        g.draw(new Ellipse2D.Double(x - 14, y - 50, 28, 28));
        g.draw(new Line2D.Double(x, y - 22, x, y + 30));
        g.draw(new Line2D.Double(x - 28, y + 4, x + 28, y + 4));
        g.draw(new Line2D.Double(x, y + 30, x - 22, y + 66));
        g.draw(new Line2D.Double(x, y + 30, x + 22, y + 66));
    }

    /** Hollow generalization triangle with its tip at (x,y), pointing right (dir 1) or left (dir -1). */
    static void triangle(double x, double y, int dir) {
        Path2D p = new Path2D.Double();
        p.moveTo(x, y);
        p.lineTo(x - dir * 16, y - 9);
        p.lineTo(x - dir * 16, y + 9);
        p.closePath();
        g.setColor(Color.WHITE);
        g.fill(p);
        g.setColor(Color.BLACK);
        g.setStroke(new BasicStroke(1.4f));
        g.draw(p);
    }

    /** Dashed dependency with an open arrowhead at (x2,y2). */
    static void dep(double x1, double y1, double x2, double y2) {
        g.setColor(Color.BLACK);
        g.setStroke(new BasicStroke(1.4f, BasicStroke.CAP_BUTT, BasicStroke.JOIN_MITER, 10f, new float[]{7f, 5f}, 0f));
        g.draw(new Line2D.Double(x1, y1, x2, y2));
        g.setStroke(new BasicStroke(1.4f));
        double ang = Math.atan2(y2 - y1, x2 - x1);
        double len = 13, spread = Math.toRadians(26);
        g.draw(new Line2D.Double(x2, y2, x2 - len * Math.cos(ang - spread), y2 - len * Math.sin(ang - spread)));
        g.draw(new Line2D.Double(x2, y2, x2 - len * Math.cos(ang + spread), y2 - len * Math.sin(ang + spread)));
    }

    /** UML note: rectangle with a folded top-right corner. */
    static void note(int x, int y, int w, String[] lines) {
        int fold = 14, lh = 19, h = lines.length * lh + 18;
        Path2D p = new Path2D.Double();
        p.moveTo(x, y);
        p.lineTo(x + w - fold, y);
        p.lineTo(x + w, y + fold);
        p.lineTo(x + w, y + h);
        p.lineTo(x, y + h);
        p.closePath();
        g.setColor(Color.WHITE);
        g.fill(p);
        g.setColor(Color.BLACK);
        g.setStroke(new BasicStroke(1.3f));
        g.draw(p);
        g.draw(new Line2D.Double(x + w - fold, y, x + w - fold, y + fold));
        g.draw(new Line2D.Double(x + w - fold, y + fold, x + w, y + fold));
        g.setFont(new Font("Arial", Font.PLAIN, 14));
        for (int i = 0; i < lines.length; i++) {
            g.drawString(lines[i], x + 12, y + 22 + i * lh);
        }
    }

    static void anchor(double x1, double y1, double x2, double y2) {
        g.setColor(Color.BLACK);
        g.setStroke(new BasicStroke(1.2f, BasicStroke.CAP_BUTT, BasicStroke.JOIN_MITER, 10f, new float[]{4f, 4f}, 0f));
        g.draw(new Line2D.Double(x1, y1, x2, y2));
    }

    static void label(String s, double cx, double baseline, boolean italic) {
        g.setFont(new Font("Arial", italic ? Font.ITALIC : Font.PLAIN, italic ? 14 : 15));
        int w = g.getFontMetrics().stringWidth(s);
        labelLeft(s, cx - w / 2.0, baseline, italic);
    }

    static void labelLeft(String s, double x, double baseline, boolean italic) {
        g.setFont(new Font("Arial", italic ? Font.ITALIC : Font.PLAIN, italic ? 14 : 15));
        FontMetrics fm = g.getFontMetrics();
        int w = fm.stringWidth(s);
        g.setColor(Color.WHITE);
        g.fillRect((int) x - 3, (int) baseline - fm.getAscent(), w + 6, fm.getHeight());
        g.setColor(Color.BLACK);
        g.drawString(s, (float) x, (float) baseline);
    }

    static void centerText(String s, int cx, int baseline) {
        FontMetrics fm = g.getFontMetrics();
        g.drawString(s, cx - fm.stringWidth(s) / 2, baseline);
    }
}
