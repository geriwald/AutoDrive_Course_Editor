package AutoDriveEditor.GUI.Help;

import java.awt.*;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * Builds the legend entries of the Controls &amp; Legend panel from the colour settings.
 * The colour rules follow NodeDrawThread and ConnectionDrawThread.
 */
public final class LegendModel {

    public enum NodeKind { REGULAR, SUBPRIO, JUNCTION, SELECTED, HOVERED, DESTINATION, PARKING, CONTROL }

    public enum ConnectionKind { REGULAR, DUAL, REVERSE, SUBPRIO, SUBPRIO_DUAL, SUBPRIO_REVERSE, MIXED_DUAL }

    /** One node symbol: a filled node, an optional selection ring and an optional badge. */
    public static final class NodeEntry {
        public final NodeKind kind;
        public final String labelKey;
        public final Color fill;
        public final Color ring; // null when the node has no selection ring

        NodeEntry(NodeKind kind, String labelKey, Color fill, Color ring) {
            this.kind = kind;
            this.labelKey = labelKey;
            this.fill = fill;
            this.ring = ring;
        }
    }

    /** One connection symbol: two nodes joined by an arrow, or by two arrows when dual. */
    public static final class ConnectionEntry {
        public final ConnectionKind kind;
        public final String labelKey;
        public final Color colour;
        public final boolean dual;
        public final Color fromNode;
        public final Color toNode;
        /** Colour of the half next to fromNode: a link is coloured by the node it leads into. */
        public final Color startHalfColour;

        ConnectionEntry(ConnectionKind kind, String labelKey, Color colour, boolean dual, Color fromNode, Color toNode) {
            this(kind, labelKey, colour, colour, dual, fromNode, toNode);
        }

        ConnectionEntry(ConnectionKind kind, String labelKey, Color colour, Color startHalfColour, boolean dual, Color fromNode, Color toNode) {
            this.kind = kind;
            this.labelKey = labelKey;
            this.colour = colour;
            this.startHalfColour = startHalfColour;
            this.dual = dual;
            this.fromNode = fromNode;
            this.toNode = toNode;
        }
    }

    /** One row of the connection legend: a direction, drawn between main and between secondary nodes. */
    public static final class ConnectionRow {
        public final String labelKey;
        public final ConnectionEntry main;
        public final ConnectionEntry secondary;

        ConnectionRow(String labelKey, ConnectionEntry main, ConnectionEntry secondary) {
            this.labelKey = labelKey;
            this.main = main;
            this.secondary = secondary;
        }
    }

    private LegendModel() {}

    /** @return One-way, Two-way and Reverse, each with its main and its secondary look */
    public static List<ConnectionRow> connectionRows(LegendColours c) {
        List<ConnectionEntry> e = connectionEntries(c);
        List<ConnectionRow> rows = new ArrayList<>();
        rows.add(new ConnectionRow("help_legend_row_one_way", e.get(0), e.get(3)));
        rows.add(new ConnectionRow("help_legend_row_two_way", e.get(1), e.get(4)));
        rows.add(new ConnectionRow("help_legend_row_reverse", e.get(2), e.get(5)));
        return rows;
    }

    public static List<NodeEntry> nodeEntries(LegendColours c) {
        List<NodeEntry> list = new ArrayList<>();
        list.add(new NodeEntry(NodeKind.REGULAR, "help_legend_node_regular", c.nodeRegular, null));
        list.add(new NodeEntry(NodeKind.SUBPRIO, "help_legend_node_subprio", c.nodeSubprio, null));
        if (c.nodeJunction != null) list.add(new NodeEntry(NodeKind.JUNCTION, "help_legend_node_junction", c.nodeJunction, null));
        list.add(new NodeEntry(NodeKind.SELECTED, "help_legend_node_selected", c.nodeRegular, c.nodeSelected));
        list.add(new NodeEntry(NodeKind.HOVERED, "help_legend_node_hovered", c.nodeRegular, c.nodeSelected));
        list.add(new NodeEntry(NodeKind.DESTINATION, "help_legend_node_destination", c.nodeRegular, null));
        list.add(new NodeEntry(NodeKind.PARKING, "help_legend_node_parking", c.nodeRegular, null));
        list.add(new NodeEntry(NodeKind.CONTROL, "help_legend_node_control", c.nodeControl, null));
        return Collections.unmodifiableList(list);
    }

    /** A two-way link between a normal and a secondary node: each half takes the colour of the node it leads into. */
    public static ConnectionEntry mixedDualEntry(LegendColours c) {
        return new ConnectionEntry(ConnectionKind.MIXED_DUAL, "help_legend_row_two_way_mixed", c.connectDualSubprio, c.connectDual, true, c.nodeRegular, c.nodeSubprio);
    }

    public static List<ConnectionEntry> connectionEntries(LegendColours c) {
        List<ConnectionEntry> list = new ArrayList<>();
        list.add(new ConnectionEntry(ConnectionKind.REGULAR, "help_legend_connection_regular", c.connectRegular, false, c.nodeRegular, c.nodeRegular));
        list.add(new ConnectionEntry(ConnectionKind.DUAL, "help_legend_connection_dual", c.connectDual, true, c.nodeRegular, c.nodeRegular));
        list.add(new ConnectionEntry(ConnectionKind.REVERSE, "help_legend_connection_reverse", c.connectReverse, false, c.nodeRegular, c.nodeRegular));
        list.add(new ConnectionEntry(ConnectionKind.SUBPRIO, "help_legend_connection_subprio", c.connectSubprio, false, c.nodeSubprio, c.nodeSubprio));
        list.add(new ConnectionEntry(ConnectionKind.SUBPRIO_DUAL, "help_legend_connection_subprio_dual", c.connectDualSubprio, true, c.nodeSubprio, c.nodeSubprio));
        list.add(new ConnectionEntry(ConnectionKind.SUBPRIO_REVERSE, "help_legend_connection_subprio_reverse", c.connectReverseSubprio, false, c.nodeSubprio, c.nodeSubprio));
        return Collections.unmodifiableList(list);
    }
}
