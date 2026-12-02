package AutoDriveEditor.Classes.Curves;

import AutoDriveEditor.Classes.SnapShot;
import AutoDriveEditor.RoadNetwork.Connection;
import AutoDriveEditor.RoadNetwork.MapNode;
import AutoDriveEditor.RoadNetwork.RoadMap;

import java.awt.geom.Point2D;
import java.util.ArrayList;
import java.util.LinkedList;
import java.util.List;

import static AutoDriveEditor.AutoDriveEditor.*;
import static AutoDriveEditor.Classes.Util_Classes.LoggerUtils.LOG;
import static AutoDriveEditor.Classes.Util_Classes.MathUtils.roundUpDoubleToDecimalPlaces;
import static AutoDriveEditor.GUI.MapPanel.createConnectionBetween;
import static AutoDriveEditor.GUI.Menus.DebugMenu.Logging.LogCurveInfoMenu.bDebugLogCurveInfo;
import static AutoDriveEditor.RoadNetwork.MapNode.*;
import static AutoDriveEditor.XMLConfig.AutoSave.resumeAutoSaving;
import static AutoDriveEditor.XMLConfig.AutoSave.suspendAutoSaving;
import static AutoDriveEditor.XMLConfig.EditorXML.curveControlPointDefault;

public class BezierCurve extends CurveBase {

    public static final String CURVE_TYPE_BEZIER = "Bezier";

    private MapNode startNode;
    private MapNode endNode;

    // side of the chord the default handles bow towards, see CurveHandleLayout
    private int handleSide;
    // once the user moved a handle, changing the number of control points keeps the handles where they are
    private boolean handlesMovedByUser;
    // where the roads at both ends cross, when the curve continues them (see TangentJunction), else null
    private Point2D tangentPoint;
    // the roads at the ends, extended beyond them (HandleConstraint), or null for a free end
    private HandleConstraint.Line startLine;
    private HandleConstraint.Line endLine;
    // an end node created for this curve (Ctrl + click off the nodes): cancel removes it, commit keeps it
    private MapNode newEndNode;
    // set while the commit takes its undo snapshot: the snapshot skips the anchors of open curves
    private boolean committing;

    /**
     * Constructor for the BezierCurve class, initializes the
     * curve and generates the initial interpolation points.
     *
     * @param startNode Node to start the curve from
     * @param endNode   Node to end the curve at
     */
    public BezierCurve(MapNode startNode, MapNode endNode) {
        this(startNode, endNode, null);
    }

    /**
     * @param sideHint world position (the mouse at creation time) on the side the curve
     *                 should bow towards, or null for the default side
     */
    public BezierCurve(MapNode startNode, MapNode endNode, Point2D sideHint) {
        // We have to call super here to let the BaseCurve class constructor initialize
        // the base code and all the common data structures needed for the curve.
        super();
        // initialize the curve start and end points
        this.startNode = startNode;
        this.endNode = endNode;
        this.handleSide = CurveHandleLayout.sideOf(startNode.x, startNode.z, endNode.x, endNode.z, sideHint);
        // initialize the control points
        initControlPoints();
        // set the initial number of control points ( will also trigger initial curve generation )
        setNumCurrentControlPoints(curveControlPointDefault);
    }

    /**
     * Marks the end node as created for this curve: cancelling the curve removes it from the
     * network, applying it keeps it in the same undo step as the curve. It takes the curve's
     * node priority.
     */
    public void setEndNodeCreatedForCurve() {
        this.newEndNode = this.endNode;
        this.newEndNode.flag = getCurvePriority();
    }

    @Override
    public void setCurvePriority(int nodeType) {
        if (newEndNode != null) newEndNode.flag = nodeType;
        super.setCurvePriority(nodeType);
    }

    @Override
    public void cancelCurve() {
        if (newEndNode != null) {
            RoadMap.removeMapNode(newEndNode);
            newEndNode = null;
            getMapPanel().repaint();
        }
        super.cancelCurve();
    }

    /**
     * Get the minimum number of nodes for this curve
     * This is the minimum number of control points that can be used to create the curve.
     */
    @Override
    public int getMinControlPoints() { return 1; }

    /**
     * The maximum number of nodes for this curve
     * This is the maximum number of control points that can be used to create the curve.
     */
    @Override
    public int getMaxControlPoints() { return 4;}

    /**
     * Moves a handle by the given distance. The handle is the Bézier control point itself:
     * the curve always runs through the handles as they are shown.
     *
     * @param controlNode the handle to move
     * @param diffX       the distance to move in the X direction
     * @param diffY       the distance to move in the Z direction
     */
    @Override
    public void moveControlNodeBy(MapNode controlNode, double diffX, double diffY) {
        if (!controlPointsMap.containsValue(controlNode)) return;
        if (diffX != 0 || diffY != 0) handlesMovedByUser = true;
        controlNode.x = roundUpDoubleToDecimalPlaces(controlNode.x + diffX, 3);
        controlNode.z = roundUpDoubleToDecimalPlaces(controlNode.z + diffY, 3);
    }

    /** True once the user moved a handle: the handles then stay where they are. */
    public boolean isHandlesMovedByUser() { return handlesMovedByUser; }

    /** The positions of every handle, the hidden ones too. */
    public List<Point2D> getHandlePositions() {
        List<Point2D> list = new ArrayList<>();
        for (int i = 0; i < getMaxControlPoints(); i++) list.add(controlPointsMap.get(i).getWorldPosition2D());
        return list;
    }

    /** Puts the handles back where {@link #getHandlePositions()} found them, as moved by the user. */
    public void setHandlePositions(List<Point2D> positions) {
        for (int i = 0; i < getMaxControlPoints() && i < positions.size(); i++) {
            MapNode node = controlPointsMap.get(i);
            node.x = positions.get(i).getX();
            node.z = positions.get(i).getY();
        }
        handlesMovedByUser = true;
        refreshPreview();
    }

    /**
     * Puts the handles back to the default layout for the current number of control points, as
     * if the user had never moved them (see {@link #setEndLines}).
     */
    public void resetHandles(HandleConstraint.Line start, HandleConstraint.Line end) {
        setLines(start, end);
        handlesMovedByUser = false;
        layoutDefaultHandles(getNumCurrentControlPoints());
        refreshPreview();
    }

    /**
     * Initialize all the control points set using the Min and Max settings
     * @see #getMinControlPoints()
     * @see #getMaxControlPoints()
     */
    @Override
    protected void initControlPoints() {
        for (int i=0; i < getMaxControlPoints(); i++) {
            controlPointsMap.put(i, createControlNode(this.startNode.x, this.startNode.z));
        }
        layoutDefaultHandles(curveControlPointDefault);
    }

    /**
     * Places the handles at their default positions, spread along the chord and
     * offset to one side (see {@link CurveHandleLayout}). The first {@code numActive}
     * handles get the layout for that curve order; hidden handles get the layout
     * for the maximum order, so they appear at a sensible spot when shown.
     */
    private void layoutDefaultHandles(int numActive) {
        Point2D[] active = defaultHandles(numActive);
        Point2D[] all = defaultHandles(getMaxControlPoints());
        for (int i = 0; i < getMaxControlPoints(); i++) {
            Point2D pos = (i < numActive) ? active[i] : all[i];
            MapNode controlPoint = controlPointsMap.get(i);
            controlPoint.x = roundUpDoubleToDecimalPlaces(pos.getX(), 3);
            controlPoint.z = roundUpDoubleToDecimalPlaces(pos.getY(), 3);
        }
    }

    /**
     * The default handles. When both roads cross in front of their ends, the curve continues
     * both: one control point sits on the crossing, more draw the same curve. Otherwise, with two
     * or more control points, the first handle sits on the start's road line and the last on the
     * end's, each a third of the chord from its node, and the handles between them are spread
     * between those two; an end without a road keeps the handle spread along the chord.
     */
    private Point2D[] defaultHandles(int count) {
        if (tangentPoint != null) {
            return TangentJunction.handles(startNode.getWorldPosition2D(), tangentPoint, endNode.getWorldPosition2D(), count);
        }
        Point2D[] handles = CurveHandleLayout.defaultHandles(startNode.x, startNode.z, endNode.x, endNode.z, count, handleSide);
        if (count < 2 || (startLine == null && endLine == null)) return handles;
        double reach = startNode.getWorldPosition2D().distance(endNode.getWorldPosition2D()) / 3;
        if (startLine != null) handles[0] = along(startLine, reach);
        if (endLine != null) handles[count - 1] = along(endLine, reach);
        Point2D first = handles[0], last = handles[count - 1];
        for (int i = 1; i < count - 1; i++) {
            double f = i / (double) (count - 1);
            handles[i] = new Point2D.Double(first.getX() + f * (last.getX() - first.getX()), first.getY() + f * (last.getY() - first.getY()));
        }
        return handles;
    }

    private static Point2D along(HandleConstraint.Line line, double distance) {
        return new Point2D.Double(line.origin.getX() + distance * line.direction.getX(), line.origin.getY() + distance * line.direction.getY());
    }

    /**
     * Makes the default handles follow the roads at the ends (see {@link #defaultHandles}).
     * Handles the user moved stay where they are.
     *
     * @param start the start's road line, or null for a free start
     * @param end   the end's road line, or null for a free end
     */
    public void setEndLines(HandleConstraint.Line start, HandleConstraint.Line end) {
        setLines(start, end);
        if (!handlesMovedByUser) {
            layoutDefaultHandles(getNumCurrentControlPoints());
            refreshPreview();
        }
    }

    private void setLines(HandleConstraint.Line start, HandleConstraint.Line end) {
        startLine = start;
        endLine = end;
        tangentPoint = (start != null && end != null)
                ? TangentJunction.controlPoint(start.origin, start.direction, end.origin, end.direction) : null;
    }

    /** Where the roads at both ends cross, when the default handles continue them, else null. */
    public Point2D getTangentControlPoint() { return tangentPoint; }

    /**
     * Until the user moves a handle, a new number of control points re-spreads the
     * handles for the new curve order.
     */
    @Override
    public void setNumCurrentControlPoints(int numControlPoints) {
        if (!handlesMovedByUser && !controlPointsMap.isEmpty()) layoutDefaultHandles(numControlPoints);
        super.setNumCurrentControlPoints(numControlPoints);
    }

    /**
     * Places the intermediate nodes no further apart than the node spacing, closer where the
     * curve bends, so that AutoDrive keeps the Target speed at every node and slows down to a
     * speed the radius allows on a tight bend (see TurnLimit).
     * The end nodes stay exactly where they are.
     *
     * @see AdaptiveSpacing
     */
    @Override
    protected void generateInterpolationPoints() {
        getCurvePreviewNodesList().clear();
        List<Point2D> controls = new ArrayList<>();
        controls.add(startNode.getWorldPosition2D());
        for (int i = 0; i < getNumCurrentControlPoints(); i++) controls.add(controlPointsMap.get(i).getWorldPosition2D());
        controls.add(endNode.getWorldPosition2D());

        List<Point2D> points = AdaptiveSpacing.intermediates(t -> CurveSpacing.bezierPoint(controls, t), getNodeSpacing(), CurveSpacing.MIN_SEGMENTS,
                AdaptiveSpacing.DEFAULT_SAMPLES, AutoDriveEditor.XMLConfig.ToolSettings.getTurnLimit());
        setNumInterpolations(points.size());
        int id = 0;
        for (Point2D point : points) {
            // the preview node has no Y value, it is for display only
            getCurvePreviewNodesList().add(createMapNode(id++, point.getX(), -1, point.getY(), this.getCurvePriority(), false));
        }
    }

    /**
     * Generate the connections between all nodes in the list.
     */
    @Override
    protected void generateConnections() {
        LinkedList<MapNode> curveNodesList = getCurvePreviewNodesList();
        ArrayList<Connection> curveConnectionList = getCurvePreviewConnectionList();

        curveConnectionList.clear();
        curveConnectionList.add(new Connection(this.startNode, curveNodesList.getFirst(), getCurveType()));
        for (int j = 0; j < curveNodesList.size() - 1; j++) {
            MapNode startNode = curveNodesList.get(j);
            MapNode endNode = curveNodesList.get(j + 1);
            curveConnectionList.add(new Connection(startNode, endNode, getCurveType()));
        }
        curveConnectionList.add(new Connection(curveNodesList.getLast(), this.endNode, getCurveType()));
    }

    /**
     * This method is used to commit the curve to the current map.
     * It uses the positions of the preview nodes to create
     * the actual nodes added to the map.
     */
    @Override
    public void commitCurve() {

        suspendAutoSaving();
        LinkedList<MapNode> networkNodes  = new LinkedList<>();

        if (this.startNode.y != -1 && this.endNode.y == -1) {
            this.endNode.y = this.startNode.y;
        }
        if (this.endNode.y != -1 && this.startNode.y == -1) {
            this.startNode.y = this.endNode.y;
        }

        float yInterpolation = (float) ((endNode.y - startNode.y) / (this.getCurvePreviewNodesList().size() - 1));

        for (int j = 0; j < getCurvePreviewNodesList().size(); j++) {
            MapNode tempNode = getCurvePreviewNodesList().get(j);
            double heightMapY = startNode.y + ( yInterpolation * j);
            MapNode newNode = createNewNetworkNode(tempNode.x, heightMapY, tempNode.z, this.getCurvePriority(), false);
            networkNodes.add(newNode);
        }

        connectNodes(networkNodes);
        // a new end node goes into the same undo step; it is older than the curve nodes, so it comes first
        if (newEndNode != null) networkNodes.addFirst(newEndNode);
        newEndNode = null;
        committing = true;
        changeManager.addChangeable( new CurveChanger(new SnapShot(networkNodes)));
        committing = false;
        resumeAutoSaving();

        if (bDebugLogCurveInfo) LOG.info("## {}.commitCurve() ## Created {} nodes", instanceName, getCurvePreviewNodesList().size());
    }

    /**
     * This method is used to connect all the nodes in the curve.
     * @param nodesList List of nodes added to map
     */
    private void connectNodes(LinkedList<MapNode> nodesList) {
        createConnectionBetween(startNode, nodesList.getFirst(), getCurveType());
        for (int j = 0; j < nodesList.size() - 1; j++) {
            MapNode startNode = nodesList.get(j);
            MapNode endNode = nodesList.get(j+1);
            createConnectionBetween(startNode,endNode, getCurveType());
        }
        createConnectionBetween(nodesList.getLast(), endNode, getCurveType());
    }

    /**
     * This method will attempt to swap the anchor points and all control
     * node positions to reverse the curve direction and maintain the curve shape.
     * <br>
     * NOTE: not fully tested, have not found a failure so far.
     */
    @Override
    public void swapCurveDirection() {
        // call the base class method to swap the start and end nodes
        MapNode tempNode = startNode;
        startNode = endNode;
        endNode = tempNode;
        // the reversed chord has the opposite normal; keep the bow on the same side
        handleSide = -handleSide;
        HandleConstraint.Line line = startLine;
        startLine = endLine;
        endLine = line;
        // swap the control points
        for (int i = 0; i < getNumCurrentControlPoints() / 2; i++) {
            MapNode nodeA = controlPointsMap.get(i);
            MapNode nodeB = controlPointsMap.get(getNumCurrentControlPoints() - i - 1);
            double tempX = nodeA.x;
            double tempZ = nodeA.z;
            nodeA.x = nodeB.x;
            nodeA.z = nodeB.z;
            nodeB.x = tempX;
            nodeB.z = tempZ;
        }
        updateCurve();
    }

    /**
     * The classic control polygon: start node, each visible control point in order, end node.
     */
    @Override
    protected List<Point2D> getControlPolygon() {
        List<Point2D> handles = new ArrayList<>();
        for (int i = 0; i < getNumCurrentControlPoints(); i++) handles.add(controlPointsMap.get(i).getWorldPosition2D());
        return CurveHandleDisplay.bezierPolygon(startNode.getWorldPosition2D(), handles, endNode.getWorldPosition2D());
    }

    /**
     * Check if the given node is a curve anchor node.
     * Anchor nodes are either the start or end node of the curve.
     *
     * @param node The MapNode to check
     * @return true if the node is a curve anchor node, false otherwise
     */
    @Override
    public boolean isCurveAnchorNode(MapNode node) {
        return !committing && (node.equals(startNode) || node.equals(endNode));
    }



    /**
     * Return the start node of the curve
     * @return Curve start node
     */
    public MapNode getStartNode() { return startNode; }

    @Override
    protected List<Point2D> drivenPath() {
        List<Point2D> path = new ArrayList<>(super.drivenPath());
        path.add(0, startNode.getWorldPosition2D());
        path.add(endNode.getWorldPosition2D());
        return path;
    }

    @Override
    protected MapNode junctionStart() { return startNode; }

    @Override
    protected MapNode junctionEnd() { return endNode; }

    /**
     * Return the end node of the curve
     * @return Curve end node
     */
    public MapNode getEndNode() { return endNode; }

    public int getRotationAngle(MapNode startNode) { return 0; }

}


