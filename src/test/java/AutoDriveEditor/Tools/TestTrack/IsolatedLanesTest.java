package AutoDriveEditor.Tools.TestTrack;

import AutoDriveEditor.Classes.Manoeuvres.AutoDriveRouteRules;
import AutoDriveEditor.RoadNetwork.LinkKinds;
import AutoDriveEditor.RoadNetwork.LinkType;
import AutoDriveEditor.RoadNetwork.MapNode;
import AutoDriveEditor.RoadNetwork.RoadMap;
import AutoDriveEditor.XMLConfig.GameXML;
import AutoDriveEditor.Tools.TestTrack.TestCourses.Course;
import org.junit.Before;
import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;
import org.w3c.dom.Document;
import org.w3c.dom.Element;

import javax.xml.parsers.DocumentBuilderFactory;
import java.awt.geom.Point2D;
import java.awt.geom.Rectangle2D;
import java.io.File;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.*;

import static org.junit.Assert.*;

/** Lanes with no roads: placed clear of the network, of each other and of the kept-out areas, one-way start to end, appended untouched. */
public class IsolatedLanesTest {

    @Rule
    public TemporaryFolder tmp = new TemporaryFolder();

    private static final double Y = 67;
    // an area of 700 x 800 m with a road crossing it and a kept-out parking row
    private static final Rectangle2D BOUNDS = new Rectangle2D.Double(0, -800, 700, 800);
    private static final Rectangle2D KEEP_OUT = new Rectangle2D.Double(100, -435, 300, 30);

    // the existing network: a two-way road along z = -300 from x 0 to 700, a node every 10 m; one lone node
    private static List<MapNode> road() {
        List<MapNode> out = new ArrayList<>();
        MapNode prev = null;
        for (int i = 0; i <= 70; i++) {
            MapNode n = new MapNode(out.size() + 1, i * 10, Y, -300, 0, false);
            if (prev != null) LinkKinds.set(prev, n, LinkType.TWO_WAY);
            out.add(n);
            prev = n;
        }
        out.add(new MapNode(out.size() + 1, 650, Y, -50, 0, false));
        return out;
    }

    @Before
    public void setUp() {
        AutoDriveEditor.GUI.TestEditor.setUp();
    }

    private static List<IsolatedLanes.Lane> placed() {
        return IsolatedLanes.place(TestCourses.turnAngles(), BOUNDS, IsolatedLanes.obstacles(road()), Collections.singletonList(KEEP_OUT),
                IsolatedLanes.CLEARANCE, IsolatedLanes.MARGIN);
    }

    @Test
    public void everyLaneIsPlacedWithinTheBoundsAndItsMargin() {
        List<IsolatedLanes.Lane> lanes = placed();
        assertEquals(TestCourses.turnAngles().size(), lanes.size());
        for (IsolatedLanes.Lane l : lanes) {
            for (Point2D p : l.world) {
                assertTrue(l.course.name + " x " + p.getX(), p.getX() >= BOUNDS.getMinX() + IsolatedLanes.MARGIN - 1e-6 && p.getX() <= BOUNDS.getMaxX() - IsolatedLanes.MARGIN + 1e-6);
                assertTrue(l.course.name + " z " + p.getY(), p.getY() >= BOUNDS.getMinY() + IsolatedLanes.MARGIN - 1e-6 && p.getY() <= BOUNDS.getMaxY() - IsolatedLanes.MARGIN + 1e-6);
            }
        }
    }

    @Test
    public void lanesKeepTheirShapeTurnedOnlyByTheMapFrame() {
        for (IsolatedLanes.Lane l : placed()) {
            List<Point2D> local = l.course.nodes();
            assertEquals(local.size(), l.world.size());
            Point2D o = l.world.get(0);
            for (int i = 0; i < local.size(); i++) {
                // local north is world -z
                assertEquals(local.get(i).getX(), l.world.get(i).getX() - o.getX(), 1e-9);
                assertEquals(local.get(i).getY(), -(l.world.get(i).getY() - o.getY()), 1e-9);
            }
        }
    }

    @Test
    public void everyLaneStaysClearOfTheNetworkTheOtherLanesAndTheKeptOutArea() {
        List<MapNode> network = road();
        List<IsolatedLanes.Lane> lanes = placed();
        for (IsolatedLanes.Lane l : lanes) {
            for (int i = 0; i + 1 < l.world.size(); i++) {
                Point2D a = l.world.get(i), b = l.world.get(i + 1);
                for (MapNode n : network) {
                    double d = java.awt.geom.Line2D.ptSegDist(a.getX(), a.getY(), b.getX(), b.getY(), n.x, n.z);
                    assertTrue(l.course.name + " to node " + n.id + ": " + d, d >= IsolatedLanes.CLEARANCE - 1e-6);
                    for (MapNode m : n.outgoing) {
                        double e = TurnAngleCoursesTest.segmentDistance(a, b, new Point2D.Double(n.x, n.z), new Point2D.Double(m.x, m.z));
                        assertTrue(l.course.name + " to link " + n.id + "-" + m.id + ": " + e, e >= IsolatedLanes.CLEARANCE - 1e-6);
                    }
                }
                assertFalse(l.course.name + " in the kept-out area", KEEP_OUT.intersectsLine(a.getX(), a.getY(), b.getX(), b.getY()));
                for (IsolatedLanes.Lane o : lanes) {
                    if (o == l) continue;
                    for (int j = 0; j + 1 < o.world.size(); j++) {
                        double d = TurnAngleCoursesTest.segmentDistance(a, b, o.world.get(j), o.world.get(j + 1));
                        assertTrue(l.course.name + " to " + o.course.name + ": " + d, d >= IsolatedLanes.CLEARANCE - 1e-6);
                    }
                }
            }
        }
    }

    @Test
    public void aLaneThatFitsNowhereIsAnError() {
        try {
            IsolatedLanes.place(TestCourses.turnAngles(), new Rectangle2D.Double(0, 0, 100, 100), Collections.emptyList(), Collections.emptyList(),
                    IsolatedLanes.CLEARANCE, IsolatedLanes.MARGIN);
            fail();
        } catch (IllegalStateException expected) {
            assertTrue(expected.getMessage().contains("A180 R20 dense"));
        }
    }

    @Test
    public void eachLaneIsOneOneWayChainFromItsStartToItsEndAndAutoDriveDrivesAllOfIt() {
        List<IsolatedLanes.Lane> lanes = placed();
        List<MapNode> nodes = IsolatedLanes.build(lanes, Y, 101);
        int id = 101, k = 0;
        Map<String, MapNode> markers = new HashMap<>();
        for (MapNode n : nodes) {
            assertEquals(id++, n.id);
            assertEquals(MapNode.NODE_FLAG_REGULAR, n.flag);
            assertEquals(Y, n.y, 1e-9);
            if (n.hasMapMarker()) {
                assertEquals(TestCourses.GROUP, n.getMarkerGroup());
                assertNull(markers.put(n.getMarkerName(), n));
            }
        }
        assertEquals(2 * lanes.size(), markers.size());
        for (IsolatedLanes.Lane l : lanes) {
            MapNode start = markers.get(l.course.startMarker()), end = markers.get(l.course.endMarker());
            assertTrue(start.incoming.isEmpty());
            assertTrue(end.outgoing.isEmpty());
            List<MapNode> chain = new ArrayList<>();
            for (MapNode n = start; ; n = n.outgoing.get(0)) {
                chain.add(n);
                if (n == end) break;
                assertEquals(1, n.outgoing.size());
                assertEquals(LinkType.ONE_WAY, LinkKinds.kindOf(n, n.outgoing.get(0)));
            }
            assertEquals(l.world.size(), chain.size());
            for (int i = 0; i < chain.size(); i++) assertEquals(l.world.get(i).getX(), chain.get(i).x, 1e-3);
            assertEquals(chain, AutoDriveRouteRules.route(start, end));
            k += chain.size();
        }
        assertEquals(nodes.size(), k);
    }

    // --- the whole run on a config file

    private static final String[][] LISTS = {
            {"id", "1,2,3"},
            {"x", "10.500,20.125,30.000"},
            {"y", "67.000,67.000,67.000"},
            {"z", "-5.000,-5.000,-5.250"},
            {"out", "2;1,3;2"},
            {"incoming", "2;1,3;2"},
            {"flags", "2,0,0"},
    };
    private static final String CONFIG = "﻿<?xml version=\"1.0\" encoding=\"utf-8\" standalone=\"no\"?>\n<AutoDrive>\n"
            + "    <version>3.0.1.4</version>\n    <MapName>Test_map</MapName>\n"
            + "    <waypoints>\n" + lists() + "    </waypoints>\n"
            + "    <mapmarker>\n        <mm1>\n            <id>3.000000</id>\n            <name>TT Hub</name>\n            <group>All</group>\n        </mm1>\n    </mapmarker>\n"
            + "</AutoDrive>\n";

    private static String lists() {
        StringBuilder sb = new StringBuilder();
        for (String[] l : LISTS) sb.append("        <").append(l[0]).append('>').append(l[1]).append("</").append(l[0]).append(">\n");
        return sb.toString();
    }

    @Test
    public void theConfigKeepsItsDataAndGetsTheLanesAfterIt() throws Exception {
        File config = tmp.newFile("AutoDrive_config.xml");
        Files.write(config.toPath(), CONFIG.getBytes(StandardCharsets.UTF_8));
        File out = new File(tmp.getRoot(), "out/generated.xml");
        IsolatedLanes.Result r = IsolatedLanes.generate(config, out, TestCourses.turnAngles(), new Rectangle2D.Double(0, 0, 700, 800),
                Collections.emptyList(), IsolatedLanes.CLEARANCE, IsolatedLanes.MARGIN, null);
        assertEquals(3, r.existing.size());
        assertEquals(67, r.y, 1e-9);
        assertEquals(4, r.added.get(0).id);

        Document doc = DocumentBuilderFactory.newInstance().newDocumentBuilder().parse(out);
        Element w = (Element) doc.getElementsByTagName("waypoints").item(0);
        for (String[] l : LISTS) {
            String now = w.getElementsByTagName(l[0]).item(0).getTextContent();
            String sep = l[0].equals("out") || l[0].equals("incoming") ? ";" : ",";
            assertTrue(l[0] + " kept as it was", now.startsWith(l[1] + sep));
        }
        String text = new String(Files.readAllBytes(out.toPath()), StandardCharsets.UTF_8);
        assertTrue(text.contains("<mm1>\n            <id>3.000000</id>\n            <name>TT Hub</name>\n            <group>All</group>\n        </mm1>"));
        assertTrue(text.contains("<mm2><id>4</id><name>TT A180 R20 dense start</name><group>Test track</group></mm2>"));

        assertNotNull(GameXML.loadGameXMLFile(out));
        List<MapNode> loaded = new ArrayList<>(RoadMap.networkNodesList);
        assertEquals(3 + r.added.size(), loaded.size());
        int markers = 0;
        for (MapNode n : loaded) if (n.hasMapMarker()) markers++;
        assertEquals(1 + 2 * TestCourses.turnAngles().size(), markers);
        assertEquals(2, loaded.get(0).flag);
    }
}
