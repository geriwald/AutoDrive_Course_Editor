package AutoDriveEditor.GUI.Help;

import AutoDriveEditor.GUI.Help.LegendModel.ConnectionEntry;
import AutoDriveEditor.GUI.Help.LegendModel.ConnectionKind;
import AutoDriveEditor.GUI.Help.LegendModel.NodeEntry;
import AutoDriveEditor.GUI.Help.LegendModel.NodeKind;
import AutoDriveEditor.XMLConfig.EditorXML;
import org.junit.Test;

import java.awt.*;
import java.util.List;

import static org.junit.Assert.*;

public class LegendModelTest {

    // eleven distinct colours, so a swapped colour cannot go unnoticed
    private static final LegendColours COLOURS = new LegendColours(
            new Color(1, 0, 0), new Color(2, 0, 0), new Color(3, 0, 0), new Color(4, 0, 0),
            new Color(5, 0, 0), new Color(6, 0, 0), new Color(7, 0, 0), new Color(8, 0, 0),
            new Color(9, 0, 0), new Color(10, 0, 0), new Color(11, 0, 0));

    private static NodeEntry node(NodeKind kind) {
        for (NodeEntry e : LegendModel.nodeEntries(COLOURS)) if (e.kind == kind) return e;
        throw new AssertionError("missing " + kind);
    }

    private static ConnectionEntry connection(ConnectionKind kind) {
        for (ConnectionEntry e : LegendModel.connectionEntries(COLOURS)) if (e.kind == kind) return e;
        throw new AssertionError("missing " + kind);
    }

    @Test
    public void nodesUseTheNodeColours() {
        assertEquals(COLOURS.nodeRegular, node(NodeKind.REGULAR).fill);
        assertNull(node(NodeKind.REGULAR).ring);
        assertEquals(COLOURS.nodeSubprio, node(NodeKind.SUBPRIO).fill);
        assertEquals(COLOURS.nodeControl, node(NodeKind.CONTROL).fill);
    }

    @Test
    public void selectedAndHoveredNodesGetTheSelectionRing() {
        assertEquals(COLOURS.nodeSelected, node(NodeKind.SELECTED).ring);
        assertEquals(COLOURS.nodeSelected, node(NodeKind.HOVERED).ring);
    }

    @Test
    public void everyNodeKindIsListedOnceWhenJunctionsAreShown() {
        LegendColours withJunction = COLOURS.withJunction(new Color(11, 0, 0));
        List<NodeEntry> entries = LegendModel.nodeEntries(withJunction);
        assertEquals(NodeKind.values().length, entries.size());
        NodeEntry junction = null;
        for (NodeEntry e : entries) if (e.kind == NodeKind.JUNCTION) junction = e;
        assertNotNull(junction);
        assertEquals(new Color(11, 0, 0), junction.fill);
    }

    @Test
    public void noJunctionEntryWhenJunctionsAreHidden() {
        for (NodeEntry e : LegendModel.nodeEntries(COLOURS)) assertNotEquals(NodeKind.JUNCTION, e.kind);
    }

    @Test
    public void junctionColourFollowsTheSettings() {
        boolean savedShow = EditorXML.bShowJunctionNodes;
        try {
            EditorXML.bShowJunctionNodes = true;
            assertEquals(EditorXML.colourNodeJunction, LegendColours.fromEditorSettings().nodeJunction);
            EditorXML.bShowJunctionNodes = false;
            assertNull(LegendColours.fromEditorSettings().nodeJunction);
        } finally {
            EditorXML.bShowJunctionNodes = savedShow;
        }
    }

    @Test
    public void regularConnectionsFollowTheMapRenderer() {
        assertEquals(COLOURS.connectRegular, connection(ConnectionKind.REGULAR).colour);
        assertFalse(connection(ConnectionKind.REGULAR).dual);
        assertEquals(COLOURS.connectDual, connection(ConnectionKind.DUAL).colour);
        assertTrue(connection(ConnectionKind.DUAL).dual);
        assertEquals(COLOURS.connectReverse, connection(ConnectionKind.REVERSE).colour);
        assertFalse(connection(ConnectionKind.REVERSE).dual);
        assertEquals(COLOURS.nodeRegular, connection(ConnectionKind.REGULAR).fromNode);
    }

    @Test
    public void subprioConnectionsStartFromSubprioNodes() {
        ConnectionEntry oneWay = connection(ConnectionKind.SUBPRIO);
        assertEquals(COLOURS.connectSubprio, oneWay.colour);
        assertEquals(COLOURS.nodeSubprio, oneWay.fromNode);
        ConnectionEntry dual = connection(ConnectionKind.SUBPRIO_DUAL);
        assertEquals(COLOURS.connectDualSubprio, dual.colour);
        assertTrue(dual.dual);
        assertEquals(COLOURS.nodeSubprio, dual.toNode);
        assertEquals(COLOURS.connectReverseSubprio, connection(ConnectionKind.SUBPRIO_REVERSE).colour);
    }

    @Test
    public void coloursComeFromTheCurrentSettings() {
        Color saved = EditorXML.colourConnectDual;
        try {
            EditorXML.colourConnectDual = new Color(12, 34, 56);
            LegendColours live = LegendColours.fromEditorSettings();
            assertEquals(new Color(12, 34, 56), live.connectDual);
            assertNotEquals(live, COLOURS);
        } finally {
            EditorXML.colourConnectDual = saved;
        }
    }

    @Test
    public void connectionsFormFourRowsOfMainAndSecondary() {
        List<LegendModel.ConnectionRow> rows = LegendModel.connectionRows(COLOURS);
        assertEquals(4, rows.size());
        assertEquals("help_legend_row_one_way", rows.get(0).labelKey);
        assertEquals(ConnectionKind.REGULAR, rows.get(0).main.kind);
        assertEquals(ConnectionKind.SUBPRIO, rows.get(0).secondary.kind);
        assertEquals("help_legend_row_two_way", rows.get(1).labelKey);
        assertEquals(ConnectionKind.DUAL, rows.get(1).main.kind);
        assertEquals(ConnectionKind.SUBPRIO_DUAL, rows.get(1).secondary.kind);
        assertEquals("help_legend_row_reverse", rows.get(2).labelKey);
        assertEquals(ConnectionKind.REVERSE, rows.get(2).main.kind);
        assertEquals(ConnectionKind.SUBPRIO_REVERSE, rows.get(2).secondary.kind);
        assertEquals("help_legend_row_reverse_plus_one_way", rows.get(3).labelKey);
        assertEquals(ConnectionKind.REVERSE_PLUS_ONE_WAY, rows.get(3).main.kind);
        assertEquals(ConnectionKind.SUBPRIO_REVERSE_PLUS_ONE_WAY, rows.get(3).secondary.kind);
    }

    @Test
    public void reversePlusOneWayIsAOneWayWithAReverseLinkBack() {
        ConnectionEntry main = LegendModel.connectionRows(COLOURS).get(3).main;
        assertFalse(main.dual);
        assertEquals(COLOURS.connectRegular, main.colour);
        assertEquals(COLOURS.connectReverse, main.backColour);
        ConnectionEntry secondary = LegendModel.connectionRows(COLOURS).get(3).secondary;
        assertEquals(COLOURS.connectSubprio, secondary.colour);
        assertEquals(COLOURS.connectReverseSubprio, secondary.backColour);
        assertNull(LegendModel.connectionRows(COLOURS).get(0).main.backColour);
    }

    @Test
    public void reversePlusOneWayIsOneLineInItsOwnColour() {
        List<LegendModel.ConnectionRow> rows = LegendModel.connectionRows(COLOURS);
        assertEquals(COLOURS.connectReverseOneWay, rows.get(3).main.lineColour);
        assertEquals(COLOURS.connectReverseOneWay, rows.get(3).secondary.lineColour);
        for (int i = 0; i < 3; i++) {
            assertEquals(rows.get(i).main.colour, rows.get(i).main.lineColour);
            assertEquals(rows.get(i).secondary.colour, rows.get(i).secondary.lineColour);
        }
    }

    @Test
    public void aTwoWayLinkToASecondaryNodeIsWhollySecondary() {
        ConnectionEntry e = LegendModel.twoWayToSecondaryEntry(COLOURS);
        assertTrue(e.dual);
        assertEquals("help_legend_row_two_way_to_secondary", e.labelKey);
        assertEquals(COLOURS.nodeRegular, e.fromNode);
        assertEquals(COLOURS.nodeSubprio, e.toNode);
        assertEquals(COLOURS.connectDualSubprio, e.colour);
    }
}
