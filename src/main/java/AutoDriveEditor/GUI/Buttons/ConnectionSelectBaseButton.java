package AutoDriveEditor.GUI.Buttons;

import AutoDriveEditor.Managers.ButtonManager;
import AutoDriveEditor.RoadNetwork.Connection;
import AutoDriveEditor.RoadNetwork.MapNode;
import AutoDriveEditor.RoadNetwork.RoadMap;

import java.awt.event.MouseEvent;
import java.awt.geom.Path2D;
import java.awt.geom.Point2D;
import java.awt.geom.Rectangle2D;
import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.Iterator;

import static AutoDriveEditor.AutoDriveEditor.buttonManager;
import static AutoDriveEditor.AutoDriveEditor.getMapPanel;
import static AutoDriveEditor.GUI.MapPanel.screenPosToWorldPos;
import static AutoDriveEditor.GUI.MapPanel.worldPosToScreenPos;
import static AutoDriveEditor.Listeners.MouseListener.currentMouseX;
import static AutoDriveEditor.Listeners.MouseListener.currentMouseY;
import static AutoDriveEditor.Managers.MultiSelectManager.*;
import static AutoDriveEditor.XMLConfig.EditorXML.linearLineNodeDistance;

public abstract class ConnectionSelectBaseButton extends BaseButton implements ButtonManager.ToolTipBuilder {

    // how near the pointer (world units) a link is picked, by the link tools and the map hover
    public static final double LINK_PICK_TOLERANCE = 0.5;
    public static final ArrayList<Connection> connectionsList = new ArrayList<>();
    // end nodes of the links an area drag covers, shown as selected until the drag ends
    private static final ArrayList<MapNode> previewedEnds = new ArrayList<>();
    public final int padding = (int) (linearLineNodeDistance * 2);
    public MapNode lastDetected;
    protected Connection.ConnectionType connectionTypeFilter = Connection.ConnectionType.NONE;

    // any class that extends the base functionality and wants to modify the filter logic
    // must override the filterConnections() function

    @Override
    public Boolean useMultiSelection() { return true; }
    @Override
    public Boolean addSelectedToMultiSelectList() { return false; }
    @Override
    public Boolean ignoreDeselect() { return true; }
    @Override
    public Boolean previewNodeSelectionChange() { return false; }

    @Override
    public void onButtonDeselect() {
        if (!connectionsList.isEmpty()) resetConnectionList();
    }

    @Override
    public void mouseMoved(MouseEvent e) {
        if (buttonManager.getCurrentButton() == this) {
            resetConnectionList();
            Point2D mousePosWorld = screenPosToWorldPos(e.getX(), e.getY());
            getConnectionsAroundPoint(mousePosWorld);
            getMapPanel().repaint();
            filterConnections();
        }
    }

    @Override
    public void mouseDragged(MouseEvent e) {
        if (buttonManager.getCurrentButton() == this && getIsMultiSelectDragging()) {
            resetConnectionList();
            if (useRectangularSelection) {
                getConnectionsInSelectionRectangle(multiSelectRect);
            } else {
                getConnectionsInSelectionPath(getFreeformSelectionPath());
            }
            filterConnections();
            previewEnds();
        }
    }

    // shows the ends of the links the area covers as selected, as the Select tool shows its nodes
    private static void previewEnds() {
        for (Connection connection : connectionsList) {
            for (MapNode node : new MapNode[]{connection.getStartNode(), connection.getEndNode()}) {
                if (node.isSelected()) continue;
                node.setPreviewNodeSelectionChange(true);
                if (!previewedEnds.contains(node)) previewedEnds.add(node);
            }
        }
    }

    @Override
    public void mouseReleased(MouseEvent e) {
        for (Connection segment : connectionsList) {
            if (!segment.getStartNode().getHiddenConnectionsList().contains(segment.getEndNode())) {
                segment.getStartNode().getHiddenConnectionsList().add(segment.getEndNode());
            } else {
                segment.getStartNode().getHiddenConnectionsList().remove(segment.getEndNode());
            }
        }
        resetConnectionList();
        getMapPanel().repaint();
    }

    public void getConnectionsAroundPoint(Point2D point) {
        Point2D mouseWorldPos = screenPosToWorldPos(currentMouseX, currentMouseY);
        for (Connection connection : closestConnectionsNear(RoadMap.networkNodesList, mouseWorldPos.getX(), mouseWorldPos.getY(), LINK_PICK_TOLERANCE)) {
            connectionsList.add(connection);
            lastDetected = connection.getStartNode();
        }
    }

    /**
     * Every connection that passes within tolerance (world units) of the point, anywhere
     * along its length. Only the segment's own bounds are used to skip far connections:
     * filtering on the start node, as before, missed a long link away from its start.
     */
    public static List<Connection> connectionsNear(Collection<MapNode> nodes, double x, double z, double tolerance) {
        List<Connection> hits = new ArrayList<>();
        for (MapNode start : nodes) {
            for (MapNode end : start.outgoing) {
                if (x < Math.min(start.x, end.x) - tolerance || x > Math.max(start.x, end.x) + tolerance
                        || z < Math.min(start.z, end.z) - tolerance || z > Math.max(start.z, end.z) + tolerance) continue;
                if (segmentDistance(start, end, x, z) < tolerance) addConnection(hits, start, end);
            }
        }
        return hits;
    }

    /**
     * The connection under the pointer: of all the links within tolerance, only the closest
     * node pair (both halves when it is a two-way link). Ties go to the link whose middle is
     * nearest the point, so at a junction the pointer picks the link it is over.
     */
    public static List<Connection> closestConnectionsNear(Collection<MapNode> nodes, double x, double z, double tolerance) {
        List<Connection> best = new ArrayList<>();
        double bestDistance = Double.MAX_VALUE, bestMiddle = Double.MAX_VALUE;
        for (Connection connection : connectionsNear(nodes, x, z, tolerance)) {
            MapNode s = connection.getStartNode(), e = connection.getEndNode();
            double distance = segmentDistance(s, e, x, z);
            double middle = Math.hypot((s.x + e.x) / 2 - x, (s.z + e.z) / 2 - z);
            boolean samePair = !best.isEmpty() && samePair(best.get(0), connection);
            if (samePair) {
                best.add(connection);
            } else if (distance < bestDistance - 1e-9 || (Math.abs(distance - bestDistance) <= 1e-9 && middle < bestMiddle)) {
                best.clear();
                best.add(connection);
                bestDistance = distance;
                bestMiddle = middle;
            }
        }
        return best;
    }

    private static boolean samePair(Connection a, Connection b) {
        return (a.getStartNode() == b.getStartNode() && a.getEndNode() == b.getEndNode())
                || (a.getStartNode() == b.getEndNode() && a.getEndNode() == b.getStartNode());
    }

    /** Every connection whose segment crosses the rectangle (world units), wherever its nodes are. */
    public static List<Connection> connectionsInRectangle(Collection<MapNode> nodes, Rectangle2D rect) {
        List<Connection> hits = new ArrayList<>();
        for (MapNode start : nodes) {
            for (MapNode end : start.outgoing) {
                if (rect.intersectsLine(start.x, start.z, end.x, end.z)) addConnection(hits, start, end);
            }
        }
        return hits;
    }

    private static void addConnection(List<Connection> hits, MapNode start, MapNode end) {
        Connection.ConnectionType type = RoadMap.getConnection(start, end);
        if (type != Connection.ConnectionType.UNKNOWN) hits.add(new Connection(start, end, type));
    }

    public double pointToLineDistance(MapNode startNode, MapNode endNode, double worldMouseX, double worldMouseY) {
        return segmentDistance(startNode, endNode, worldMouseX, worldMouseY);
    }

    private static double segmentDistance(MapNode startNode, MapNode endNode, double worldMouseX, double worldMouseY) {

        // calculate the direction vector of the line
        double dx = endNode.x - startNode.x;
        double dy = endNode.z - startNode.z;
        double lengthSquared = dx * dx + dy * dy;

        // handle the special case where the line segment is a point
        if (lengthSquared == 0.0) {
            return Math.sqrt((worldMouseX - startNode.x) * (worldMouseX - startNode.x) + (worldMouseY - startNode.z) * (worldMouseY - startNode.z));
        }

        double t = ((worldMouseX - startNode.x) * dx + (worldMouseY - startNode.z) * dy) / lengthSquared;
        t = Math.max(0, Math.min(1, t));

        double closestX = startNode.x + t * dx;
        double closestY = startNode.z + t * dy;

        return Math.sqrt((worldMouseX - closestX) * (worldMouseX - closestX) +
                (worldMouseY - closestY) * (worldMouseY - closestY));
    }

    private void getConnectionsInSelectionRectangle(Rectangle2D rect) {
        for (Connection connection : connectionsInRectangle(RoadMap.networkNodesList, rect)) {
            connectionsList.add(connection);
            lastDetected = connection.getStartNode();
        }
    }

    private void getConnectionsInSelectionPath(Path2D path) {
        if (path != null) {
            Rectangle2D rec = path.getBounds2D();
            Point2D startWorld = screenPosToWorldPos((int) rec.getX(), (int) rec.getY());
            Point2D endWorld = screenPosToWorldPos((int) (rec.getX() + rec.getWidth()), (int) (rec.getY() + rec.getHeight()));
            double startX = startWorld.getX() - padding;
            double startY = startWorld.getY() - padding;
            double endX = endWorld.getX() + padding;
            double endY = endWorld.getY() + padding;

            for (MapNode mapNode : RoadMap.networkNodesList) {
                for (MapNode outgoing : mapNode.outgoing) {
                    // skip the links whose own bounds miss the selection's bounds (a long link may cross it far from its nodes)
                    if (Math.max(mapNode.x, outgoing.x) < startX || Math.min(mapNode.x, outgoing.x) > endX
                            || Math.max(mapNode.z, outgoing.z) < startY || Math.min(mapNode.z, outgoing.z) > endY) continue;
                    {
                        Point2D pointStart = worldPosToScreenPos(mapNode.x, mapNode.z);
                        Point2D pointEnd = worldPosToScreenPos(outgoing.x, outgoing.z);
                        int interval = (buttonManager.getCurrentButton() != null)? getLineDetectionInterval() : 10;
                        if (isLineIntersectingPath(pointStart, pointEnd, interval, getFreeformSelectionPath())) {
                            Connection.ConnectionType connectionType = RoadMap.getConnection(mapNode, outgoing);
                            if (connectionType != Connection.ConnectionType.UNKNOWN) {
                                connectionsList.add(new Connection(mapNode, outgoing, connectionType));
                            }
                            lastDetected = mapNode;
                        }
                    }
                }
            }
        }
    }

    private boolean isLineIntersectingPath(Point2D point1, Point2D point2, double interval, Path2D path) {
        double length = point1.distance(point2);
        for (double t = 0; t <= 1.0; t += interval / length) {
            double x = point1.getX() + t * (point2.getX() - point1.getX());
            double y = point1.getY() + t * (point2.getY() - point1.getY());
            if (path.contains(x, y)) {
                // Found a point inside the path
                return true;
            }
        }
        // No points inside the path
        return false;
    }

    protected void filterConnections() {
        Iterator<Connection> iterator = connectionsList.iterator();
        while (iterator.hasNext()) {
            Connection connection = iterator.next();
            if (connectionTypeFilter != Connection.ConnectionType.NONE) {
                if (connectionTypeFilter == Connection.ConnectionType.REGULAR) {
                    if (connection.getConnectionType() != Connection.ConnectionType.REGULAR && connection.getConnectionType() != Connection.ConnectionType.CROSSED_REGULAR) {
                        iterator.remove();
                        continue;
                    }
                } else if (connectionTypeFilter == Connection.ConnectionType.REVERSE) {
                    if (connection.getConnectionType() != Connection.ConnectionType.REVERSE && connection.getConnectionType() != Connection.ConnectionType.CROSSED_REVERSE) {
                        iterator.remove();
                        continue;
                    }
                } else {
                    if (connectionTypeFilter != connection.getConnectionType()) {
                        iterator.remove();
                        continue;
                    }
                }
                connection.getStartNode().getPreviewConnectionHiddenList().add(connection.getEndNode());
            }
        }
    }

    public void resetConnectionList() {
        for (MapNode node : previewedEnds) node.setPreviewNodeSelectionChange(false);
        previewedEnds.clear();
        for (Connection connection: connectionsList) {
            connection.getStartNode().getIgnoreDrawingConnectionsList().clear();
            connection.getEndNode().getIgnoreDrawingConnectionsList().clear();
            connection.getStartNode().getPreviewConnectionHiddenList().clear();
        }
        connectionsList.clear();
    }

    public void resetHiddenStatusForConnectionType(Connection.ConnectionType connectionType) {
        for (MapNode node : RoadMap.networkNodesList) {
            if (!node.getHiddenConnectionsList().isEmpty()) {
                Iterator<MapNode> iterator = node.getHiddenConnectionsList().iterator();
                while (iterator.hasNext()) {
                    MapNode hiddenNode = iterator.next();
                    Connection.ConnectionType hiddenConnection = RoadMap.getConnection(node, hiddenNode);
                    if (connectionType == Connection.ConnectionType.REGULAR) {
                        if (hiddenConnection == Connection.ConnectionType.REGULAR || hiddenConnection == Connection.ConnectionType.CROSSED_REGULAR) {
                            iterator.remove();
                        }
                    } else if (connectionType == Connection.ConnectionType.REVERSE) {
                        if (hiddenConnection == Connection.ConnectionType.REVERSE || hiddenConnection == Connection.ConnectionType.CROSSED_REVERSE) {
                            iterator.remove();
                        }
                    } else {
                        // hiddenConnection is neither regular nor reverse
                        if (hiddenConnection == connectionType) {
                            iterator.remove();
                        }
                    }
                }
            }
        }
    }

    //
    // Getters
    //

    public static ArrayList<Connection> getConnectionList() { return connectionsList; }
}
