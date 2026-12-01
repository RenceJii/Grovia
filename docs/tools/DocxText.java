import java.io.*;
import java.nio.file.*;
import java.util.*;
import java.util.regex.*;
import java.util.zip.*;

/** Prints a .docx as text (headings, tables, image markers) and extracts its media. Read-only on the input. */
public class DocxText {
    public static void main(String[] a) throws Exception {
        Path out = Paths.get(a[1]);
        Files.createDirectories(out.resolve("media"));
        String doc = null, rels = "";
        try (ZipInputStream z = new ZipInputStream(new FileInputStream(a[0]))) {
            for (ZipEntry e; (e = z.getNextEntry()) != null; ) {
                String n = e.getName();
                byte[] b = z.readAllBytes();
                if (n.equals("word/document.xml")) {
                    doc = new String(b, "UTF-8");
                } else if (n.equals("word/_rels/document.xml.rels")) {
                    rels = new String(b, "UTF-8");
                } else if ((n.startsWith("word/media/") || n.startsWith("media/")) && !n.contains("..")) {
                    Files.write(out.resolve("media").resolve(Paths.get(n).getFileName()), b);
                }
            }
        }
        Map<String, String> rid = new HashMap<>();
        Matcher r = Pattern.compile("<Relationship [^>]*>").matcher(rels);
        while (r.find()) {
            Matcher id = Pattern.compile("Id=\"([^\"]+)\"").matcher(r.group());
            Matcher t = Pattern.compile("Target=\"([^\"]+)\"").matcher(r.group());
            if (id.find() && t.find()) {
                rid.put(id.group(1), t.group(1));
            }
        }
        String x = doc;
        x = x.replaceAll("<w:pStyle w:val=\"(Heading[0-9]|Title|Subtitle)\"/>", "\u0001$1\u0002");
        Matcher bm = Pattern.compile("r:embed=\"([^\"]+)\"").matcher(x);
        StringBuffer sb = new StringBuffer();
        while (bm.find()) {
            bm.appendReplacement(sb, Matcher.quoteReplacement(">\u0003[IMAGE " + rid.getOrDefault(bm.group(1), bm.group(1)) + "]\u0004<x "));
        }
        bm.appendTail(sb);
        x = sb.toString();
        x = x.replace("<w:tab/>", "\t").replace("<w:br/>", "\n");
        x = x.replace("</w:tc>", " | ").replace("</w:tr>", "\n").replace("<w:tbl>", "\n[TABLE]\n").replace("</w:tbl>", "[/TABLE]\n");
        x = x.replace("</w:p>", "\n");
        x = x.replaceAll("(?s)<w:delText[^>]*>.*?</w:delText>", "");
        x = x.replaceAll("<[^>]+>", "");
        x = x.replace("\u0003", "").replace("\u0004", "");
        x = x.replaceAll("\u0001(Heading[0-9]|Title|Subtitle)\u0002", "\n## [$1] ");
        x = x.replace("&lt;", "<").replace("&gt;", ">").replace("&quot;", "\"").replace("&apos;", "'").replace("&amp;", "&");
        x = x.replaceAll("\n[ \t]*(\n[ \t]*)+", "\n\n");
        Files.writeString(out.resolve("document.txt"), x);
        System.out.println(x.length() + " chars; media files: " + out.resolve("media").toFile().list().length);
    }
}
