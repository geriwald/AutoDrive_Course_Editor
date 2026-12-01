package AutoDriveEditor.GUI.Buttons;

import AutoDriveEditor.GUI.Buttons.Toolbar.Nodes.AddNodeKeyRule;
import AutoDriveEditor.Classes.KeyBinds.Shortcut;
import AutoDriveEditor.Classes.SnapShot;
import AutoDriveEditor.Classes.Snapping.MapNodeSnapping;
import AutoDriveEditor.Classes.Snapping.NodeSnapper;
import AutoDriveEditor.Classes.Util_Classes.ExceptionUtils;
import AutoDriveEditor.Managers.ChangeManager;
import AutoDriveEditor.RoadNetwork.ConnectionSplitter;
import AutoDriveEditor.RoadNetwork.MapNode;
import AutoDriveEditor.GUI.RenderThreads.SelectionHighlight;

import javax.swing.*;
import java.awt.*;
import java.awt.event.ActionEvent;
import java.awt.event.MouseEvent;
import java.awt.geom.Point2D;
import java.math.RoundingMode;
import java.util.ArrayList;
import java.util.Collection;
import java.util.List;

import static AutoDriveEditor.AutoDriveEditor.*;
import static AutoDriveEditor.Classes.Util_Classes.MathUtils.limitDoubleToDecimalPlaces;
import static AutoDriveEditor.GUI.MapPanel.*;
import static AutoDriveEditor.Listeners.MouseListener.currentMouseX;
import static AutoDriveEditor.Listeners.MouseListener.currentMouseY;
import static AutoDriveEditor.Managers.ScanManager.checkAreaForNodeOverlap;
import static AutoDriveEditor.Managers.ShortcutManager.*;
import static AutoDriveEditor.Managers.ShortcutManager.ShortcutID.NEW_NODE_SHORTCUT;
import static AutoDriveEditor.RoadNetwork.MapNode.NODE_FLAG_REGULAR;
import static AutoDriveEditor.RoadNetwork.MapNode.createNewNetworkNode;
import static AutoDriveEditor.RoadNetwork.RoadMap.networkNodesList;
import static AutoDriveEditor.RoadNetwork.RoadMap.showMismatchedIDError;
import static AutoDriveEditor.XMLConfig.AutoSave.resumeAutoSaving;
import static AutoDriveEditor.XMLConfig.AutoSave.suspendAutoSaving;
import static AutoDriveEditor.XMLConfig.EditorXML.bGridSnapEnabled;
import static AutoDriveEditor.XMLConfig.EditorXML.bGridSnapSubs;
import static AutoDriveEditor.XMLConfig.EditorXML.bNodeSnapEnabled;

public abstract class AddNodeBaseButton extends BaseButton {

    private boolean isActive = false;
    protected static Point2D previewWorldPos;
    protected static NodeSnapper.SnapResult<MapNode> previewSnap;
    // the connection the node will be inserted on, null when the click creates a free node
    protected static ConnectionSplitter.Hit previewHit;
    // the existing node a click acts on (tools that act on nodes), null when it creates one
    protected static MapNode targetNode;
    // Ctrl is held: on a node, a click acts as Ctrl + click (see ctrlClicked)
    protected static boolean ctrlDown;

    /** How far around a node, in screen pixels beyond its drawn size, the pointer still counts as on it. */
    public static final int NODE_HIT_MARGIN_PIXELS = 4;

    /** How close to a connection, in screen pixels, a click inserts the node on it. */
    public static final int SPLIT_TOLERANCE_PIXELS = 6;

    /** Switches the tool between Normal and Secondary nodes. */
    protected abstract void switchMode();

    /** The node flag of the nodes the tool creates. */
    protected abstract int newNodeFlag();

    /**
     * A click on an existing node; the tool acts on it instead of creating a node.
     * @return true when the click was used
     */
    protected boolean nodeClicked(MapNode node) { return false; }

    /**
     * A Ctrl + click, on the node under the pointer or off the nodes (node null).
     * @return true when the tool used it; false lets it act as a plain click
     */
    protected boolean ctrlClicked(MapNode node) { return false; }

    /**
     * Draws the tool's own preview for the node a click acts on, instead of the ring in the colour
     * of the type it gets.
     * @return true when it drew it (or chose to draw nothing); false keeps the ring
     */
    protected boolean drawTargetPreview(Graphics g, MapNode target) { return false; }

    /** True when a click on a node acts on it ({@link #nodeClicked}); such tools never create a node on or beside one. */
    protected boolean actsOnNodes() { return false; }

    /** Tools that act on nodes pick them with a margin: the map hovers that node, not a link beside it. */
    @Override
    public MapNode hoverNodeAt(int screenX, int screenY) {
        return actsOnNodes() ? nodeNear(screenX, screenY) : getNodeAtScreenPosition(screenX, screenY);
    }

    /** The node a click would act on, or null when it creates a node. */
    public MapNode getTargetNode() { return targetNode; }

    /** True when a click would create a new node (the preview node is shown). */
    public boolean isPreviewingNewNode() { return targetNode == null && previewWorldPos != null; }

    /**
     * The node under the pointer, measured on the raw pointer position, with a small margin around
     * the node so a click on its edge still finds it; the nearest one when several are close.
     */
    public static MapNode nodeNear(int screenX, int screenY) {
        MapNode exact = getNodeAtScreenPosition(screenX, screenY);
        if (exact != null || roadMap == null || networkNodesList == null || AutoDriveEditor.GUI.MapImage.pdaImage == null) return exact;
        double reach = nodeSizeScaledHalf + NODE_HIT_MARGIN_PIXELS;
        MapNode best = null;
        double bestDistance = reach;
        for (MapNode node : networkNodesList) {
            if (!node.isMapNode()) continue;
            Point2D p = worldPosToScreenPos(node.x, node.z);
            double d = Math.hypot(p.getX() - screenX, p.getY() - screenY);
            if (d <= bestDistance) {
                best = node;
                bestDistance = d;
            }
        }
        return best;
    }

    @Override
    public void onButtonCreation() {
        Shortcut addNodeShortcut = getUserShortcutByID(NEW_NODE_SHORTCUT);
        if (addNodeShortcut != null) {
            Action addNodeButtonAction = new AbstractAction() {
                @Override
                public void actionPerformed(ActionEvent e) {
                    if (!button.isEnabled()) return;
                    switch (AddNodeKeyRule.decide(buttonManager.getCurrentButton() == AddNodeBaseButton.this)) {
                        case TOOL_ON:
                            buttonManager.makeCurrent(buttonNode);
                            break;
                        case SWITCH_MODE:
                            switchMode();
                            break;
                    }
                }
            };
            registerShortcut(this, addNodeShortcut, addNodeButtonAction, getMapPanel());
        }
    }

    @Override
    public void onButtonSelect() {
        isActive = true;
        calcPosition(currentMouseX, currentMouseY, false, false);
    }

    @Override
    public void onButtonDeselect() {
        isActive = false;
        ctrlDown = false;
        previewSnap = null;
        previewHit = null;
        MapNodeSnapping.endGesture();
    }

    @Override
    public void mouseMoved(MouseEvent e) {
        ctrlDown = e.isControlDown();
        if (isActive) calcPosition(e.getX(), e.getY(), e.isAltDown(), e.isShiftDown());
    }

    @Override
    public void mouseReleased(MouseEvent e) {
        if (e.getButton() == MouseEvent.BUTTON1) {
            // a release that ends an area drag is not a click
            if (isActive && !AutoDriveEditor.Managers.MultiSelectManager.releaseEndedAreaSelection()) {
                // the preview may be stale if the mouse did not move since the last click
                ctrlDown = e.isControlDown();
                calcPosition(e.getX(), e.getY(), e.isAltDown(), e.isShiftDown());
                if (e.isControlDown() && ctrlClicked(targetNode)) return;
                if (targetNode != null && nodeClicked(targetNode)) return;
                if (previewHit != null) {
                    insertNodeOnConnection(previewHit, newNodeFlag());
                } else {
                    double y = new Placement(previewWorldPos, previewSnap).height();
                    MapNode newNode = createNode(previewWorldPos.getX(), y, previewWorldPos.getY(), newNodeFlag());
                    checkAreaForNodeOverlap(newNode);
                }
            }
        }
    }

    /**
     * The action bar's Snap to the grid toggle alone decides: Shift no longer swaps it, so a held
     * or stuck Shift can never snap a node with the toggle off.
     */
    public static boolean snapsToGrid(boolean gridSnapEnabled, boolean shiftDown) {
        return gridSnapEnabled;
    }

    /** Where a new node goes for a pointer position, and the node snap that placed it (null when none). */
    public static final class Placement {
        public final Point2D world;
        public final NodeSnapper.SnapResult<MapNode> snap;

        Placement(Point2D world, NodeSnapper.SnapResult<MapNode> snap) {
            this.world = world;
            this.snap = snap;
        }

        /** The height of the new node: the snapped node's height when it snaps, the terrain otherwise. */
        public double height() {
            double terrainY = getYValueFromHeightMap(world.getX(), world.getY());
            return limitDoubleToDecimalPlaces(MapNodeSnapping.heightFor(snap, world.getX(), world.getY(), terrainY), 3, RoundingMode.HALF_UP);
        }
    }

    /**
     * Places a new node at the pointer: on the grid when it snaps (Shift swaps it), then node
     * snapping, which wins on every axis it snaps; Alt (bypassNodeSnap) places freely.
     * Feeds the node snapping's acquisition, so call it on every pointer move.
     */
    public static Placement placeNewNode(int screenPosX, int screenPosY, boolean bypassNodeSnap, boolean shiftDown) {
        Point2D raw = screenPosToWorldPos(screenPosX, screenPosY);
        Point2D world = snapsToGrid(bGridSnapEnabled, shiftDown) ? gridSnapped(raw) : raw;
        if (bNodeSnapEnabled) {
            // node snapping wins over the grid on every axis it snaps; the grid keeps the other axis
            NodeSnapper<MapNode> snapper = MapNodeSnapping.creationSnapper();
            MapNodeSnapping.track(snapper, raw.getX(), raw.getY(), bypassNodeSnap);
            NodeSnapper.SnapResult<MapNode> snap = snapper.snap(raw.getX(), raw.getY(), MapNodeSnapping.toleranceWorld(), bypassNodeSnap, MapNodeSnapping.acquired());
            if (MapNodeSnapping.isActive(snap)) {
                return new Placement(new Point2D.Double(
                        snap.snappedX ? snap.x : world.getX(),
                        snap.snappedZ ? snap.z : world.getY()), snap);
            }
        }
        return new Placement(world, null);
    }

    private void calcPosition(int screenPosX, int screenPosY, boolean bypassNodeSnap, boolean shiftDown) {
        // the pointer itself is tested first, before any snapping moves it
        targetNode = actsOnNodes() ? nodeNear(screenPosX, screenPosY) : null;
        Placement placement = placeNewNode(screenPosX, screenPosY, bypassNodeSnap, shiftDown);
        previewSnap = placement.snap;
        previewWorldPos = placement.world;
        // on a connection the node goes exactly on it, the grid does not apply
        previewHit = null;
        if (roadMap != null) {
            Point2D raw = screenPosToWorldPos(screenPosX, screenPosY);
            previewHit = connectionHitAt(raw.getX(), raw.getY(), getNodeAtScreenPosition(screenPosX, screenPosY) != null);
            if (previewHit != null) {
                ConnectionSplitter.Hit snapped = snapAlongConnection(previewHit, previewSnap, raw);
                previewSnap = null;
                if (snapped != null) {
                    previewHit = snapped;
                    // guides for the point actually used, when the snapper finds it again there
                    NodeSnapper.SnapResult<MapNode> guide = MapNodeSnapping.creationSnapper().snap(snapped.x, snapped.z, MapNodeSnapping.toleranceWorld(), false, MapNodeSnapping.acquired());
                    if (MapNodeSnapping.isActive(guide) && Math.abs(guide.x - snapped.x) < 1e-6 && Math.abs(guide.z - snapped.z) < 1e-6) previewSnap = guide;
                }
                previewWorldPos = new Point2D.Double(previewHit.x, previewHit.z);
            }
        }
        // a free node that would land on an existing one acts on that node instead
        if (actsOnNodes() && targetNode == null && previewHit == null && previewWorldPos != null) {
            MapNode under = getNodeAtWorldPosition(previewWorldPos.getX(), previewWorldPos.getY());
            if (under != null && under.isMapNode()) targetNode = under;
        }
        if (targetNode != null) {
            previewHit = null;
            previewSnap = null;
        }
        getMapPanel().repaint();
    }

    /**
     * With node snapping, the point of the connection where an alignment or extension
     * line of the snap crosses it, if that point is within the snap radius of the mouse;
     * null otherwise, and the node goes to the plain projection. A snap onto a node is
     * ignored: the node would land on top of it, off the connection's interior.
     */
    private static ConnectionSplitter.Hit snapAlongConnection(ConnectionSplitter.Hit hit, NodeSnapper.SnapResult<MapNode> snap, Point2D raw) {
        if (!MapNodeSnapping.isActive(snap)) return null;
        List<ConnectionSplitter.Hit> candidates = new ArrayList<>();
        switch (snap.kind) {
            case AXIS:
                if (snap.snappedX) candidates.add(ConnectionSplitter.intersect(hit, snap.x, 0, 0, 1));
                if (snap.snappedZ) candidates.add(ConnectionSplitter.intersect(hit, 0, snap.z, 1, 0));
                break;
            case EXTENSION:
            case LINE:
            case NEIGHBOURS:
                candidates.add(ConnectionSplitter.intersect(hit, snap.lineFrom.x, snap.lineFrom.z,
                        snap.lineTo.x - snap.lineFrom.x, snap.lineTo.z - snap.lineFrom.z));
                break;
            case PERPENDICULAR:
                // through the acquired node, square to the line through the two others
                NodeSnapper.Guide<MapNode> perpendicular = snap.guides.get(0);
                candidates.add(ConnectionSplitter.intersect(hit, perpendicular.from.x, perpendicular.from.z,
                        -(perpendicular.baseTo.z - perpendicular.baseFrom.z), perpendicular.baseTo.x - perpendicular.baseFrom.x));
                break;
            default:
                break;
        }
        ConnectionSplitter.Hit best = null;
        double bestDistance = MapNodeSnapping.toleranceWorld();
        for (ConnectionSplitter.Hit candidate : candidates) {
            if (candidate == null) continue;
            double distance = raw.distance(candidate.x, candidate.z);
            if (distance <= bestDistance) {
                best = candidate;
                bestDistance = distance;
            }
        }
        return best;
    }

    /**
     * The connection closest to the world position, within {@link #SPLIT_TOLERANCE_PIXELS}
     * at the current zoom, or null. The caller checks that the position is not on a node.
     */
    public static ConnectionSplitter.Hit connectionHitAt(double worldX, double worldZ) {
        return connectionHitAt(worldX, worldZ, false);
    }

    /** The connection a click at the world position would split, or null; never when the pointer is on a node. */
    public static ConnectionSplitter.Hit connectionHitAt(double worldX, double worldZ, boolean pointerOnNode) {
        if (roadMap == null || networkNodesList == null) return null;
        double worldPerPixel = mapScale / zoomLevel;
        return ConnectionSplitter.splitTarget(networkNodesList, worldX, worldZ, SPLIT_TOLERANCE_PIXELS * worldPerPixel, pointerOnNode);
    }

    /**
     * Shows that a click would insert the node on a connection: the target segment is
     * lightly outlined and a small "+" sits at the top right of the node position.
     */
    public static void drawInsertIndicator(Graphics g, ConnectionSplitter.Hit hit) {
        if (hit == null) return;
        Graphics2D g2d = (Graphics2D) g.create();
        g2d.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        Point start = worldPosToScreenPos(hit.start.x, hit.start.z);
        Point end = worldPosToScreenPos(hit.end.x, hit.end.z);
        g2d.setStroke(new BasicStroke(5f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
        g2d.setColor(new Color(255, 255, 255, 70));
        g2d.drawLine(start.x, start.y, end.x, end.y);

        drawBadge(g2d, worldPosToScreenPos(hit.x, hit.z), true);
        g2d.dispose();
    }

    /**
     * Shows that a click would remove the node from its path: a small "-" at the top right of the
     * node, the same badge as the "+" of an insertion, without its upright arm.
     */
    public static void drawRemoveIndicator(Graphics g, MapNode node) {
        if (node == null) return;
        Graphics2D g2d = (Graphics2D) g.create();
        g2d.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        drawBadge(g2d, worldPosToScreenPos(node.x, node.z), false);
        g2d.dispose();
    }

    /** The "+" or "-" badge beside a node position: white on a dark outline, so it reads on any map. */
    private static void drawBadge(Graphics2D g2d, Point at, boolean plus) {
        int offset = Math.max(4, (int) nodeSizeScaledHalf) + 5;
        int cx = at.x + offset, cy = at.y - offset, arm = 4;
        g2d.setStroke(new BasicStroke(4.5f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
        g2d.setColor(new Color(0, 0, 0, 170));
        g2d.drawLine(cx - arm, cy, cx + arm, cy);
        if (plus) g2d.drawLine(cx, cy - arm, cx, cy + arm);
        g2d.setStroke(new BasicStroke(2f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
        g2d.setColor(Color.WHITE);
        g2d.drawLine(cx - arm, cy, cx + arm, cy);
        if (plus) g2d.drawLine(cx, cy - arm, cx, cy + arm);
    }

    private static Point2D gridSnapped(Point2D p) {
        Point2D.Double scaledDiff = new Point2D.Double();
        double gridX = bGridSnapSubs ? gridSpacingX / (gridSubDivisions + 1) : gridSpacingX;
        double gridY = bGridSnapSubs ? gridSpacingY / (gridSubDivisions + 1) : gridSpacingY;
        scaledDiff.x = Math.round((p.getX()) / gridX) * gridX;
        scaledDiff.y = Math.round((p.getY()) / gridY) * gridY;
        return scaledDiff;
    }

    public static MapNode createNode(double worldX, double worldY, double worldZ, int flag) {
        if (roadMap != null) {
            suspendAutoSaving();
            MapNode newNode = createNewNetworkNode(worldX, worldY, worldZ, flag, false);
            changeManager.addChangeable(new AddNodeChanger(newNode));
            setStale(true);
            resumeAutoSaving();
            getMapPanel().repaint();
            return newNode;
        }
        return null;
    }

    /**
     * Creates a node on the connection of the hit and splits the connection through it:
     * each half keeps the type of the original connection. The height is interpolated
     * between the two nodes, so a node inserted on a bridge or a ramp stays on it.
     * One undo step restores the original connection.
     */
    public static MapNode insertNodeOnConnection(ConnectionSplitter.Hit hit, int flag) {
        if (roadMap == null) return null;
        suspendAutoSaving();
        double y = limitDoubleToDecimalPlaces(hit.y(), 3, RoundingMode.HALF_UP);
        MapNode newNode = createNewNetworkNode(hit.x, y, hit.z, flag, false);
        AddNodeChanger addNode = new AddNodeChanger(newNode);
        ConnectionSplitter.Split split = ConnectionSplitter.split(hit.start, hit.end, newNode);
        changeManager.addChangeable(new InsertNodeChanger(addNode, split));
        checkAreaForNodeOverlap(newNode);
        setStale(true);
        resumeAutoSaving();
        getMapPanel().repaint();
        return newNode;
    }

    @Override
    public void drawToScreen(Graphics g) {
        if (isActive) {
            Graphics2D g2d = (Graphics2D) g.create();
            g2d.setComposite(AlphaComposite.SrcOver.derive(0.5f));
            if (targetNode != null && drawTargetPreview(g, targetNode)) {
                g2d.dispose();
            } else if (targetNode != null) {
                // the click acts on this node: a ring in the colour of the type it gets
                // it shrinks with the node like the selection ring, 2 px at full size
                Point2D at = worldPosToScreenPos(targetNode.x, targetNode.z);
                double stroke = SelectionHighlight.scaledStroke(nodeSizeScaled, 2);
                double r = SelectionHighlight.ringRadius(nodeSizeScaled, stroke);
                g2d.setComposite(AlphaComposite.SrcOver);
                g2d.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
                g2d.setStroke(new BasicStroke((float) stroke));
                g2d.setColor(newNodeFlag() == NODE_FLAG_REGULAR ? AutoDriveEditor.XMLConfig.EditorXML.colourNodeRegular : AutoDriveEditor.XMLConfig.EditorXML.colourNodeSubprio);
                g2d.draw(new java.awt.geom.Ellipse2D.Double(at.getX() - r, at.getY() - r, 2 * r, 2 * r));
                g2d.dispose();
            } else if (previewWorldPos != null) {
                MapNodeSnapping.drawGuides(g, previewSnap);
                drawInsertIndicator(g, previewHit);
                Point2D screenPos = worldPosToScreenPos(previewWorldPos);
                if (newNodeFlag() == NODE_FLAG_REGULAR) {
                    g2d.drawImage(regularNodeImage, (int) (screenPos.getX() - (double) (regularNodeImage.getWidth()-1) / 2), (int) (screenPos.getY() - (double) (regularNodeImage.getHeight()-1) / 2), (int) nodeSizeScaled, (int) nodeSizeScaled, null);
                } else {
                    g2d.drawImage(subprioNodeImage, (int) (screenPos.getX() - (double) (regularNodeImage.getWidth()-1) / 2), (int) (screenPos.getY() - (double) (regularNodeImage.getHeight()-1) / 2), (int) nodeSizeScaled, (int) nodeSizeScaled, null);
                }
                g2d.dispose();
            }
        }
    }

    //
    // Add node changer
    //

    public static class AddNodeChanger implements ChangeManager.Changeable {
        private final SnapShot snapShot;
        private final boolean isStale;


        public AddNodeChanger(MapNode mapNode){
            super();
            this.snapShot = new SnapShot(mapNode);
            this.isStale = isStale();
        }

        @Override
        public Collection<MapNode> getChangedNodes() { return this.snapShot.getOriginalNodeList(); }

        @Override
        public Collection<MapNode> getNeighbourNodes() { return this.snapShot.getConnectedNodes(); }

        public void undo(){
            suspendAutoSaving();
            this.snapShot.removeOriginalNodes();
            setStale(this.isStale);
            resumeAutoSaving();
            getMapPanel().repaint();
        }

        public void redo(){
            try {
                this.snapShot.restoreOriginalNodes();
//                for (MapNode storedNode : this.snapShot.getOriginalNodeList()) {
//                    checkNodeOverlap(storedNode);
//                }
                getMapPanel().repaint();
                setStale(true);
            } catch (ExceptionUtils.MismatchedIdException e) {
                showMismatchedIDError("AddNodeChanger redo()", e);
            }

        }
    }

    //
    // Insert node on connection changer
    //

    public static class InsertNodeChanger implements ChangeManager.Changeable {
        private final AddNodeChanger addNode;
        private final ConnectionSplitter.Split split;
        private final boolean isStale;

        public InsertNodeChanger(AddNodeChanger addNode, ConnectionSplitter.Split split) {
            this.addNode = addNode;
            this.split = split;
            this.isStale = isStale();
        }

        @Override
        public Collection<MapNode> getChangedNodes() { return addNode.getChangedNodes(); }

        // the two ends of the split connection, so an undone insertion shows where it was
        @Override
        public Collection<MapNode> getNeighbourNodes() { return split.getEnds(); }

        public void undo() {
            split.undo();
            addNode.undo();
            setStale(this.isStale);
        }

        public void redo() {
            addNode.redo();
            split.redo();
            getMapPanel().repaint();
        }
    }
}
