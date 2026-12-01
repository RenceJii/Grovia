import java.io.*;
import java.nio.file.*;
import java.util.*;
import java.util.zip.*;

/**
 * Copies a .docx entry by entry into a new file, replacing the entries named on the command line.
 * Usage: java DocxPatch.java in.docx out.docx entry=file [entry=file ...]. Never writes to in.docx.
 */
public class DocxPatch {
    public static void main(String[] a) throws Exception {
        Path in = Paths.get(a[0]), out = Paths.get(a[1]);
        if (Files.exists(out) && Files.isSameFile(in, out)) {
            throw new IllegalArgumentException("refusing to overwrite the input");
        }
        Map<String, Path> repl = new LinkedHashMap<>();
        for (int i = 2; i < a.length; i++) {
            int eq = a[i].indexOf('=');
            repl.put(a[i].substring(0, eq), Paths.get(a[i].substring(eq + 1)));
        }
        Set<String> done = new HashSet<>();
        try (ZipInputStream zin = new ZipInputStream(new FileInputStream(in.toFile()));
             ZipOutputStream zout = new ZipOutputStream(new FileOutputStream(out.toFile()))) {
            for (ZipEntry e; (e = zin.getNextEntry()) != null; ) {
                if (e.isDirectory()) {
                    continue; // folder entries make some Word hosts refuse the file
                }
                byte[] data = zin.readAllBytes();
                Path r = repl.get(e.getName());
                if (r != null) {
                    data = Files.readAllBytes(r);
                    done.add(e.getName());
                }
                ZipEntry n = new ZipEntry(e.getName());
                n.setTime(e.getTime());
                zout.putNextEntry(n);
                zout.write(data);
                zout.closeEntry();
            }
        }
        for (String k : repl.keySet()) {
            if (!done.contains(k)) {
                throw new IllegalStateException("entry not found in the input: " + k);
            }
        }
        System.out.println("wrote " + out + " (" + Files.size(out) + " bytes), replaced " + done);
    }
}
