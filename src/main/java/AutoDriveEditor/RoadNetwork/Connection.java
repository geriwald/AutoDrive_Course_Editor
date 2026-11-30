package AutoDriveEditor.RoadNetwork;

import AutoDriveEditor.GUI.RenderThreads.ConnectionDrawThread;
import java.awt.*;
import java.awt.geom.Point2D;
import java.util.Objects;

import static AutoDriveEditor.GUI.MapPanel.worldPosToScreenPos;
import static AutoDriveEditor.RoadNetwork.MapNode.NODE_FLAG_REGULAR;
import static AutoDriveEditor.RoadNetwork.MapNode.NODE_FLAG_SUBPRIO;
import static AutoDriveEditor.XMLConfig.EditorXML.*;

@SuppressWarnings("unused")
public class Connection {

    public enum ConnectionType {
        NONE("None"),
        UNKNOWN("Unknown"),
        MULTIPLE( "Multiple"),
        REGULAR("One-way"),
        SUBPRIO("Secondary one-way"),
        DUAL("Two-way"),
        REVERSE("Reverse"),
        CROSSED("Crossed"),
        CROSSED_REGULAR("Crossed one-way"),
        CROSSED_REVERSE("Crossed Reverse");

        private final String description;

        ConnectionType(String description){
            this.description = description;
        }

        public String getDescription() { return description; }

        /** Colour of this type of link leading into the given node. */
        public Color getColor(MapNode targetNode) {
            return getColor(targetNode.getFlag());
        }

        /** Colour of this type of link leading into a node with the given flag. */
        public Color getColor(int targetFlag) {
            switch (this) {
                case DUAL:
                    return ConnectionDrawThread.dualColour(targetFlag);
                case REVERSE:
                case CROSSED_REVERSE:
                    return ConnectionDrawThread.reverseColour(targetFlag);
                case REGULAR:
                case CROSSED_REGULAR:
                case SUBPRIO:
                    return ConnectionDrawThread.regularColour(targetFlag);
                default:
                    return Color.WHITE;
            }
        }
    }

    private final MapNode startNode;
    private final int startNodeID;
    private final MapNode endNode;
    private final int endNodeID;
    private final ConnectionType connectionType;
    private final boolean isHighlighted;

    public Connection(MapNode startNode, MapNode endNode, ConnectionType connectionType, boolean isHighlighted) {
        this.startNode = startNode;
        this.startNodeID = startNode.id;
        this.endNode = endNode;
        this.endNodeID = endNode.id;
        this.connectionType = connectionType;
        this.isHighlighted = isHighlighted;
    }

    public Connection(MapNode startNode, MapNode endNode, ConnectionType connectionType) {
        this.startNode = startNode;
        this.startNodeID = startNode.id;
        this.endNode = endNode;
        this.endNodeID = endNode.id;
        this.connectionType = connectionType;
        this.isHighlighted = false;
    }

    /** Colour of the link, by the node it leads into; for a two-way link, the half next to the end node. */
    public Color getColor() {
        if (connectionType == ConnectionType.MULTIPLE) return Color.RED;
        return connectionType.getColor(endNode);
    }

    /** For a two-way link, the colour of the half next to the start node; otherwise the link colour. */
    public Color getStartColor() {
        return connectionType == ConnectionType.DUAL ? connectionType.getColor(startNode) : getColor();
    }



    public ConnectionType getConnectionType() {
        return connectionType;
    }

    //
    // Getters
    //

    public MapNode getStartNode() { return startNode; }
    public Point2D getStartNodeScreenPos() { return worldPosToScreenPos(startNode.getX(), startNode.getZ()); }
    public int getStartNodeID() { return startNodeID; }
    public MapNode getEndNode() { return endNode; }
    public Point2D getEndNodeScreenPos() { return worldPosToScreenPos(endNode.getX(), endNode.getZ()); }
    public int getEndNodeID() { return endNodeID; }
    public String getConnectionTypeString() { return connectionType.getDescription(); }

    public boolean isRegular() { return connectionType == ConnectionType.REGULAR || connectionType == ConnectionType.CROSSED_REGULAR || connectionType == ConnectionType.SUBPRIO; }
    public boolean isSubprio() { return connectionType == ConnectionType.REGULAR && MapNode.isSubprio(endNode.getFlag()); }
    public boolean isReverse() { return connectionType == ConnectionType.REVERSE || connectionType == ConnectionType.CROSSED_REVERSE; }
    public boolean isCrossed() { return connectionType == ConnectionType.CROSSED || connectionType == ConnectionType.CROSSED_REGULAR || connectionType == ConnectionType.CROSSED_REVERSE; }
    public boolean isCrossedRegular() { return connectionType == ConnectionType.CROSSED_REGULAR; }
    public boolean isCrossedReverse() { return connectionType == ConnectionType.CROSSED_REVERSE; }
    public boolean isDual() { return connectionType == ConnectionType.DUAL; }

    public boolean isHighlighted() { return isHighlighted; }
    public boolean isReversible() { return connectionType != ConnectionType.DUAL; }
    public boolean isHidden() { return this.startNode.isConnectionHidden(this.endNode); }
    public boolean isSelectable() { return !isHidden() || bSelectHidden; }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (o == null || getClass() != o.getClass()) return false;
        Connection that = (Connection) o;
        return Objects.equals(this.startNode, that.startNode) &&
                Objects.equals(this.endNode, that.endNode) &&
                this.connectionType == that.connectionType;
    }

    @Override
    public int hashCode() {
        return Objects.hash(startNode) + Objects.hash(endNode);
    }

    @Override
    public String toString() {
        return "Connection{" +
                "startNode=" + startNode + " ( ID " + startNodeID + " )" +
                ", endNode=" + endNode + " ( ID " + endNodeID + " )" +
                ", connectionType=" + connectionType +
                ", isHighlighted=" + isHighlighted +
                '}';
    }
}
