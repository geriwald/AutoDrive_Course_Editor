package AutoDriveEditor.Classes.Snapping;

import AutoDriveEditor.Classes.Snapping.NodeSnapper.Kind;
import AutoDriveEditor.Classes.Snapping.NodeSnapper.SnapResult;
import AutoDriveEditor.RoadNetwork.MapNode;
import AutoDriveEditor.RoadNetwork.RoadMap;

import java.awt.*;
import java.awt.geom.Point2D;
import java.util.*;
import java.util.List;

import static AutoDriveEditor.AutoDriveEditor.changeManager;
import static AutoDriveEditor.GUI.MapImage.pdaImage;
import static AutoDriveEditor.GUI.MapPanel.*;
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

    private MapNodeSnapping() {}

    /** A snapper over the visible network nodes, without the given (moving) nodes. */
    public static NodeSnapper<MapNode> build(Collection<MapNode> excluded) {
        List<MapNode> candidates = new ArrayList<>();
        if (roadMap != null && RoadMap.networkNodesList != null) {
            for (MapNode node : RoadMap.networkNodesList) {
                if (node.isMapNode() && node.isSelectable()) candidates.add(node);
            }
        }
        return new NodeSnapper<>(candidates, GEOMETRY, new HashSet<>(excluded));
    }

    /** The snapper for the add node tools, rebuilt only when the network changed. */
    public static NodeSnapper<MapNode> creationSnapper() {
        List<MapNode> list = RoadMap.networkNodesList;
        long version = changeManager != null ? changeManager.getVersion() : 0;
        int size = list != null ? list.size() : 0;
        if (cached == null || cachedList != list || cachedChangeManager != changeManager
                || cachedVersion != version || cachedSize != size || cachedSelectHidden != bSelectHidden) {
            cached = build(Collections.emptySet());
            cachedList = list;
            cachedChangeManager = changeManager;
            cachedVersion = version;
            cachedSize = size;
            cachedSelectHidden = bSelectHidden;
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

    /** Draws the guides of an active snap: ring, extension line or alignment lines. */
    public static void drawGuides(Graphics g, SnapResult<MapNode> snap) {
        if (!isActive(snap) || pdaImage == null) return;
        Graphics2D g2d = (Graphics2D) g.create();
        g2d.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        Point at = worldPosToScreenPos(snap.x, snap.z);
        switch (snap.kind) {
            case NODE:
                int r = (int) Math.max(8, nodeSizeScaled) + 3;
                g2d.setStroke(RING_HALO_STROKE);
                g2d.setColor(GUIDE_HALO);
                g2d.drawOval(at.x - r, at.y - r, r * 2, r * 2);
                g2d.setStroke(RING_STROKE);
                g2d.setColor(GUIDE_COLOUR);
                g2d.drawOval(at.x - r, at.y - r, r * 2, r * 2);
                break;
            case EXTENSION:
                dashed(g2d, worldPosToScreenPos(snap.lineFrom.x, snap.lineFrom.z), at);
                break;
            case AXIS:
                if (snap.alignX != null) dashed(g2d, worldPosToScreenPos(snap.alignX.x, snap.alignX.z), at);
                if (snap.alignZ != null) dashed(g2d, worldPosToScreenPos(snap.alignZ.x, snap.alignZ.z), at);
                break;
            default:
                break;
        }
        g2d.dispose();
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
