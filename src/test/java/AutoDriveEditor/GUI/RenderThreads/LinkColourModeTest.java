package AutoDriveEditor.GUI.RenderThreads;

import AutoDriveEditor.GUI.Checks.NodeSpeed;
import AutoDriveEditor.GUI.Speed.MapColours;
import AutoDriveEditor.GUI.Speed.MapColours.Links;
import AutoDriveEditor.GUI.Speed.SpeedRamp;
import AutoDriveEditor.RoadNetwork.LinkKinds;
import AutoDriveEditor.RoadNetwork.LinkType;
import AutoDriveEditor.RoadNetwork.MapNode;
import org.junit.Test;

import java.awt.*;
import java.awt.geom.Point2D;
import java.util.HashMap;
import java.util.Map;

import static AutoDriveEditor.XMLConfig.EditorXML.*;
import static org.junit.Assert.*;

/** The link colour of each Links mode of the Map colours menu: Direction, Priority, Speed. */
public class LinkColourModeTest {

    private final Map<MapNode, NodeSpeed> speeds = new HashMap<>();

    private static MapNode node(int id) {
        return new MapNode(id, id * 10, 0, 0, 0, false);
    }

    private static MapNode subprio(int id) {
        MapNode n = node(id);
        n.flag = MapNode.NODE_FLAG_SUBPRIO;
        return n;
    }

    private ConnectionDrawThread.ConnectionDrawList entry(MapNode s, MapNode t, Links mode) {
        return ConnectionDrawThread.linkEntry(s, t, new Point2D.Double(s.x, s.z), new Point2D.Double(t.x, t.z),
                s.flag, t.flag, false, false, mode, speeds::get);
    }

    @Test
    public void directionKeepsTheGameColours() {
        MapNode a = node(1), b = node(2), c = subprio(3), d = node(4), e = node(5);
        LinkKinds.set(a, b, LinkType.ONE_WAY);
        LinkKinds.set(b, c, LinkType.ONE_WAY);
        LinkKinds.set(d, e, LinkType.TWO_WAY);
        assertEquals(colourConnectRegular, entry(a, b, Links.DIRECTION).colour);
        assertEquals(colourConnectSubprio, entry(b, c, Links.DIRECTION).colour);
        assertEquals(colourConnectDual, entry(d, e, Links.DIRECTION).colour);
    }

    @Test
    public void priorityColoursByTheNodeTheLinkLeadsInto() {
        MapNode a = node(1), b = node(2), c = subprio(3), d = node(4), e = subprio(5), f = node(6), g = node(7);
        LinkKinds.set(a, b, LinkType.ONE_WAY);
        LinkKinds.set(b, c, LinkType.ONE_WAY);
        LinkKinds.set(d, e, LinkType.TWO_WAY);
        LinkKinds.set(f, g, LinkType.REVERSE);
        assertEquals(MapColours.PRIORITY_MAIN, entry(a, b, Links.PRIORITY).colour);
        assertEquals(MapColours.PRIORITY_MAIN, entry(a, b, Links.PRIORITY).lineColour);
        assertEquals(MapColours.PRIORITY_SECONDARY, entry(b, c, Links.PRIORITY).colour);
        // a two-way link leads into both nodes: secondary when either is
        assertEquals(MapColours.PRIORITY_SECONDARY, entry(d, e, Links.PRIORITY).colour);
        assertEquals(MapColours.PRIORITY_MAIN, entry(f, g, Links.PRIORITY).colour);
        assertNotEquals(MapColours.PRIORITY_MAIN, MapColours.PRIORITY_SECONDARY);
    }

    @Test
    public void priorityGivesAReversePlusOneWayPairLineThePriorityOfEitherEnd() {
        MapNode a = node(1), b = subprio(2);
        LinkKinds.set(a, b, LinkType.REVERSE_PLUS_ONE_WAY);
        ConnectionDrawThread.ConnectionDrawList forward = entry(a, b, Links.PRIORITY), back = entry(b, a, Links.PRIORITY);
        assertEquals(MapColours.PRIORITY_SECONDARY, forward.colour);
        assertEquals(MapColours.PRIORITY_MAIN, back.colour);
        assertEquals(MapColours.PRIORITY_SECONDARY, forward.lineColour);
        assertEquals(MapColours.PRIORITY_SECONDARY, back.lineColour);
    }

    @Test
    public void speedTakesTheSlowerOfTheTwoEnds() {
        MapNode a = node(1), b = node(2), c = node(3);
        LinkKinds.set(a, b, LinkType.ONE_WAY);
        LinkKinds.set(b, c, LinkType.TWO_WAY);
        speeds.put(a, new NodeSpeed(0));    // no limit
        speeds.put(b, new NodeSpeed(90));   // 3 km/h
        speeds.put(c, new NodeSpeed(10));   // 50 km/h
        Color crawl = SpeedRamp.colourOf(3);
        assertEquals(crawl, entry(a, b, Links.SPEED).colour);
        assertEquals(crawl, entry(a, b, Links.SPEED).lineColour);
        assertEquals("the order of the ends does not matter", crawl, entry(c, b, Links.SPEED).colour);
        speeds.put(b, new NodeSpeed(40));   // 12 km/h
        assertEquals(SpeedRamp.colourOf(12), entry(b, c, Links.SPEED).colour);
        // two free ends: the no-limit colour
        speeds.put(b, new NodeSpeed(0));
        assertEquals(SpeedRamp.NO_LIMIT, entry(a, b, Links.SPEED).colour);
    }

    @Test
    public void speedKeepsTheDirectionColourUntilBothEndsAreMeasured() {
        MapNode a = node(1), b = node(2);
        LinkKinds.set(a, b, LinkType.ONE_WAY);
        speeds.put(a, new NodeSpeed(90));
        assertEquals(colourConnectRegular, entry(a, b, Links.SPEED).colour);
    }

    @Test
    public void speedColoursAPairLineToo() {
        MapNode a = node(1), b = node(2);
        LinkKinds.set(a, b, LinkType.REVERSE_PLUS_ONE_WAY);
        speeds.put(a, new NodeSpeed(40));
        speeds.put(b, new NodeSpeed(0));
        assertEquals(SpeedRamp.colourOf(12), entry(a, b, Links.SPEED).lineColour);
        assertEquals(SpeedRamp.colourOf(12), entry(b, a, Links.SPEED).colour);
    }
}
