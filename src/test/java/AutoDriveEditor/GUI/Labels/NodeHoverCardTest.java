package AutoDriveEditor.GUI.Labels;

import AutoDriveEditor.GUI.Checks.CheckBadges;
import AutoDriveEditor.GUI.Checks.CheckStatus;
import AutoDriveEditor.GUI.Labels.MapLabelRenderer.HoverRow;
import AutoDriveEditor.RoadNetwork.MapNode;
import org.junit.Test;

import java.awt.*;
import java.util.*;
import java.util.List;

import static org.junit.Assert.*;

/**
 * The node hover box: its type with the option card's node icon first, then its destination,
 * then its ID, then every finding of the checks with its K4 icon.
 */
public class NodeHoverCardTest {

    private static final ResourceBundle EN = ResourceBundle.getBundle("locale.AutoDriveEditor", new Locale("en", "US"));

    private static List<String> texts(List<HoverRow> rows) {
        List<String> t = new ArrayList<>();
        for (HoverRow r : rows) t.add(r.text());
        return t;
    }

    private static List<HoverRow> rows(MapNode node, HoverCards.Finding... findings) {
        return HoverCards.nodeRows(node, Arrays.asList(findings), EN::getString, true);
    }

    @Test
    public void typeFirstWithItsIconThenTheIdThenTheFindings() {
        MapNode n = new MapNode(10912, 0, 50, 0, MapNode.NODE_FLAG_REGULAR, false);
        List<HoverRow> rows = rows(n,
                new HoverCards.Finding(CheckBadges.Glyph.DEAD_END, CheckStatus.WARNING, "finding_dead_end"),
                new HoverCards.Finding(CheckBadges.Glyph.ISLAND, CheckStatus.WARNING, "finding_island"));
        assertEquals(Arrays.asList("Main node", "ID: 10912", "Dead end: no way on", "Island: disconnected from the main network"), texts(rows));
        Image icon = rows.get(0).icon(14);
        assertNotNull("the node type has its icon", icon);
        assertTrue("the option card glyph keeps its 32 x 20 shape", icon.getWidth(null) > icon.getHeight(null));
        assertNull("the ID row has no icon", rows.get(1).icon(14));
        assertNotNull(rows.get(2).icon(14));
        assertNotNull(rows.get(3).icon(14));
        assertTrue("a rule parts the findings from the ID", rows.get(2).header());
    }

    @Test
    public void aSecondaryNodeSaysSo() {
        MapNode n = new MapNode(7, 0, 50, 0, MapNode.NODE_FLAG_SUBPRIO, false);
        assertEquals(Arrays.asList("Secondary node", "ID: 7"), texts(rows(n)));
    }

    @Test
    public void aDestinationNameComesRightAfterTheType() {
        MapNode n = new MapNode(31, 0, 50, 0, MapNode.NODE_FLAG_REGULAR, false);
        n.createMapMarker("Silo", "Farm");
        List<String> t = texts(rows(n));
        assertEquals("Main node", t.get(0));
        assertEquals("Silo  Farm", t.get(1));
        assertEquals("ID: 31", t.get(2));
    }

    @Test
    public void aNodeAtMinusOneSaysSoEvenBeforeTheChecksRan() {
        MapNode n = new MapNode(5, 0, -1, 0, MapNode.NODE_FLAG_REGULAR, false);
        assertEquals(Arrays.asList("Main node", "ID: 5", "Height: Y = -1, never set"), texts(rows(n)));
        // and only once when the checks say it too
        List<HoverRow> withCheck = rows(n, new HoverCards.Finding(CheckBadges.Glyph.HEIGHTS, CheckStatus.WARNING, "finding_height_minus_one"));
        assertEquals(Arrays.asList("Main node", "ID: 5", "Height: Y = -1, never set"), texts(withCheck));
    }

    @Test
    public void curveControlPointsHaveNoCard() {
        MapNode n = new MapNode(1, 0, 0, 0, MapNode.NODE_FLAG_CONTROL_NODE, false);
        assertTrue(rows(n).isEmpty());
    }

    @Test
    public void theSpeedViewRowComesRightAfterTheId() {
        MapNode n = new MapNode(9, 0, 50, 0, MapNode.NODE_FLAG_REGULAR, false);
        HoverRow speed = new HoverRow(true, null, MapLabelRenderer.hoverSegments("Speed: 24 km/h, turn 18°", false));
        List<HoverRow> rows = HoverCards.nodeRows(n, Collections.singletonList(
                new HoverCards.Finding(CheckBadges.Glyph.DEAD_END, CheckStatus.WARNING, "finding_dead_end")), EN::getString, true, speed);
        assertEquals(Arrays.asList("Main node", "ID: 9", "Speed: 24 km/h, turn 18°", "Dead end: no way on"), texts(rows));
    }
}
