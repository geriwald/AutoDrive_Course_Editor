package AutoDriveEditor.Tools.TestTrack;

import AutoDriveEditor.RoadNetwork.LinkKinds;
import AutoDriveEditor.RoadNetwork.LinkType;
import AutoDriveEditor.RoadNetwork.MapNode;
import AutoDriveEditor.RoadNetwork.RoadMap;
import AutoDriveEditor.XMLConfig.GameXML;
import org.junit.Before;
import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;
import org.w3c.dom.Document;
import org.w3c.dom.Element;

import javax.xml.parsers.DocumentBuilderFactory;
import java.io.File;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.*;

import static org.junit.Assert.*;

/** Appending the test network to a config: the existing waypoints untouched, ids after the last, and ADE's loader reads it back. */
public class ConfigAppenderTest {

    @Rule
    public TemporaryFolder tmp = new TemporaryFolder();

    // a small config as AutoDrive writes it: 4 waypoints (a two-way road 1-2-3 and a one-way 3 -> 4), one destination, flag 2 kept
    private static final String[][] LISTS = {
            {"id", "1,2,3,4"},
            {"x", "10.500,20.125,30.000,40.000"},
            {"y", "67.000,67.000,67.000,67.000"},
            {"z", "-5.000,-5.000,-5.250,-5.000"},
            {"out", "2;1,3;2,4;-1"},
            {"incoming", "2;1,3;2;3"},
            {"flags", "2,2,0,1"},
    };
    private static final String CONFIG = "﻿<?xml version=\"1.0\" encoding=\"utf-8\" standalone=\"no\"?>\n<AutoDrive>\n"
            + "    <version>3.0.1.4</version>\n    <MapName>Test_map</MapName>\n    <lookAheadTurning>5.000000</lookAheadTurning>\n"
            + "    <waypoints>\n" + lists() + "    </waypoints>\n"
            + "    <mapmarker>\n        <mm1>\n            <id>4</id>\n            <name>Farm</name>\n            <group>All</group>\n        </mm1>\n    </mapmarker>\n"
            + "</AutoDrive>\n";

    private static String lists() {
        StringBuilder sb = new StringBuilder();
        for (String[] l : LISTS) sb.append("        <").append(l[0]).append('>').append(l[1]).append("</").append(l[0]).append(">\n");
        return sb.toString();
    }

    private File config;

    @Before
    public void setUp() throws Exception {
        AutoDriveEditor.GUI.TestEditor.setUp();
        config = tmp.newFile("AutoDrive_config.xml");
        Files.write(config.toPath(), CONFIG.getBytes(StandardCharsets.UTF_8));
    }

    private static List<MapNode> threeNewNodes(int first) {
        MapNode a = new MapNode(first, 100, 67, 100, 0, false);
        MapNode b = new MapNode(first + 1, 110.25, 67, 100, 0, false);
        MapNode c = new MapNode(first + 2, 120, 67, 101.5, 0, false);
        LinkKinds.set(a, b, LinkType.ONE_WAY);
        LinkKinds.set(b, c, LinkType.TWO_WAY);
        a.createMapMarker("TT A", "Test track");
        c.createMapMarker("TT C", "Test track");
        return Arrays.asList(a, b, c);
    }

    private static Element waypoints(File f) throws Exception {
        Document doc = DocumentBuilderFactory.newInstance().newDocumentBuilder().parse(f);
        return (Element) doc.getElementsByTagName("waypoints").item(0);
    }

    private static String list(Element waypoints, String name) {
        return waypoints.getElementsByTagName(name).item(0).getTextContent();
    }

    @Test
    public void existingWaypointListsAreKeptByteForByteAndTheNewOnesFollow() throws Exception {
        File out = tmp.newFile("out.xml");
        ConfigAppender.append(config, out, threeNewNodes(5));
        Element w = waypoints(out);
        Map<String, String> tails = new LinkedHashMap<>();
        tails.put("id", ",5,6,7");
        tails.put("x", ",100.000,110.250,120.000");
        tails.put("y", ",67.000,67.000,67.000");
        tails.put("z", ",100.000,100.000,101.500");
        tails.put("out", ";6;7;6");
        tails.put("incoming", ";-1;5,7;6");
        tails.put("flags", ",0,0,0");
        for (String[] l : LISTS) assertEquals(l[0], l[1] + tails.get(l[0]), list(w, l[0]));
    }

    @Test
    public void theOtherElementsAndTheExistingDestinationStay() throws Exception {
        File out = tmp.newFile("out.xml");
        ConfigAppender.append(config, out, threeNewNodes(5));
        String text = new String(Files.readAllBytes(out.toPath()), StandardCharsets.UTF_8);
        assertTrue(text.contains("<version>3.0.1.4</version>"));
        assertTrue(text.contains("<lookAheadTurning>5.000000</lookAheadTurning>"));
        assertTrue(text.contains("<mm1>\n            <id>4</id>\n            <name>Farm</name>\n            <group>All</group>\n        </mm1>"));
        assertTrue(text.contains("<mm2><id>5</id><name>TT A</name><group>Test track</group></mm2>"));
        assertTrue(text.contains("<mm3><id>7</id><name>TT C</name><group>Test track</group></mm3>"));
    }

    @Test
    public void aConfigWithoutDestinationsGetsAMapmarkerElement() throws Exception {
        String bare = CONFIG.replaceAll("(?s)    <mapmarker>.*</mapmarker>\n", "");
        Files.write(config.toPath(), bare.getBytes(StandardCharsets.UTF_8));
        File out = tmp.newFile("out.xml");
        ConfigAppender.append(config, out, threeNewNodes(5));
        String text = new String(Files.readAllBytes(out.toPath()), StandardCharsets.UTF_8);
        assertTrue(text.contains("<mapmarker><mm1><id>5</id><name>TT A</name>"));
    }

    @Test
    public void adesLoaderReadsTheResultBack() throws Exception {
        File out = tmp.newFile("out.xml");
        ConfigAppender.append(config, out, threeNewNodes(5));
        assertNotNull(GameXML.loadGameXMLFile(out));
        List<MapNode> loaded = new ArrayList<>(RoadMap.networkNodesList);
        assertEquals(7, loaded.size());
        MapNode a = loaded.get(4), b = loaded.get(5), c = loaded.get(6);
        assertEquals(LinkType.ONE_WAY, LinkKinds.kindOf(a, b));
        assertEquals(LinkType.TWO_WAY, LinkKinds.kindOf(b, c));
        assertEquals("TT A", a.getMarkerName());
        assertEquals("Test track", c.getMarkerGroup());
        assertEquals("Farm", loaded.get(3).getMarkerName());
        // the existing nodes as they were, flag 2 included
        assertEquals(2, loaded.get(0).flag);
        assertEquals(LinkType.TWO_WAY, LinkKinds.kindOf(loaded.get(0), loaded.get(1)));
        assertEquals(LinkType.ONE_WAY, LinkKinds.kindOf(loaded.get(2), loaded.get(3)));
        assertEquals(20.125, loaded.get(1).x, 1e-9);
    }

    @Test
    public void theWholeTestTrackRoundTripsThroughAdesLoader() throws Exception {
        TestTrackLayout layout = TestTrackBuilder.layout();
        List<MapNode> added = new ArrayList<>(TestTrackBuilder.build(layout, new Placement(layout.bounds, 500, 500, false, false), 67));
        for (MapNode n : added) n.id += 4;
        File out = tmp.newFile("out.xml");
        ConfigAppender.append(config, out, added);
        assertNotNull(GameXML.loadGameXMLFile(out));
        List<MapNode> loaded = new ArrayList<>(RoadMap.networkNodesList);
        assertEquals(4 + added.size(), loaded.size());
        int markers = 0;
        for (MapNode n : loaded) if (n.hasMapMarker()) markers++;
        assertEquals(1 + 33, markers);
        for (int i = 0; i < added.size(); i++) {
            MapNode was = added.get(i), now = loaded.get(4 + i);
            assertEquals(was.x, now.x, 1e-3);
            assertEquals(was.z, now.z, 1e-3);
            assertEquals(was.getMarkerName(), now.getMarkerName());
            assertEquals(was.outgoing.size(), now.outgoing.size());
            assertEquals(was.incoming.size(), now.incoming.size());
            for (MapNode o : was.outgoing) assertEquals(LinkKinds.kindOf(was, o), LinkKinds.kindOf(now, loaded.get(o.id - 1)));
        }
    }

    @Test
    public void inTheGamesOwnFormatOnlyTheEditedEntriesGetTheNewLinks() throws Exception {
        // as the game saves it: BOM, pretty printed, destination ids as floats
        String game = CONFIG.replace("<id>4</id>", "<id>4.000000</id>");
        assertTrue(game.startsWith("\uFEFF"));
        Files.write(config.toPath(), game.getBytes(StandardCharsets.UTF_8));
        assertNotNull(GameXML.loadGameXMLFile(config));
        List<MapNode> existing = new ArrayList<>(RoadMap.networkNodesList);
        MapNode n1 = existing.get(0), n4 = existing.get(3);
        MapNode a = new MapNode(5, 100, 67, 100, 0, false), b = new MapNode(6, 110, 67, 100, 0, false);
        LinkKinds.set(n4, a, LinkType.ONE_WAY);
        LinkKinds.set(a, b, LinkType.TWO_WAY);
        LinkKinds.set(b, n1, LinkType.ONE_WAY);
        File out = tmp.newFile("out.xml");
        ConfigAppender.append(config, out, Arrays.asList(a, b), new HashSet<>(Arrays.asList(n1, n4)));
        Element w = waypoints(out);
        assertEquals("2;1,3;2,4;5" + ";6;5,1", list(w, "out"));
        assertEquals("2,6;1,3;2;3" + ";4,6;5", list(w, "incoming"));
        assertEquals("1,2,3,4,5,6", list(w, "id"));
        String text = new String(Files.readAllBytes(out.toPath()), StandardCharsets.UTF_8);
        assertTrue(text.contains("<id>4.000000</id>"));
        // everything outside the waypoint lists as it was, the BOM aside
        String original = game.substring(1);
        assertEquals(original.substring(0, original.indexOf("<waypoints>")), text.substring(0, text.indexOf("<waypoints>")));
        assertEquals(original.substring(original.indexOf("</waypoints>")), text.substring(text.indexOf("</waypoints>")));
        assertNotNull(GameXML.loadGameXMLFile(out));
        List<MapNode> loaded = new ArrayList<>(RoadMap.networkNodesList);
        assertEquals(LinkType.ONE_WAY, LinkKinds.kindOf(loaded.get(3), loaded.get(4)));
        assertEquals(LinkType.ONE_WAY, LinkKinds.kindOf(loaded.get(5), loaded.get(0)));
        assertEquals(LinkType.TWO_WAY, LinkKinds.kindOf(loaded.get(0), loaded.get(1)));
        assertEquals("Farm", loaded.get(3).getMarkerName());
    }

    @Test(expected = IllegalArgumentException.class)
    public void aLinkToAnExistingNodeNotListedAsEditedIsRefused() throws Exception {
        assertNotNull(GameXML.loadGameXMLFile(config));
        List<MapNode> existing = new ArrayList<>(RoadMap.networkNodesList);
        MapNode a = new MapNode(5, 100, 67, 100, 0, false);
        LinkKinds.set(existing.get(3), a, LinkType.ONE_WAY);
        ConfigAppender.append(config, tmp.newFile("out.xml"), Collections.singletonList(a), new HashSet<>(Collections.singletonList(existing.get(0))));
    }

    @Test(expected = IllegalArgumentException.class)
    public void newIdsMustFollowTheExistingOnes() throws Exception {
        ConfigAppender.append(config, tmp.newFile("out.xml"), threeNewNodes(6));
    }

    @Test(expected = IllegalArgumentException.class)
    public void aNewNodeMayNotLinkIntoTheExistingNetwork() throws Exception {
        List<MapNode> nodes = threeNewNodes(5);
        LinkKinds.set(nodes.get(0), new MapNode(2, 0, 0, 0, 0, false), LinkType.ONE_WAY);
        ConfigAppender.append(config, tmp.newFile("out.xml"), nodes);
    }

    @Test(expected = IllegalArgumentException.class)
    public void theInputIsNeverOverwritten() throws Exception {
        ConfigAppender.append(config, config, threeNewNodes(5));
    }
}
