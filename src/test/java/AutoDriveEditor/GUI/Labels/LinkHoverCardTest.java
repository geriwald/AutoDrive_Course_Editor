package AutoDriveEditor.GUI.Labels;

import AutoDriveEditor.GUI.Labels.MapLabelRenderer.HoverRow;
import AutoDriveEditor.RoadNetwork.MapNode;
import org.junit.Test;

import java.util.*;

import static org.junit.Assert.*;

/** The link hover box: its type with the option card's link icon, its ends, its length, how slow it gets, its findings. */
public class LinkHoverCardTest {

    private static final ResourceBundle EN = ResourceBundle.getBundle("locale.AutoDriveEditor", new Locale("en", "US"));

    private static MapNode node(int id, double x, double z) {
        return new MapNode(id, x, 50, z, MapNode.NODE_FLAG_REGULAR, false);
    }

    private static void oneWay(MapNode a, MapNode b) {
        a.outgoing.add(b);
        b.incoming.add(a);
    }

    private static List<String> texts(MapNode a, MapNode b) {
        List<String> t = new ArrayList<>();
        for (HoverRow r : HoverCards.linkRows(a, b, EN::getString)) t.add(r.text());
        return t;
    }

    @Test
    public void aOneWayLinkTellsItsTypeEndsAndLength() {
        MapNode a = node(10912, 0, 0), b = node(10913, 20, 0);
        oneWay(a, b);
        assertEquals(Arrays.asList("One-way", "Nodes: 10912 → 10913", "Length: 20.0 m"), texts(a, b));
        List<HoverRow> rows = HoverCards.linkRows(a, b, EN::getString);
        assertNotNull("the type has the option card's link icon", rows.get(0).icon(14));
        assertTrue(rows.get(0).icon(14).getWidth(null) > 14);
    }

    @Test
    public void theEndsFollowTheWayItIsDrivenWhicheverHalfWasPicked() {
        MapNode a = node(1, 0, 0), b = node(2, 20, 0);
        oneWay(a, b);
        assertEquals("Nodes: 1 → 2", texts(b, a).get(1));
    }

    @Test
    public void aTwoWayLink() {
        MapNode a = node(1, 0, 0), b = node(2, 20, 0);
        oneWay(a, b);
        oneWay(b, a);
        assertEquals(Arrays.asList("Two-way", "Nodes: 1 ↔ 2", "Length: 20.0 m"), texts(a, b));
    }

    @Test
    public void aReverseLinkIsDrivenBackwards() {
        MapNode a = node(1, 0, 0), b = node(2, 20, 0);
        a.outgoing.add(b);
        assertEquals(Arrays.asList("Reverse", "Nodes: 1 → 2", "Length: 20.0 m", "Speed: backwards, 5 to 11 km/h"), texts(a, b));
    }

    @Test
    public void aReversePlusOneWayPairGoesTheOneWayDirection() {
        MapNode a = node(1, 0, 0), b = node(2, 20, 0);
        oneWay(a, b);
        b.outgoing.add(a);
        assertEquals(Arrays.asList("Reverse + one-way", "Nodes: 1 → 2", "Length: 20.0 m", "Speed: backwards, 5 to 11 km/h"), texts(b, a));
    }

    @Test
    public void aLinkIntoASecondaryNodeIsSecondary() {
        MapNode a = node(1, 0, 0), b = new MapNode(2, 20, 50, 0, MapNode.NODE_FLAG_SUBPRIO, false);
        oneWay(a, b);
        assertEquals("One-way, secondary", texts(a, b).get(0));
    }

    @Test
    public void theSlowestEndIsToldWhenATurnSlowsTheVehicle() {
        // a -> b -> c turns 90 degrees at b: AutoDrive slows to 3 km/h
        MapNode a = node(1, 0, 0), b = node(2, 20, 0), c = node(3, 20, 20);
        oneWay(a, b);
        oneWay(b, c);
        assertTrue(texts(a, b).contains("Slowest end: 3 km/h"));
        // straight on: no slowing down to tell
        MapNode d = node(4, 40, 0);
        oneWay(b, d);
        for (String t : texts(a, b)) assertFalse(t, t.startsWith("Slowest end"));
    }

    @Test
    public void aGentleTurnAtTheStartCounts() {
        // p -> a -> b bends by about 24 degrees at a: 24 km/h
        MapNode p = node(1, -20 * Math.cos(Math.toRadians(23.75)), -20 * Math.sin(Math.toRadians(23.75))), a = node(2, 0, 0), b = node(3, 20, 0);
        oneWay(p, a);
        oneWay(a, b);
        assertTrue(texts(a, b).toString(), texts(a, b).contains("Slowest end: 24 km/h"));
    }

    @Test
    public void itsFindingsComeLastWithTheirIcons() {
        MapNode a = node(1, 0, 0), b = node(2, 40, 0);
        oneWay(a, b);
        a.outgoing.add(b);
        List<HoverRow> rows = HoverCards.linkRows(a, b, EN::getString);
        List<String> t = new ArrayList<>();
        for (HoverRow r : rows) t.add(r.text());
        assertEquals(Arrays.asList("One-way", "Nodes: 1 → 2", "Length: 40.0 m",
                "Links: same link stored twice", "Long link: 40 m, AutoDrive cuts the corner"), t);
        assertNotNull(rows.get(3).icon(14));
        assertNotNull(rows.get(4).icon(14));
        assertTrue(rows.get(3).header());
    }
}
