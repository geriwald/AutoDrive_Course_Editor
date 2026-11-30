package AutoDriveEditor.Classes.Curves;

import AutoDriveEditor.Classes.SnapShot;
import AutoDriveEditor.RoadNetwork.Connection;
import AutoDriveEditor.RoadNetwork.MapNode;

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
import static AutoDriveEditor.XMLConfig.EditorXML.controlPointMoveScaler;
import static AutoDriveEditor.XMLConfig.EditorXML.curveControlPointDefault;

public class BezierCurve extends CurveBase {

    public static final String CURVE_TYPE_BEZIER = "Bezier";

    private MapNode startNode;
    private MapNode endNode;

    /**
     * Constructor for the BezierCurve class, initializes the
     * curve and generates the initial interpolation points.
     *
     * @param startNode Node to start the curve from
     * @param endNode   Node to end the curve at
     */
    public BezierCurve(MapNode startNode, MapNode endNode) {
        // We have to call super here to let the BaseCurve class constructor initialize
        // the base code and all the common data structures needed for the curve.
        super();
        // initialize the curve start and end points
        this.startNode = startNode;
        this.endNode = endNode;
        // initialize the control points
        initControlPoints();
        // set the initial number of control points ( will also trigger initial curve generation )
        setNumCurrentControlPoints(curveControlPointDefault);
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
     * @param applyScaling If true, apply the controlPointMoveScaler to the movement
     */
    @Override
    public void moveControlNodeBy(MapNode controlNode, double diffX, double diffY, boolean applyScaling) {
        for (Map.Entry<Integer, MapNode> entry : controlPointsMap.entrySet()) {
            if (entry.getValue().equals(controlNode)) {
                controlNode.x = roundUpDoubleToDecimalPlaces(controlNode.x + diffX, 3);
                controlNode.z = roundUpDoubleToDecimalPlaces(controlNode.z + diffY, 3);

                Point2D oldLocation = virtualControlPointMap.get(controlNode);
                double adjustX = (applyScaling) ? (diffX * controlPointMoveScaler) : diffX;
                double adjustY = (applyScaling) ? (diffY * controlPointMoveScaler) : diffY;
                double newX = oldLocation.getX() + adjustX;
                double newY = oldLocation.getY() + adjustY;
                virtualControlPointMap.get(controlNode).setLocation(newX, newY);
                return;
            }
        }
    }

    /**
     * Initialize all the control points set using the Min and Max settings
     * @see #getMinControlPoints()
     * @see #getMaxControlPoints()
     */
    @Override
    protected void initControlPoints() {
        double controlX = this.startNode.x * .5 + this.endNode.x * .5;
        double controlZ = this.startNode.z * .5 + this.endNode.z * .5;
        for (int i=0; i < getMaxControlPoints(); i++) {
            MapNode controlPoint = createControlNode(controlX, controlZ);
            controlPointsMap.put(i, controlPoint);
            virtualControlPointMap.put(controlPoint, new Point2D.Double(controlPoint.x, controlPoint.z));
        }
    }

    /**
     * Places the intermediate nodes at the line node spacing, at equal distances
     * along the curve. The end nodes stay exactly where they are.
     *
     * @see CurveSpacing
     */
    @Override
    protected void generateInterpolationPoints() {
        getCurvePreviewNodesList().clear();
        List<Point2D> controls = new ArrayList<>();
        controls.add(startNode.getWorldPosition2D());
        for (int i = 0; i < getNumCurrentControlPoints(); i++) controls.add(virtualControlPointMap.get(controlPointsMap.get(i)));
        controls.add(endNode.getWorldPosition2D());

        List<Point2D> fine = CurveSpacing.sampleBezier(controls);
        int segments = CurveSpacing.segmentCount(CurveSpacing.length(fine), getNodeSpacing());
        List<Point2D> points = CurveSpacing.resample(fine, segments);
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
        changeManager.addChangeable( new CurveChanger(new SnapShot(networkNodes)));
        resumeAutoSaving();
        curveManager.getCurrentCurveWidget().setCurrentAnchor(null);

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
        widgetManager.updateAllWidgets();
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
        return node.equals(startNode) || node.equals(endNode);
    }



    /**
     * Return the start node of the curve
     * @return Curve start node
     */
    public MapNode getStartNode() { return startNode; }

    /**
     * Return the end node of the curve
     * @return Curve end node
     */
    public MapNode getEndNode() { return endNode; }

    public int getRotationAngle(MapNode startNode) { return 0; }

}


