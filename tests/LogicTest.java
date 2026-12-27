package org.galleryathome.tv;
import java.io.*;
import java.net.URL;
import java.nio.file.Files;
import java.util.*;
import javax.xml.parsers.DocumentBuilderFactory;

public final class LogicTest {
    static void check(boolean yes) {
        if (!yes) throw new AssertionError();
    }
    public static void main(String[] args) throws Exception {
        String version = DocumentBuilderFactory.newInstance().newDocumentBuilder()
                .parse(new File("app/src/main/AndroidManifest.xml"))
                .getDocumentElement().getAttribute("android:versionName");
        check(!version.isEmpty() && ImageDisk.USER_AGENT.startsWith("GalleryAtHomeTV/" + version + " "));
        check(ImageDisk.USER_AGENT.contains("https://github.com/niwaka-ame/gallery-at-home"));
        check(ImageDisk.USER_AGENT.matches("[ -~]+"));
        for (int count : new int[] {1, 2, 3, 30, 1450})
            for (int order = 0; order < 3; order++) {
                List<String> ids = new ArrayList<>();
                for (int i = 0; i < count; i++) ids.add("w" + i);
                Walk w = new Walk(ids, order, null, new Random(51));
                if (order == 1) check(w.id().equals("w" + (count - 1)));
                String prev = "";
                for (int round = 0; round < 5; round++) {
                    Set<String> seen = new HashSet<>();
                    for (int n = 0; n < count; n++) {
                        String cur = w.id();
                        check(cur.equals(prev) == (count == 1 && !prev.equals("")));
                        if (order < 2) check(cur.equals("w" + (order == 1 ? count - 1 - n : n)));
                        check(seen.add(cur));
                        List<String> predicted = w.upcoming();
                        check(w.id().equals(cur));
                        w.move(1);
                        String next = w.id();
                        if (count > 1) check(next.equals(predicted.get(0)));
                        w.move(-1);
                        check(cur.equals(w.id()));
                        w.move(1);
                        check(next.equals(w.id()));
                        prev = cur;
                    }
                    check(seen.size() == ids.size());
                }
                String cur = w.id();
                w.arrange((order + 1) % 3, cur);
                check(w.id().equals(cur));
                if (count > 1) {
                    w.removeCurrent();
                    check(w.size() == count - 1);
                    check(!w.id().equals(cur));
                } else {
                    w.removeCurrent();
                    check(w.size() == 0);
                }
            }
        List<String> r = Renditions.select("RMA", "https://iiif.micr.io/test",
                "https://iiif.micr.io/id/full/max/0/default.jpg", 1000, 600, 0, 1);
        check(r.get(0).contains("!1920,1080"));
        for (int level = 0; level < 5; level++) {
            r = Renditions.select("NMS",
                    "https://thumb.wikimedia.org/a.tif/lossy-page1-960px-a.tif.jpg",
                    "https://upload.wikimedia.org/a.tif", 5000, 4000, 200000000, level);
            for (String u : r) check(u.startsWith("https://thumb.") && u.endsWith(".jpg"));
        }
        check(ImageDisk.trusted(new URL("https://images2.metmuseum.org/a")));
        check(!ImageDisk.trusted(new URL("http://images.metmuseum.org/a")));
        check(!ImageDisk.trusted(new URL("https://example.org/a")));
        File dir = Files.createTempDirectory("gallery-test").toFile();
        try {
            for (int i = 0; i < 3; i++) {
                File f = new File(dir, i + ".img");
                try (RandomAccessFile writer = new RandomAccessFile(f, "rw")) {
                    writer.setLength(450000);
                }
                f.setLastModified(100000 + i * 2000);
            }
            File part = new File(dir, "download.part");
            check(part.createNewFile());
            ImageDisk disk = new ImageDisk(dir, 1);
            check(disk.used() == 900000);
            check(!new File(dir, "0.img").exists());
            check(!part.exists());
            disk.clear();
            check(disk.used() == 0);
        } finally {
            for (File f : dir.listFiles()) f.delete();
            dir.delete();
        }
        System.out.println(
                "Playback, prefetch, favourites, source selection and disk eviction passed.");
    }
}
