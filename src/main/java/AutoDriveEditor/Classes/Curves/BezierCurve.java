package AutoDriveEditor.Classes.Curves;

import AutoDriveEditor.Classes.SnapShot;
import AutoDriveEditor.RoadNetwork.Connection;
import AutoDriveEditor.RoadNetwork.MapNode;
import AutoDriveEditor.RoadNetwork.RoadMap;

import java.awt.geom.Point2D;
import java.util.ArrayList;
import java.util.LinkedList;
import java.util.List;
import java.util.Map;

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

    // a dragged handle moves its virtual point this many times as far (the former Curves tab setting, Q13)
    static final int CONTROL_POINT_MOVE_SCALER = 3;

    public static final String CURVE_TYPE_BEZIER = "Bezier";

    private MapNode startNode;
    private MapNode endNode;

    // side of the chord the default handles bow towards, see CurveHandleLayout
    private int handleSide;
    // once the user moved a handle, changing the number of control points keeps the handles where they are
    private boolean handlesMovedByUser;
    // where the roads at both ends cross, when the curve continues them (see TangentJunction), else null
    private Point2D tangentPoint;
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
     * Move the specified MapNode by the specified distance.
     * @param controlNode The MapNode to move
     * @param diffX The distance to move in the X direction
     * @param diffY The distance to move in the Z direction
     * @param applyScaling If true, apply the CONTROL_POINT_MOVE_SCALER to the movement
     */
    @Override
    public void moveControlNodeBy(MapNode controlNode, double diffX, double diffY, boolean applyScaling) {
        for (Map.Entry<Integer, MapNode> entry : controlPointsMap.entrySet()) {
            if (entry.getValue().equals(controlNode)) {
                if (diffX != 0 || diffY != 0) handlesMovedByUser = true;
                controlNode.x = roundUpDoubleToDecimalPlaces(controlNode.x + diffX, 3);
                controlNode.z = roundUpDoubleToDecimalPlaces(controlNode.z + diffY, 3);

                Point2D oldLocation = virtualControlPointMap.get(controlNode);
                double adjustX = (applyScaling) ? (diffX * CONTROL_POINT_MOVE_SCALER) : diffX;
                double adjustY = (applyScaling) ? (diffY * CONTROL_POINT_MOVE_SCALER) : diffY;
                double newX = oldLocation.getX() + adjustX;
                double newY = oldLocation.getY() + adjustY;
                virtualControlPointMap.get(controlNode).setLocation(newX, newY);
                return;
            }
        }
    }

    /** True once the user moved a handle: the handles then stay where they are. */
    public boolean isHandlesMovedByUser() { return handlesMovedByUser; }

    /** The positions of every handle, the hidden ones too: each is {shown point, virtual point}. */
    public java.util.List<Point2D[]> getHandlePositions() {
        java.util.List<Point2D[]> list = new ArrayList<>();
        for (int i = 0; i < getMaxControlPoints(); i++) {
            MapNode node = controlPointsMap.get(i);
            Point2D virtual = virtualControlPointMap.get(node);
            list.add(new Point2D[]{new Point2D.Double(node.x, node.z), new Point2D.Double(virtual.getX(), virtual.getY())});
        }
        return list;
    }

    /** Puts the handles back where {@link #getHandlePositions()} found them, as moved by the user. */
    public void setHandlePositions(java.util.List<Point2D[]> positions) {
        for (int i = 0; i < getMaxControlPoints() && i < positions.size(); i++) {
            MapNode node = controlPointsMap.get(i);
            node.x = positions.get(i)[0].getX();
            node.z = positions.get(i)[0].getY();
            virtualControlPointMap.get(node).setLocation(positions.get(i)[1]);
        }
        handlesMovedByUser = true;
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
            MapNode controlPoint = createControlNode(this.startNode.x, this.startNode.z);
            controlPointsMap.put(i, controlPoint);
            virtualControlPointMap.put(controlPoint, new Point2D.Double(controlPoint.x, controlPoint.z));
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
            virtualControlPointMap.get(controlPoint).setLocation(controlPoint.x, controlPoint.z);
        }
    }

    // along the roads at both ends when the curve continues them, else spread along the chord
    private Point2D[] defaultHandles(int count) {
        if (tangentPoint != null) {
            return TangentJunction.handles(startNode.getWorldPosition2D(), tangentPoint, endNode.getWorldPosition2D(), count);
        }
        return CurveHandleLayout.defaultHandles(startNode.x, startNode.z, endNode.x, endNode.z, count, handleSide);
    }

    /**
     * Makes the default handles continue the roads at both ends: with one control point it sits
     * at {@code point}, where the roads cross; more control points draw the same curve. Handles
     * the user moved stay where they are.
     */
    public void setTangentControlPoint(Point2D point) {
        tangentPoint = point;
        if (!handlesMovedByUser) {
            layoutDefaultHandles(getNumCurrentControlPoints());
            refreshPreview();
        }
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
     * curve bends, so that no turn between two links reaches AutoDrive's slowdown angle.
     * The end nodes stay exactly where they are.
     *
     * @see AdaptiveSpacing
     */
    @Override
    protected void generateInterpolationPoints() {
        getCurvePreviewNodesList().clear();
        List<Point2D> controls = new ArrayList<>();
        controls.add(startNode.getWorldPosition2D());
        for (int i = 0; i < getNumCurrentControlPoints(); i++) controls.add(virtualControlPointMap.get(controlPointsMap.get(i)));
        controls.add(endNode.getWorldPosition2D());

        List<Point2D> points = AdaptiveSpacing.intermediates(t -> CurveSpacing.bezierPoint(controls, t), getNodeSpacing(), CurveSpacing.MIN_SEGMENTS);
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
        // swap the control points
        for (int i = 0; i < getNumCurrentControlPoints() / 2; i++) {
            // Get the control nodes to swap
            MapNode nodeA = controlPointsMap.get(i);
            Point2D nodeAVirtual = virtualControlPointMap.get(nodeA);
            MapNode nodeB = controlPointsMap.get(getNumCurrentControlPoints() - i - 1);
            Point2D nodeBVirtual = virtualControlPointMap.get(nodeB);

            // Swap their positions
            double tempX = nodeA.x;
            double tempZ = nodeA.z;
            Point2D.Double tempPoint = new Point2D.Double(nodeAVirtual.getX(), nodeAVirtual.getY());
            nodeA.x = nodeB.x;
            nodeA.z = nodeB.z;
            nodeAVirtual.setLocation(nodeBVirtual.getX(), nodeBVirtual.getY());
            nodeB.x = tempX;
            nodeB.z = tempZ;
            nodeBVirtual.setLocation(tempPoint.getX(), tempPoint.getY());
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


