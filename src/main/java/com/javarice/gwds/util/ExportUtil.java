package com.javarice.gwds.util;

import com.javarice.gwds.controller.RecordDetails;
import com.javarice.gwds.ui.components.Dialogs;
import com.javarice.gwds.ui.components.Toast;
import com.javarice.gwds.ui.table.Column;
import com.javarice.gwds.ui.table.RecordTableModel;
import com.javarice.gwds.ui.table.TableStyler;
import java.awt.Component;
import java.awt.print.PrinterException;
import java.io.BufferedWriter;
import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import javax.swing.JEditorPane;
import javax.swing.JFileChooser;
import javax.swing.JTable;
import javax.swing.filechooser.FileNameExtensionFilter;

/**
 * Commercial wholesale document utilities: CSV export for any table and formatted printable
 * receipts / pick lists for any record details dialog.
 */
public final class ExportUtil {

    private ExportUtil() {
    }

    /** Exports the currently visible rows and columns of {@code table} to a UTF-8 CSV file. */
    public static void exportTableToCsv(Component parent, JTable table, String baseName) {
        if (table == null || table.getRowCount() == 0) {
            Toast.info(parent, "There are no rows to export.");
            return;
        }
        JFileChooser chooser = new JFileChooser();
        chooser.setDialogTitle("Export CSV");
        chooser.setFileFilter(new FileNameExtensionFilter("CSV Spreadsheets (*.csv)", "csv"));
        String slug = baseName.toLowerCase().replaceAll("[^a-z0-9]+", "-").replaceAll("^-|-$", "");
        chooser.setSelectedFile(new File(slug + "-" + LocalDate.now() + ".csv"));
        if (chooser.showSaveDialog(parent) != JFileChooser.APPROVE_OPTION) {
            return;
        }
        File file = chooser.getSelectedFile();
        if (!file.getName().toLowerCase().endsWith(".csv")) {
            file = new File(file.getParentFile(), file.getName() + ".csv");
        }
        try (BufferedWriter out = Files.newBufferedWriter(file.toPath(), StandardCharsets.UTF_8)) {
            out.write('\uFEFF'); // UTF-8 BOM so Excel displays the peso sign (₱) properly
            RecordTableModel<?> rtm = table.getModel() instanceof RecordTableModel<?> m ? m : null;
            List<Integer> cols = new ArrayList<>();
            List<String> headers = new ArrayList<>();
            for (int c = 0; c < table.getColumnCount(); c++) {
                int mc = table.convertColumnIndexToModel(c);
                if (rtm != null && rtm.getColumns().get(mc).kind() == Column.Kind.IMAGE) {
                    continue;
                }
                cols.add(c);
                headers.add(csvCell(table.getColumnName(c)));
            }
            out.write(String.join(",", headers));
            out.newLine();
            for (int r = 0; r < table.getRowCount(); r++) {
                List<String> vals = new ArrayList<>(cols.size());
                for (int c : cols) {
                    Object raw = table.getValueAt(r, c);
                    int mc = table.convertColumnIndexToModel(c);
                    String text = rtm != null
                            ? TableStyler.format(rtm.getColumns().get(mc).kind(), raw)
                            : (raw == null ? "" : String.valueOf(raw));
                    vals.add(csvCell(text));
                }
                out.write(String.join(",", vals));
                out.newLine();
            }
            Toast.success(parent, "Exported " + table.getRowCount() + " rows to " + file.getName() + ".");
        } catch (IOException ex) {
            Dialogs.error(parent, "Export CSV Failed", ex.getMessage());
        }
    }

    /** Opens the system print / Save-as-PDF dialog for a clean commercial document of {@code d}. */
    public static void printDetails(Component parent, RecordDetails d) {
        if (d == null) {
            return;
        }
        StringBuilder html = new StringBuilder();
        html.append("<html><body style='font-family:Segoe UI,sans-serif;font-size:11pt;color:#0F172A;padding:12px;'>");
        html.append("<div style='border-bottom:2px solid #F59E0B;padding-bottom:8px;margin-bottom:12px;'>");
        html.append("<div style='font-size:9pt;color:#64748B;text-transform:uppercase;'>Grovia Wholesale Distribution • Cebu City</div>");
        html.append("<div style='font-size:16pt;font-weight:bold;margin-top:2px;'>").append(esc(d.getTitle())).append("</div>");
        if (d.getSubtitle() != null && !d.getSubtitle().isBlank()) {
            html.append("<div style='font-size:10pt;color:#475569;'>").append(esc(d.getSubtitle())).append("</div>");
        }
        if (d.getStatus() != null && !d.getStatus().isBlank()) {
            html.append("<div style='font-size:10pt;font-weight:bold;color:#1D4ED8;margin-top:4px;'>Status: ")
                    .append(esc(d.getStatus())).append("</div>");
        }
        html.append("</div><table style='width:100%;border-collapse:collapse;'>");
        for (RecordDetails.Row r : d.getRows()) {
            if (r.section) {
                html.append("<tr><td colspan='2' style='padding-top:10px;padding-bottom:4px;font-weight:bold;color:#1D4ED8;border-bottom:1px solid #CBD5E1;'>")
                        .append(esc(r.label)).append("</td></tr>");
            } else {
                html.append("<tr><td style='padding:4px 8px 4px 0;color:#64748B;width:36%;vertical-align:top;'>")
                        .append(esc(r.label)).append("</td><td style='padding:4px 0;font-weight:500;'>")
                        .append(esc(r.value)).append("</td></tr>");
            }
        }
        html.append("</table>");
        if (d.getExtraTitle() != null && !d.getExtraText().isEmpty()) {
            html.append("<div style='margin-top:14px;font-weight:bold;color:#1D4ED8;border-bottom:1px solid #CBD5E1;padding-bottom:4px;'>")
                    .append(esc(d.getExtraTitle())).append("</div><ul style='padding-left:18px;margin-top:6px;'>");
            for (String line : d.getExtraText()) {
                html.append("<li style='margin-bottom:4px;'>").append(esc(line)).append("</li>");
            }
            html.append("</ul>");
        }
        html.append("<div style='margin-top:18px;font-size:8.5pt;color:#94A3B8;'>Printed from Grovia on ")
                .append(Format.date(LocalDate.now())).append("</div></body></html>");

        JEditorPane pane = new JEditorPane("text/html", html.toString());
        pane.setEditable(false);
        pane.setSize(560, 720);
        try {
            if (pane.print()) {
                Toast.success(parent, "Document sent to printer / PDF.");
            }
        } catch (PrinterException ex) {
            Dialogs.error(parent, "Print Failed", ex.getMessage());
        }
    }

    private static String csvCell(String s) {
        if (s == null) {
            return "";
        }
        boolean quote = s.contains(",") || s.contains("\"") || s.contains("\n") || s.contains("\r");
        String clean = s.replace("\"", "\"\"");
        return quote ? "\"" + clean + "\"" : clean;
    }

    private static String esc(String s) {
        return s == null ? "" : s.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;");
    }
}
