package com.javarice.gwds.verify;

import com.javarice.gwds.ui.components.AppButton;
import com.javarice.gwds.ui.components.Glyphs;
import com.javarice.gwds.ui.theme.Theme;
import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.FlowLayout;
import java.awt.Font;
import java.awt.Graphics2D;
import java.awt.GridLayout;
import java.awt.image.BufferedImage;
import java.io.File;
import java.util.concurrent.atomic.AtomicInteger;
import javax.imageio.ImageIO;
import javax.swing.JFrame;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.SwingConstants;
import javax.swing.SwingUtilities;
import javax.swing.border.EmptyBorder;

/**
 * Demo window for the GROVIA 3D buttons: every variant in Normal / Hover / Pressed / Disabled,
 * plus a live button whose ActionListener counts clicks.
 * Run from NetBeans with "Run File". Optional argument: a PNG path to save a screenshot and exit.
 */
public final class ButtonShowcase {

    private ButtonShowcase() {
    }

    public static void main(String[] args) throws Exception {
        AtomicInteger clicks = new AtomicInteger();
        JFrame[] holder = new JFrame[1];
        AppButton[] live = new AppButton[2];
        SwingUtilities.invokeAndWait(() -> {
            Theme.install();
            JPanel grid = new JPanel(new GridLayout(0, 5, 18, 16));
            grid.setBackground(Color.WHITE);
            grid.setBorder(new EmptyBorder(24, 28, 12, 28));
            for (String h : new String[]{"Variant", "Normal", "Hover", "Pressed", "Disabled"}) {
                grid.add(label(h, true));
            }
            for (AppButton.Variant v : AppButton.Variant.values()) {
                grid.add(label(v.name(), false));
                for (int state = 0; state < 4; state++) {
                    AppButton b = new AppButton(v == AppButton.Variant.PRIMARY ? "Save Changes" : "Button", v);
                    if (state == 1) {
                        b.getModel().setRollover(true);
                    } else if (state == 2) {
                        b.getModel().setArmed(true);
                        b.getModel().setPressed(true);
                    } else if (state == 3) {
                        b.setEnabled(false);
                    }
                    JPanel cell = new JPanel(new FlowLayout(FlowLayout.LEFT, 0, 0));
                    cell.setOpaque(false);
                    cell.add(b);
                    grid.add(cell);
                }
            }
            JLabel counter = new JLabel("Clicks: 0");
            counter.setFont(Theme.font(Font.BOLD, 13));
            live[0] = new AppButton("Place Order", AppButton.Variant.PRIMARY);
            live[0].setIcon(Glyphs.of("orders", Theme.TEXT, 16));
            live[0].addActionListener(e -> counter.setText("Clicks: " + clicks.incrementAndGet()));
            live[1] = new AppButton("Disabled", AppButton.Variant.PRIMARY);
            live[1].addActionListener(e -> clicks.addAndGet(100));
            live[1].setEnabled(false);
            JPanel try1 = new JPanel(new FlowLayout(FlowLayout.LEFT, 12, 8));
            try1.setBackground(Theme.BG);
            try1.setBorder(new EmptyBorder(10, 22, 14, 22));
            try1.add(label("Try it (hover and click):", true));
            try1.add(live[0]);
            try1.add(live[1]);
            try1.add(counter);

            JFrame f = new JFrame("GROVIA — Button Showcase");
            f.setDefaultCloseOperation(JFrame.DISPOSE_ON_CLOSE);
            f.getContentPane().setLayout(new BorderLayout());
            f.getContentPane().add(grid, BorderLayout.CENTER);
            f.getContentPane().add(try1, BorderLayout.SOUTH);
            f.pack();
            f.setLocationRelativeTo(null);
            f.setVisible(true);
            holder[0] = f;
        });

        // self-check: listeners still fire, disabled buttons ignore clicks
        SwingUtilities.invokeAndWait(() -> {
            live[0].doClick();
            live[0].doClick();
            live[1].doClick();
        });
        boolean ok = clicks.get() == 2;
        System.out.println((ok ? "ok   " : "FAIL ") + "ActionListener fired twice; disabled button ignored (clicks=" + clicks.get() + ")");

        if (args.length > 0) {
            Thread.sleep(600); // let the hover animation finish
            SwingUtilities.invokeAndWait(() -> {
                JFrame f = holder[0];
                BufferedImage img = new BufferedImage(f.getContentPane().getWidth(), f.getContentPane().getHeight(), BufferedImage.TYPE_INT_RGB);
                Graphics2D g = img.createGraphics();
                f.getContentPane().paint(g);
                g.dispose();
                try {
                    ImageIO.write(img, "png", new File(args[0]));
                } catch (Exception e) {
                    throw new RuntimeException(e);
                }
                f.dispose();
            });
            System.exit(ok ? 0 : 1);
        }
    }

    private static JLabel label(String text, boolean bold) {
        JLabel l = new JLabel(text, SwingConstants.LEFT);
        l.setFont(Theme.font(bold ? Font.BOLD : Font.PLAIN, 12));
        l.setForeground(bold ? Theme.TEXT : Theme.MUTED);
        return l;
    }
}
