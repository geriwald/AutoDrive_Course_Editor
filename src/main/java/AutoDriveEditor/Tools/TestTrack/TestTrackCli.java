package AutoDriveEditor.Tools.TestTrack;

import AutoDriveEditor.RoadNetwork.MapNode;
import AutoDriveEditor.RoadNetwork.RoadMap;
import AutoDriveEditor.XMLConfig.GameXML;

import javax.imageio.ImageIO;
import java.awt.geom.Point2D;
import java.awt.geom.Rectangle2D;
import java.io.File;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.*;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Headless entry point: appends the AutoDrive test network to a copy of an AutoDrive_config.xml.
 * <pre>
 * java -Djava.awt.headless=true -cp &lt;editor jar&gt; AutoDriveEditor.Tools.TestTrack.TestTrackCli \
 *   --config AutoDrive_config.xml --out generated.xml --spawn 1822,-1871 \
 *   --heightmap terrain.heightmap.png --map-size 4096 --placeables placeables.xml \
 *   [--shop x,z] [--fields fields.json] [--png render.png] [--y 67] [--area x0,z0 [--flip-x] [--flip-y]]
 * </pre>
 * Without {@code --area} the area is chosen on the map: flat (heightmap at its common value),
 * clear of buildings ({@code --placeable-margin}, default 40 m), of the existing network's nodes
 * ({@code --node-margin}, 12 m), of fields from a FarmMonitor fields.json ({@code --field-margin}, 8 m)
 * and of the map edge ({@code --edge-margin}, 20 m); nearest the spawn by its hub.
 * {@code --shop} adds a two-way access road from the hub's junction to a "TT Shop" destination there.
 * The input file is only read.
 */
public final class TestTrackCli {

    private TestTrackCli() {}

    public static void main(String[] args) {
        int status = 0;
        try {
            run(parse(args));
        } catch (Exception e) {
            e.printStackTrace();
            status = 1;
        }
        // the map panel the parking writer needs starts Swing threads that would keep the JVM alive
        System.exit(status);
    }

    private static void run(Map<String, String> o) throws Exception {
        File config = new File(required(o, "config"));
        File out = new File(required(o, "out"));
        Point2D spawn = point(required(o, "spawn"));

        HeadlessEditor.init();
        Collection<MapNode> existing = load(config);
        int count = existing.size();
        TestTrackLayout layout;
        Placement placement;
        if (o.containsKey("area")) {
            layout = TestTrackBuilder.layout();
            Point2D a = point(o.get("area"));
            placement = new Placement(layout.bounds, a.getX(), a.getY(), o.containsKey("flip-x"), o.containsKey("flip-y"));
        } else {
            // every row arrangement, the one whose hub lands nearest the spawn
            FlatAreaFinder finder = finder(o, existing);
            FlatAreaFinder.Result best = null;
            layout = null;
            for (TestTrackLayout l : TestTrackBuilder.candidates()) {
                FlatAreaFinder.Result r = finder.find(l.bounds, l.hub, spawn);
                if (r != null && (best == null || r.hubDistance < best.hubDistance)) {
                    best = r;
                    layout = l;
                }
            }
            if (best == null) throw new IllegalStateException("no free area on the map for any layout of the test track");
            placement = best.placement;
        }
        Rectangle2D local = layout.bounds;
        Rectangle2D area = placement.worldBounds();
        double y = o.containsKey("y") ? Double.parseDouble(o.get("y")) : typicalHeight(existing, area);

        Point2D shop = o.containsKey("shop") ? point(o.get("shop")) : null;
        List<MapNode> added = new ArrayList<>(TestTrackBuilder.build(layout, placement, y, shop));
        for (MapNode n : added) n.id += count;
        ConfigAppender.append(config, out, added);

        Collection<MapNode> reloaded = load(out);
        int markers = 0;
        for (MapNode n : added) if (n.hasMapMarker()) markers++;
        if (reloaded.size() != count + added.size()) throw new IllegalStateException("reloaded " + reloaded.size() + " nodes, expected " + (count + added.size()));

        if (o.containsKey("png")) TestTrackRender.write(new File(o.get("png")), added, existing, area, spawn, 2);
        if (o.containsKey("placeables")) {
            // the access road leaves the area: how close does it pass to a building's origin
            String xml = new String(Files.readAllBytes(new File(o.get("placeables")).toPath()), StandardCharsets.UTF_8);
            Matcher mt = Pattern.compile("position=\"(-?[\\d.]+) (-?[\\d.]+) (-?[\\d.]+)\"").matcher(xml);
            double closest = Double.POSITIVE_INFINITY;
            while (mt.find()) {
                double px = Double.parseDouble(mt.group(1)), pz = Double.parseDouble(mt.group(3));
                for (MapNode n : added) if (!area.contains(n.x, n.z)) closest = Math.min(closest, Math.hypot(n.x - px, n.z - pz));
            }
            if (closest < Double.POSITIVE_INFINITY) System.out.printf(Locale.ROOT, "Access road: nearest building origin %.1f m%n", closest);
        }

        MapNode hub = null;
        for (MapNode n : added) if (TestCourses.HUB.equals(n.getMarkerName())) hub = n;
        System.out.println("Test track written to " + out.getAbsolutePath());
        System.out.printf(Locale.ROOT, "Area x %.1f .. %.1f, z %.1f .. %.1f (%s), mirrored x %s, z %s, %d row(s)%n",
                area.getMinX(), area.getMaxX(), area.getMinY(), area.getMaxY(), size(local), placement.flipX, placement.flipY, layout.rows);
        System.out.printf(Locale.ROOT, "Hub at x %.1f, z %.1f, %.1f m from the spawn; area edge %.1f m from the spawn; height y %.3f%n",
                hub.x, hub.z, Math.hypot(hub.x - spawn.getX(), hub.z - spawn.getY()), edgeDistance(area, spawn), y);
        System.out.printf(Locale.ROOT, "Nodes: %d existing + %d new = %d (ids %d..%d); destinations added: %d%n",
                count, added.size(), count + added.size(), count + 1, count + added.size(), markers);
        for (MapNode n : added) if (n.hasMapMarker()) System.out.printf(Locale.ROOT, "  %-28s id %d  x %.1f z %.1f%n", n.getMarkerName(), n.id, n.x, n.z);
    }

    private static Collection<MapNode> load(File config) throws Exception {
        RoadMap map = GameXML.loadGameXMLFile(config);
        if (map == null) throw new IllegalStateException(config + " is not an AutoDrive config");
        return new ArrayList<>(RoadMap.networkNodesList);
    }

    private static FlatAreaFinder finder(Map<String, String> o, Collection<MapNode> existing) throws Exception {
        double mapSize = Double.parseDouble(required(o, "map-size"));
        FlatAreaFinder f = FlatAreaFinder.fromHeightmap(ImageIO.read(new File(required(o, "heightmap"))), mapSize,
                Integer.parseInt(o.getOrDefault("flat-tolerance", "0")));
        f.blockEdge(Double.parseDouble(o.getOrDefault("edge-margin", "20")));
        double nodeMargin = Double.parseDouble(o.getOrDefault("node-margin", "12"));
        for (MapNode n : existing) f.blockDisk(n.x, n.z, nodeMargin);
        if (o.containsKey("placeables")) {
            double m = Double.parseDouble(o.getOrDefault("placeable-margin", "40"));
            String xml = new String(Files.readAllBytes(new File(o.get("placeables")).toPath()), StandardCharsets.UTF_8);
            Matcher mt = Pattern.compile("position=\"(-?[\\d.]+) (-?[\\d.]+) (-?[\\d.]+)\"").matcher(xml);
            while (mt.find()) f.blockDisk(Double.parseDouble(mt.group(1)), Double.parseDouble(mt.group(3)), m);
        }
        if (o.containsKey("fields")) {
            double m = Double.parseDouble(o.getOrDefault("field-margin", "8"));
            String json = new String(Files.readAllBytes(new File(o.get("fields")).toPath()), StandardCharsets.UTF_8);
            Matcher mt = Pattern.compile("\"polygon\"\\s*:\\s*\\{\\s*\"x\"\\s*:\\s*\\[([^\\]]*)\\]\\s*,\\s*\"z\"\\s*:\\s*\\[([^\\]]*)\\]").matcher(json);
            while (mt.find()) {
                double[] xs = numbers(mt.group(1)), zs = numbers(mt.group(2));
                if (xs.length >= 3 && xs.length == zs.length) f.blockPolygon(xs, zs, m);
            }
        }
        return f;
    }

    /** The median height of the existing nodes within 300 m of the area, else of all of them. */
    static double typicalHeight(Collection<MapNode> existing, Rectangle2D area) {
        List<Double> near = new ArrayList<>(), all = new ArrayList<>();
        for (MapNode n : existing) {
            all.add(n.y);
            if (edgeDistance(area, new Point2D.Double(n.x, n.z)) <= 300) near.add(n.y);
        }
        List<Double> use = near.isEmpty() ? all : near;
        if (use.isEmpty()) throw new IllegalStateException("no existing node to take the height from: pass --y");
        Collections.sort(use);
        return use.get(use.size() / 2);
    }

    private static double edgeDistance(Rectangle2D r, Point2D p) {
        double dx = Math.max(0, Math.max(r.getMinX() - p.getX(), p.getX() - r.getMaxX()));
        double dz = Math.max(0, Math.max(r.getMinY() - p.getY(), p.getY() - r.getMaxY()));
        return Math.hypot(dx, dz);
    }

    private static String size(Rectangle2D r) { return String.format(Locale.ROOT, "%.0f x %.0f m", r.getWidth(), r.getHeight()); }

    private static double[] numbers(String csv) {
        String[] parts = csv.trim().split("\\s*,\\s*");
        double[] out = new double[parts.length];
        for (int i = 0; i < parts.length; i++) out[i] = Double.parseDouble(parts[i]);
        return out;
    }

    private static Point2D point(String s) {
        String[] p = s.split(",");
        return new Point2D.Double(Double.parseDouble(p[0].trim()), Double.parseDouble(p[1].trim()));
    }

    private static String required(Map<String, String> o, String key) {
        String v = o.get(key);
        if (v == null) throw new IllegalArgumentException("missing --" + key);
        return v;
    }

    private static Map<String, String> parse(String[] args) {
        Map<String, String> o = new HashMap<>();
        for (int i = 0; i < args.length; i++) {
            if (!args[i].startsWith("--")) throw new IllegalArgumentException("unexpected " + args[i]);
            String key = args[i].substring(2);
            if (key.startsWith("flip-")) o.put(key, "true");
            else o.put(key, args[++i]);
        }
        return o;
    }
}
