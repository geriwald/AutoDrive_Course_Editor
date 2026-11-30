package AutoDriveEditor.Classes.Snapping;

import AutoDriveEditor.Classes.Snapping.NodeSnapper.Kind;
import AutoDriveEditor.Classes.Snapping.NodeSnapper.SnapResult;
import AutoDriveEditor.RoadNetwork.MapNode;
import AutoDriveEditor.RoadNetwork.RoadMap;

import javax.swing.Timer;
import java.awt.*;
import java.awt.geom.Point2D;
import java.util.*;
import java.util.List;

import static AutoDriveEditor.AutoDriveEditor.changeManager;
import static AutoDriveEditor.AutoDriveEditor.getMapPanel;
import static AutoDriveEditor.GUI.MapImage.pdaImage;
import static AutoDriveEditor.GUI.MapPanel.*;
import static AutoDriveEditor.XMLConfig.EditorXML.bNodeSnapAcquisition;
import static AutoDriveEditor.XMLConfig.EditorXML.bNodeSnapAxisAlignment;
import static AutoDriveEditor.XMLConfig.EditorXML.bSelectHidden;

/**
 * Editor side of "snap to nodes": builds a {@link NodeSnapper} over the road network, turns the
 * screen snap radius into world units and draws the snap guides.
 */
public final class MapNodeSnapping {

    // a neutral accent that reads on the satellite map and on the light theme, over a dark halo
    private static final Color GUIDE_COLOUR = new Color(0, 200, 255);
    private static final Color GUIDE_HALO = new Color(0, 0, 0, 140);
    private static final Stroke GUIDE_STROKE = new BasicStroke(1.5f, BasicStroke.CAP_BUTT, BasicStroke.JOIN_ROUND, 1f, new float[]{6f, 4f}, 0f);
    private static final Stroke HALO_STROKE = new BasicStroke(3.5f, BasicStroke.CAP_BUTT, BasicStroke.JOIN_ROUND, 1f, new float[]{6f, 4f}, 0f);
    private static final Stroke RING_STROKE = new BasicStroke(2f);
    private static final Stroke RING_HALO_STROKE = new BasicStroke(4f);

    public static final NodeSnapper.Geometry<MapNode> GEOMETRY = new NodeSnapper.Geometry<MapNode>() {
        @Override public double x(MapNode node) { return node.x; }
        @Override public double z(MapNode node) { return node.z; }
        @Override public Iterable<MapNode> neighbours(MapNode node) {
            List<MapNode> all = new ArrayList<>(node.incoming.size() + node.outgoing.size());
            all.addAll(node.incoming);
            all.addAll(node.outgoing);
            return all;
        }
    };

    // creation snapper, kept until the network or the zoom-independent inputs change
    private static NodeSnapper<MapNode> cached;
    private static Object cachedList;
    private static Object cachedChangeManager;
    private static long cachedVersion;
    private static int cachedSize;
    private static boolean cachedSelectHidden;
    private static boolean cachedAxisAlignment;

    // hover acquisition for the gesture in progress: the snapper and the last cursor position
    private static final HoverAcquirer<MapNode> ACQUIRER = new HoverAcquirer<>();
    private static NodeSnapper<MapNode> trackSnapper;
    private static double trackX, trackZ;
    private static boolean trackBypass;
    // the dwell must complete while the mouse rests, when no mouse event arrives
    private static Timer dwellTimer;
    private static final int DWELL_TICK_MS = 50;

    private MapNodeSnapping() {}

    /** The nodes acquired by hovering during the current gesture, oldest first. */
    public static List<MapNode> acquired() { return ACQUIRER.getAcquired(); }

    /**
     * Feeds the cursor of the running gesture (a move or an add node tool) to the hover
     * acquisition. Holding Alt ({@code bypass}) acquires nothing.
     */
    public static void track(NodeSnapper<MapNode> snapper, double rawX, double rawZ, boolean bypass) {
        if (!bNodeSnapAcquisition) {
            if (trackSnapper != null || !ACQUIRER.getAcquired().isEmpty()) endGesture();
            return;
        }
        trackSnapper = snapper;
        trackX = rawX;
        trackZ = rawZ;
        trackBypass = bypass;
        tick();
        if (dwellTimer == null) dwellTimer = new Timer(DWELL_TICK_MS, e -> tick());
        if (!dwellTimer.isRunning()) dwellTimer.start();
    }

    /** Ends the gesture: stops tracking and forgets the acquired nodes. */
    public static void endGesture() {
        if (dwellTimer != null) dwellTimer.stop();
        boolean hadAcquired = !ACQUIRER.getAcquired().isEmpty();
        trackSnapper = null;
        ACQUIRER.clear();
        if (hadAcquired && getMapPanel() != null) getMapPanel().repaint();
    }

    private static void tick() {
        if (trackSnapper == null) return;
        MapNode hovered = trackBypass ? null : trackSnapper.nodeNear(trackX, trackZ, toleranceWorld());
        if (ACQUIRER.update(hovered, System.currentTimeMillis()) && getMapPanel() != null) getMapPanel().repaint();
    }

    /** A snapper over the visible network nodes, without the given (moving) nodes. */
    public static NodeSnapper<MapNode> build(Collection<MapNode> excluded) {
        List<MapNode> candidates = new ArrayList<>();
        if (roadMap != null && RoadMap.networkNodesList != null) {
            for (MapNode node : RoadMap.networkNodesList) {
                if (node.isMapNode() && node.isSelectable()) candidates.add(node);
            }
        }
        return new NodeSnapper<>(candidates, GEOMETRY, new HashSet<>(excluded)).setNearbyAxisAlignment(bNodeSnapAxisAlignment);
    }

    /** The snapper for the add node tools, rebuilt only when the network changed. */
    public static NodeSnapper<MapNode> creationSnapper() {
        List<MapNode> list = RoadMap.networkNodesList;
        long version = changeManager != null ? changeManager.getVersion() : 0;
        int size = list != null ? list.size() : 0;
        if (cached == null || cachedList != list || cachedChangeManager != changeManager
                || cachedVersion != version || cachedSize != size || cachedSelectHidden != bSelectHidden
                || cachedAxisAlignment != bNodeSnapAxisAlignment) {
            cached = build(Collections.emptySet());
            cachedList = list;
            cachedChangeManager = changeManager;
            cachedVersion = version;
            cachedSize = size;
            cachedSelectHidden = bSelectHidden;
            cachedAxisAlignment = bNodeSnapAxisAlignment;
        }
        return cached;
    }

    /** The snap radius in world units at the current zoom. */
    public static double toleranceWorld() {
        return NodeSnapper.SNAP_RADIUS_PX * mapScale / zoomLevel;
    }

    /**
     * The height for a node placed at (x, z) by a snap: the target's height on a node snap,
     * otherwise the heightmap's, or {@code fallbackY} when there is no heightmap.
     */
    public static double heightFor(SnapResult<MapNode> snap, double x, double z, double fallbackY) {
        if (snap != null && snap.kind == Kind.NODE && snap.target != null) return snap.target.y;
        double terrainY = getYValueFromHeightMap(x, z);
        return terrainY == -1 ? fallbackY : terrainY;
    }

    public static boolean isActive(SnapResult<MapNode> snap) {
        return snap != null && snap.kind != Kind.NONE;
    }

    /**
     * Draws the acquired nodes (small crosses) and the guides of an active snap: a ring on the
     * target node, or the dashed alignment, extension and acquired lines.
     */
    public static void drawGuides(Graphics g, SnapResult<MapNode> snap) {
        if (pdaImage == null) return;
        Graphics2D g2d = (Graphics2D) g.create();
        g2d.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        if (trackSnapper != null) {
            for (MapNode node : ACQUIRER.getAcquired()) cross(g2d, worldPosToScreenPos(node.x, node.z));
        }
        if (isActive(snap)) {
            Point at = worldPosToScreenPos(snap.x, snap.z);
            if (snap.kind == Kind.NODE) {
                int r = (int) Math.max(8, nodeSizeScaled) + 3;
                g2d.setStroke(RING_HALO_STROKE);
                g2d.setColor(GUIDE_HALO);
                g2d.drawOval(at.x - r, at.y - r, r * 2, r * 2);
                g2d.setStroke(RING_STROKE);
                g2d.setColor(GUIDE_COLOUR);
                g2d.drawOval(at.x - r, at.y - r, r * 2, r * 2);
            }
            for (NodeSnapper.Guide<MapNode> guide : snap.guides) {
                if (guide.baseFrom != null) {
                    perpendicular(g2d, guide, snap.x, snap.z);
                } else if (guide.to == null) {
                    dashed(g2d, worldPosToScreenPos(guide.from.x, guide.from.z), at);
                } else {
                    // a line through both nodes, long enough to reach the snapped point
                    double dx = guide.to.x - guide.from.x, dz = guide.to.z - guide.from.z;
                    double len2 = dx * dx + dz * dz;
                    double t = len2 > 0 ? ((snap.x - guide.from.x) * dx + (snap.z - guide.from.z) * dz) / len2 : 0;
                    double t0 = Math.min(0, t), t1 = Math.max(1, t);
                    dashed(g2d, worldPosToScreenPos(guide.from.x + t0 * dx, guide.from.z + t0 * dz),
                            worldPosToScreenPos(guide.from.x + t1 * dx, guide.from.z + t1 * dz));
                }
            }
        }
        g2d.dispose();
    }

    // the base line, the perpendicular from the node through the snapped point, and a right-angle mark at the foot
    private static void perpendicular(Graphics2D g2d, NodeSnapper.Guide<MapNode> guide, double snapX, double snapZ) {
        MapNode a = guide.baseFrom, b = guide.baseTo, p = guide.from;
        double dx = b.x - a.x, dz = b.z - a.z;
        double len2 = dx * dx + dz * dz;
        if (len2 <= 0) return;
        double t = ((p.x - a.x) * dx + (p.z - a.z) * dz) / len2;
        double fx = a.x + t * dx, fz = a.z + t * dz;
        double t0 = Math.min(0, t), t1 = Math.max(1, t);
        dashed(g2d, worldPosToScreenPos(a.x + t0 * dx, a.z + t0 * dz), worldPosToScreenPos(a.x + t1 * dx, a.z + t1 * dz));
        // from the node to the farther of the foot and the snapped point
        Point pn = worldPosToScreenPos(p.x, p.z);
        Point foot = worldPosToScreenPos(fx, fz);
        Point snapped = worldPosToScreenPos(snapX, snapZ);
        Point end = pn.distance(snapped) > pn.distance(foot) ? snapped : foot;
        dashed(g2d, pn, end);
        // right-angle mark: a small square corner at the foot, on the node's side
        double ux = b.x - a.x, uz = b.z - a.z;
        Point along = worldPosToScreenPos(fx + ux, fz + uz);
        double sx = along.x - foot.x, sz = along.y - foot.y;
        double sl = Math.hypot(sx, sz);
        double nx = pn.x - foot.x, nz = pn.y - foot.y;
        double nl = Math.hypot(nx, nz);
        if (sl < 1e-6 || nl < 1e-6) return;
        int m = 8;
        int ax = (int) Math.round(foot.x + sx / sl * m), az = (int) Math.round(foot.y + sz / sl * m);
        int bx = (int) Math.round(foot.x + nx / nl * m), bz = (int) Math.round(foot.y + nz / nl * m);
        int cx = ax + (bx - foot.x), cz = az + (bz - foot.y);
        int[] xs = {ax, cx, bx}, zs = {az, cz, bz};
        g2d.setStroke(RING_HALO_STROKE);
        g2d.setColor(GUIDE_HALO);
        g2d.drawPolyline(xs, zs, 3);
        g2d.setStroke(new BasicStroke(1.5f));
        g2d.setColor(GUIDE_COLOUR);
        g2d.drawPolyline(xs, zs, 3);
    }

    private static void cross(Graphics2D g2d, Point p) {
        int r = 5;
        g2d.setStroke(RING_HALO_STROKE);
        g2d.setColor(GUIDE_HALO);
        g2d.drawLine(p.x - r, p.y - r, p.x + r, p.y + r);
        g2d.drawLine(p.x - r, p.y + r, p.x + r, p.y - r);
        g2d.setStroke(RING_STROKE);
        g2d.setColor(GUIDE_COLOUR);
        g2d.drawLine(p.x - r, p.y - r, p.x + r, p.y + r);
        g2d.drawLine(p.x - r, p.y + r, p.x + r, p.y - r);
    }

    private static void dashed(Graphics2D g2d, Point2D from, Point2D to) {
        g2d.setStroke(HALO_STROKE);
        g2d.setColor(GUIDE_HALO);
        g2d.drawLine((int) from.getX(), (int) from.getY(), (int) to.getX(), (int) to.getY());
        g2d.setStroke(GUIDE_STROKE);
        g2d.setColor(GUIDE_COLOUR);
        g2d.drawLine((int) from.getX(), (int) from.getY(), (int) to.getX(), (int) to.getY());
    }
}
