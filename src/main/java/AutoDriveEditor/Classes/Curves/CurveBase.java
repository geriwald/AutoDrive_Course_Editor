package AutoDriveEditor.Classes.Curves;

import AutoDriveEditor.Classes.Interfaces.CurveInterface;
import AutoDriveEditor.Classes.SnapShot;
import AutoDriveEditor.Classes.Util_Classes.ExceptionUtils;
import AutoDriveEditor.GUI.Checks.CurveTurns;
import AutoDriveEditor.GUI.Curves.CurvePanel;
import AutoDriveEditor.Listeners.ControlPointGestures;
import AutoDriveEditor.Managers.ChangeManager;
import AutoDriveEditor.Managers.CurveManager;
import AutoDriveEditor.RoadNetwork.Connection;
import AutoDriveEditor.RoadNetwork.MapNode;

import java.awt.*;
import java.awt.event.MouseEvent;
import java.awt.event.MouseWheelEvent;
import java.awt.geom.Path2D;
import java.awt.geom.Point2D;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.LinkedList;
import java.util.List;
import java.util.Map;
import java.util.Collection;

import static AutoDriveEditor.AutoDriveEditor.curveManager;
import static AutoDriveEditor.AutoDriveEditor.getMapPanel;
import static AutoDriveEditor.Classes.Util_Classes.ColourUtils.lighten;
import static AutoDriveEditor.Classes.Util_Classes.LoggerUtils.LOG;
import static AutoDriveEditor.GUI.Buttons.BaseButton.drawArrowBetween;
import static AutoDriveEditor.GUI.MapPanel.*;
import static AutoDriveEditor.GUI.Menus.DebugMenu.Logging.LogCurveInfoMenu.bDebugLogCurveInfo;
import static AutoDriveEditor.GUI.Menus.DebugMenu.Logging.LogUndoRedoMenu.bDebugLogUndoRedoInfo;
import static AutoDriveEditor.Managers.ScanManager.checkAreaForNodeOverlap;
import static AutoDriveEditor.RoadNetwork.MapNode.NODE_FLAG_REGULAR;
import static AutoDriveEditor.RoadNetwork.RoadMap.showMismatchedIDError;
import static AutoDriveEditor.XMLConfig.AutoSave.resumeAutoSaving;
import static AutoDriveEditor.XMLConfig.AutoSave.suspendAutoSaving;
import static AutoDriveEditor.XMLConfig.EditorXML.*;

@SuppressWarnings("unused")
abstract class CurveBase implements CurveInterface {

    protected Map<Integer, MapNode> controlPointsMap;
    protected Map<MapNode, Point2D.Double> virtualControlPointMap;

    private final LinkedList<MapNode> curvePreviewNodesList;
    private final ArrayList<Connection> curvePreviewConnectionList;
    private int curvePriority;
    private Connection.ConnectionType curveType;
    private int numInterpolations;
    private int numCurrentControlPoints = 1;

    String instanceName = this.getClass().getSimpleName();

    //
    // Every class that extends CurveBase has to implement these 3 methods
    //

    protected abstract void initControlPoints();
    protected abstract void generateInterpolationPoints();
    protected abstract void generateConnections();

    /**
     * Constructor for the CurveBase class, initializes the
     * curve and generates the initial interpolation points.
     */
    public CurveBase() {
        if (bDebugLogCurveInfo) LOG.info("## {}.constructor ## Initializing curve", instanceName);
        this.curvePreviewNodesList = new LinkedList<>();
        this.curvePreviewConnectionList = new ArrayList<>();
        this.curveType = Connection.ConnectionType.REGULAR;
        controlPointsMap = new HashMap<>();
        virtualControlPointMap = new HashMap<>(getMaxControlPoints());
        initCurve();
    }

    @Override
    public void initCurve() {}

    // The CurveBase class does not use most of the mouse events by design, it is implemented
    // here to allow the extended classes to override them and add functionality if needed.
    //
    @Override
    public void mousePressed(MouseEvent e) {}

    @Override
    public void mouseReleased(MouseEvent e) {}

    @Override
    public void mouseClicked(MouseEvent e) {}

    @Override
    public void mouseDragged(MouseEvent e) {}

    @Override
    public void mouseWheelMoved(MouseWheelEvent e) {}

    @Override
    public void mouseMoved(MouseEvent e) {}

    /**
     * <p>Basic checks are performed before the interpolation points
     * for the curve are generated.</p>
     * <br>This method then calls the curve preview generation code.
     */
    private void generatePreview() {
        generateInterpolationPoints();
        generateConnections();
    }

    @Override
    public void moveControlNodeBy(MapNode node, double diffX, double diffY, boolean applyScaling) {}

    /**
     * Default direct drag: move the point like the move widget does, then refresh the preview.
     */
    @Override
    public void dragControlPoint(MapNode node, double diffX, double diffZ, int mouseX, int mouseY) {
        moveControlNodeBy(node, diffX, diffZ, true);
        updateCurve();
    }

    /**
     * Returns the visible control point under the given screen position, or null.
     */
    @Override
    public MapNode getControlPointAtScreenPosition(int x, int y) {
        ArrayList<MapNode> handles = getActiveControlPoints();
        ArrayList<Point2D> screenPositions = new ArrayList<>(handles.size());
        for (MapNode handle : handles) screenPositions.add(worldPosToScreenPos(handle.getX(), handle.getZ()));
        int index = ControlPointGestures.hitIndex(screenPositions, x, y, curveHandleSize / 2.0);
        return (index >= 0) ? handles.get(index) : null;
    }

    @Override
    public void commitCurve() {}

    /**
     * This method is used to cancel the curve creation process.
     * It clears all the control points and resets the curve nodes list.
     */
    @Override
    public void cancelCurve() {
        controlPointsMap.clear();
        virtualControlPointMap.clear();
        curvePreviewNodesList.clear();
        //startNode = null;
    }

    /** Rebuilds the preview nodes and the turn measures, without a repaint (for the Link tool's pending curves). */
    public void refreshPreview() {
        generatePreview();
        measureTurns();
    }

    /**
     * The editing aids of a pending curve drawn by the Link tool: the control polygon, the speed
     * rings and the handles; the Link tool draws the nodes and arrows itself.
     */
    public void drawEditAids(Graphics g) {
        Graphics2D g2d = (Graphics2D) g.create();
        drawControlPolygon(g2d);
        drawSpeedRings(g2d);
        controlPointsMap.entrySet().stream().limit(numCurrentControlPoints).forEach(entry -> {
            MapNode controlNode = entry.getValue();
            if (controlNode.isControlNode()) drawHandle(g2d, controlNodeImage, worldPosToScreenPos(controlNode.x, controlNode.z));
        });
        g2d.dispose();
    }

    /**
     * This method is used to updateWidget the curve preview.
     */
    @Override
    public void updateCurve() {
        generatePreview();
        measureTurns();
        getMapPanel().repaint();
    }

    // the turn AutoDrive sees at each node of drivenPath(), in degrees
    private double[] turnDegrees = new double[0];
    private List<Point2D> turnPoints = Collections.emptyList();

    /**
     * The curve as it will be driven: from its start node to its end node, every node in order.
     * By default the preview nodes; a curve that joins existing nodes adds them at both ends.
     */
    protected List<Point2D> drivenPath() {
        List<Point2D> path = new ArrayList<>(curvePreviewNodesList.size());
        for (MapNode node : curvePreviewNodesList) path.add(node.getWorldPosition2D());
        return path;
    }

    /** @return the existing node the curve starts from, whose links count at the junction; null for none */
    protected MapNode junctionStart() { return null; }

    /** @return the existing node the curve ends at; null for none */
    protected MapNode junctionEnd() { return null; }

    /** Measures the turns of the curve with the rule of the speed checks, junctions included. */
    private void measureTurns() {
        List<Point2D> path = drivenPath();
        turnPoints = path;
        if (curveType == Connection.ConnectionType.REVERSE) {
            // reverse links are driven backwards, not cornered: no corner speed applies
            turnDegrees = new double[path.size()];
            return;
        }
        MapNode start = junctionStart(), end = junctionEnd();
        turnDegrees = CurveTurns.turns(path, arrivals(start), waysOn(start), arrivals(end), waysOn(end), curveType == Connection.ConnectionType.DUAL);
    }

    // links into the node that AutoDrive drives forwards (reverse links are left out, like the checks)
    private static List<Point2D> arrivals(MapNode node) {
        List<Point2D> list = new ArrayList<>();
        if (node != null) for (MapNode a : node.incoming) if (a.outgoing.contains(node)) list.add(a.getWorldPosition2D());
        return list;
    }

    private static List<Point2D> waysOn(MapNode node) {
        List<Point2D> list = new ArrayList<>();
        if (node != null) for (MapNode c : node.outgoing) if (c.incoming.contains(node)) list.add(c.getWorldPosition2D());
        return list;
    }

    @Override
    public double[] getTurnDegrees() { return turnDegrees; }

    private static final Color RING_SLOWER = new Color(255, 214, 0);
    private static final Color RING_SLOW = new Color(255, 140, 0);
    private static final Color RING_CRAWL = new Color(230, 30, 30);

    /** A small ring, coloured by AutoDrive's corner speed, around every node where it slows down. */
    protected void drawSpeedRings(Graphics2D g) {
        if (turnPoints.size() != turnDegrees.length) return;
        Graphics2D g2d = (Graphics2D) g.create();
        g2d.setComposite(AlphaComposite.SrcOver);
        g2d.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        g2d.setStroke(new BasicStroke(2f));
        int r = (int) nodeSizeScaledHalf + 3;
        for (int i = 0; i < turnDegrees.length; i++) {
            CurveTurns.Band band = CurveTurns.band(CurveTurns.speeds(new double[]{turnDegrees[i]})[0]);
            if (band == CurveTurns.Band.NONE) continue;
            g2d.setColor(band == CurveTurns.Band.CRAWL ? RING_CRAWL : band == CurveTurns.Band.SLOW ? RING_SLOW : RING_SLOWER);
            Point p = worldPosToScreenPos(turnPoints.get(i).getX(), turnPoints.get(i).getY());
            g2d.drawOval(p.x - r, p.y - r, r * 2, r * 2);
        }
        g2d.dispose();
    }

    //
    // Getters
    //


    /**
     * This method is used to build a list of all active control points.
     * @return ArrayList of all active control points
     * @see CurveManager
     */
    @Override
    public ArrayList<MapNode> getActiveControlPoints() {
        // only the handles in use are shown, so only those can be picked or dragged
        ArrayList<MapNode> controlPoints = new ArrayList<>();
        int numVisible = Math.min(getNumCurrentControlPoints(), getMaxControlPoints());
        for (int i = 0; i < numVisible; i++) {
            MapNode controlPoint = controlPointsMap.get(i);
            if (controlPoint != null) controlPoints.add(controlPoint);
        }
        return controlPoints;
    }

    public Point2D rotateControlNode(MapNode rotationNode, int mouseX, int mouseY) { return null; }
    public Point2D rotateStartNode(MapNode rotationNode, int mouseX, int mouseY) { return null; }
    public Point2D rotateEndNode(MapNode rotationNode, int mouseX, int mouseY) { return null; }


    /**
     * Returns an array of all the preview nodes.
     * @return LinkedList() of all preview nodes
     */
    public LinkedList<MapNode> getCurvePreviewNodesList() { return curvePreviewNodesList; }

    /**
     * Returns an array of all the preview connections.
     * @return ArrayList() of all preview connections
     */
    public ArrayList<Connection> getCurvePreviewConnectionList() { return curvePreviewConnectionList; }

    /**
     * Returns the number of control points used by the current curve.
     * @return Integer of total control points in use.
     */
    public int getNumCurrentControlPoints() { return numCurrentControlPoints; }

    /**
     * Returns the node priority of the curve points.
     * @return Integer of either 0 (Normal) or 1 (Subprio).
     */
    public int getCurvePriority() { return curvePriority; }

    /**
     * Returns the number of interpolations used by the curve.
     * @return Integer of the number of interpolations.
     */
    @Override
    public int getNumInterpolations() { return numInterpolations; }

    /**
     * Returns the type of curve used by the curve.
     * @return Connection.ConnectionType of the curve.
     * @see Connection.ConnectionType
     */
    @Override
    public Connection.ConnectionType getCurveType() { return curveType; }

    //
    // Setters
    //

    /**
     * Sets the priority of the interpolated points.
     * @param nodeType Integer of either 0 (Normal) or 1 (Subprio).
     * @see MapNode
     */
    @Override
    public void setCurvePriority(int nodeType) {
        this.curvePriority = nodeType;
        updateCurve();
    }

    /**
     * Sets the type of connection used to generate the curve.
     * @param type ConnectionType of the curve.
     * @see Connection.ConnectionType
     */
    @Override
    public void setCurveType(Connection.ConnectionType type) {
        this.curveType = type;
        updateCurve();
    }

    /**
     * Records how many intermediate nodes the curve generated for the current node spacing.
     * @param numPoints Integer of the number of intermediate nodes.
     */
    protected void setNumInterpolations(int numPoints) {
        this.numInterpolations = numPoints;
    }

    /**
     * Curves space their nodes like straight lines, with the line node spacing setting.
     * @return the distance between two curve nodes, in world units
     */
    protected double getNodeSpacing() {
        return linearLineNodeDistance;
    }

    /**
     * Sets the number of control points used by the curve.<br>
     * Will also trigger a preview updateWidget.
     * @param numControlPoints Integer of the number of control points.
     * @see CurveManager
     * @see CurvePanel
     */
    @Override
    public void setNumCurrentControlPoints(int numControlPoints) {
        if (numControlPoints < numCurrentControlPoints) {
            MapNode controlNode = curveManager.getCurrentCurveWidget().getCurrentAnchor();
            if (controlNode != null && controlNode == controlPointsMap.get(numControlPoints)) {
                controlNode.setSelected(false);
                curveManager.getCurrentCurveWidget().setCurrentAnchor(controlPointsMap.get(numControlPoints-1));
            }
        } else if (numControlPoints > numCurrentControlPoints) {
            if (curveManager.getCurrentCurveWidget() != null && curveManager.getCurrentCurveWidget().getCurrentAnchor() != null) {
                //curveManager.getCurrentCurveWidget().getCurrentAnchor().setSelected(false);
                curveManager.getCurrentCurveWidget().setCurrentAnchor(controlPointsMap.get(numControlPoints-1));
            }
        }
        this.numCurrentControlPoints = numControlPoints;
        updateCurve();
    }

    /**
     * Check if the supplied MapNode is a control Node.
     * @param node MapNode to check.
     * @return Boolean true if control node, false if not.
     */
    @Override
    public boolean isControlNode(MapNode node) {
        for (Map.Entry<Integer, MapNode> entry : controlPointsMap.entrySet()) {
            MapNode listNode = entry.getValue();
            if (listNode.isControlNode()) {
                return true;
            }
        }
        return false;
    }

    public ArrayList<MapNode> getNodes() { return null; }

    //
    // draw the curve preview to the screen
    //
    @Override
    public void drawToScreen(Graphics g) {
        if (!curvePreviewNodesList.isEmpty()) {
            Color colour;
            Graphics2D g2d = (Graphics2D) g.create();
            g2d.setComposite(AlphaComposite.SrcOver.derive(0.55f));
            drawControlPolygon(g2d);
            // draw the preview nodes
            for (MapNode node : curvePreviewNodesList) {
                Point2D nodeScreenPos = worldPosToScreenPos(node.getX(), node.getZ());
                g2d.setColor((!MapNode.isSubprio(node.getFlag())) ? lighten(colourNodeRegular,50) : colourNodeSubprio);
                g2d.fillArc((int) (nodeScreenPos.getX() - nodeSizeScaledHalf), (int) (nodeScreenPos.getY() - nodeSizeScaledHalf), (int) nodeSizeScaled, (int) nodeSizeScaled, 0, 360);
            }
            // draw the preview connections
            for (Connection c : curvePreviewConnectionList) {
                drawArrowBetween(g2d, c.getStartNode().getScreenPosition2D(), c.getEndNode().getScreenPosition2D(), c.isDual(), c.getColor());
            }
            drawSpeedRings(g2d);
            // draw the control points
            if (curveManager.getCurrentCurve() == this) g2d.setComposite(AlphaComposite.SrcOver.derive(1f));
            controlPointsMap.entrySet().stream().limit(numCurrentControlPoints).forEach(entry -> {
                MapNode controlNode = entry.getValue();
                Point nodePos = worldPosToScreenPos(controlNode.x, controlNode.z);
                // drawn the same whether selected or hovered: the move cursor is the hover feedback
                if (controlNode.isControlNode()) {
                    drawHandle(g2d, controlNodeImage, nodePos);
                } else if (controlNode.isRotationNode()) {
                    drawHandle(g2d, rotationNodeImage, nodePos);
                }
            });
            g2d.dispose();
            if (curveManager.getCurrentCurve() == this) {
                AutoDriveEditor.GUI.SpacingOverlay.drawIfShown(g, AutoDriveEditor.Classes.Util_Classes.NodeSpacing.format(getNodeSpacing()), AutoDriveEditor.Listeners.MouseListener.currentMouseX, AutoDriveEditor.Listeners.MouseListener.currentMouseY);
            }
        }
    }

    /**
     * World points of the control polygon, drawn as one thin line under the handles.
     * Empty when the curve has none.
     */
    protected List<Point2D> getControlPolygon() { return Collections.emptyList(); }

    private static final Color CONTROL_POLYGON_COLOUR = new Color(255, 255, 255, 110);

    private static final BasicStroke CONTROL_POLYGON_STROKE = new BasicStroke(1f, BasicStroke.CAP_BUTT, BasicStroke.JOIN_MITER, 10f, new float[]{6f, 4f}, 0f);

    /** Draws the control polygon as a thin, dashed, translucent white line. */
    protected void drawControlPolygon(Graphics2D g) {
        List<Point2D> polygon = getControlPolygon();
        if (polygon.size() < 2) return;
        Graphics2D g2d = (Graphics2D) g.create();
        g2d.setComposite(AlphaComposite.SrcOver);
        g2d.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        g2d.setColor(CONTROL_POLYGON_COLOUR);
        g2d.setStroke(CONTROL_POLYGON_STROKE);
        Path2D path = new Path2D.Double();
        for (int i = 0; i < polygon.size(); i++) {
            Point p = worldPosToScreenPos(polygon.get(i).getX(), polygon.get(i).getY());
            if (i == 0) path.moveTo(p.x, p.y); else path.lineTo(p.x, p.y);
        }
        g2d.draw(path);
        g2d.dispose();
    }

    /** Draws a handle icon centred on its point, at the fixed handle size. */
    protected static void drawHandle(Graphics2D g, Image image, Point centre) {
        int half = curveHandleSize / 2;
        g.drawImage(image, centre.x - half, centre.y - half, curveHandleSize, curveHandleSize, null);
    }

    //
    // Changeable implementation for the CurveBase class
    //
    public static class CurveChanger implements ChangeManager.Changeable {

        private final SnapShot curveSnapShot;
        private final boolean isStale;

        public CurveChanger(SnapShot snapShot) {
            this.curveSnapShot = snapShot;
            this.isStale = isStale();
        }

        @Override
        public Collection<MapNode> getChangedNodes() { return this.curveSnapShot.getOriginalNodeList(); }

        @Override
        public Collection<MapNode> getNeighbourNodes() { return this.curveSnapShot.getConnectedNodes(); }

        public void undo() {
            suspendAutoSaving();
            if (bDebugLogUndoRedoInfo) LOG.info("## CurveBase.undo ## CurveBase.undo ## Removing snapshot");
            try {
                this.curveSnapShot.removeOriginalNodes();
            } catch (Exception e) {
                throw new RuntimeException(e);
            }
            for (MapNode node : this.curveSnapShot.getOriginalNodeList()) {
                checkAreaForNodeOverlap(node);
            }
            setStale(this.isStale);
            getMapPanel().repaint();
            resumeAutoSaving();
        }

        public void redo() {
            if (bDebugLogUndoRedoInfo) LOG.info("## CurveBase.undo ## CurveBase.redo ## Removing snapshot");
            suspendAutoSaving();
            try {
                this.curveSnapShot.restoreOriginalNodes();
            } catch (ExceptionUtils.MismatchedIdException e) {
                showMismatchedIDError("CurveChanger.redo()", e);
            }
            setStale(true);
            getMapPanel().repaint();
            resumeAutoSaving();
        }
    }

    @Override
    public String toString() {
        return String.format("%s@%s", this.getClass().getSimpleName(), Integer.toHexString(hashCode()));
    }
}
