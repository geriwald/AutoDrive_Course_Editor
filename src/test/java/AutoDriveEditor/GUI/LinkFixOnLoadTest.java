package AutoDriveEditor.GUI;

import AutoDriveEditor.AutoDriveEditor;
import AutoDriveEditor.GUI.Checks.LinkFix;
import AutoDriveEditor.RoadNetwork.MapNode;
import AutoDriveEditor.RoadNetwork.RoadMap;
import AutoDriveEditor.XMLConfig.GameXML;
import org.junit.After;
import org.junit.Before;
import org.junit.Test;

import java.io.File;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;

import static org.junit.Assert.*;

/** Inconsistent links are fixed as soon as a config is loaded, in one undo step (checks spec, « Links fixed on load »). */
public class LinkFixOnLoadTest {

    private RoadMap savedMap;
    private boolean savedStale;

    @Before
    public void setUp() {
        SharedToolbar.get();
        savedMap = MapPanel.roadMap;
        savedStale = MapPanel.stale;
        TextPanel.showInTextArea("", true, false);
    }

    @After
    public void tearDown() {
        MapPanel.roadMap = savedMap;
        MapPanel.stale = savedStale;
        AutoDriveEditor.changeManager.clear();
    }

    // what the config loaders do: read the file, start a fresh history, unmodified, then fix the links
    private static List<MapNode> load(String fixture) throws Exception {
        File file = new File(LinkFixOnLoadTest.class.getResource("/config-fixtures/" + fixture + "/AutoDrive_config.xml").toURI());
        MapPanel.roadMap = GameXML.loadGameXMLFile(file);
        AutoDriveEditor.changeManager.clear();
        MapPanel.setStale(false);
        LinkFix.fixAfterLoad(RoadMap.networkNodesList);
        return RoadMap.networkNodesList;
    }

    @Test
    public void everyKindIsFixedOnLoadAndTheUserIsTold() throws Exception {
        List<MapNode> n = load("broken-links");
        MapNode n1 = n.get(0), n2 = n.get(1), n3 = n.get(2), n4 = n.get(3);
        assertEquals(Collections.singletonList(n2), n1.outgoing);
        assertEquals(Collections.singletonList(n4), n1.incoming);
        assertEquals(Collections.singletonList(n1), n2.incoming);
        assertEquals(Collections.singletonList(n2), n3.incoming);
        assertEquals(Collections.singletonList(n1), n4.outgoing);
        assertEquals("Fixed 3 inconsistent links on load: 1 linked to itself, 1 stored twice, 1 incoming entry without a link.",
                TextPanel.getMessage());
        assertTrue("the config is modified", MapPanel.isStale());
    }

    @Test
    public void theFixIsOneUndoStepThatRestoresTheFileAsRead() throws Exception {
        List<MapNode> n = load("broken-links");
        MapNode n1 = n.get(0), n2 = n.get(1), n3 = n.get(2), n4 = n.get(3);
        assertTrue(AutoDriveEditor.changeManager.canUndo());
        AutoDriveEditor.changeManager.undo();
        assertFalse("one step only", AutoDriveEditor.changeManager.canUndo());
        assertEquals(Arrays.asList(n1, n2, n2), n1.outgoing);
        assertEquals(Arrays.asList(n4, n1), n1.incoming);
        assertEquals(Arrays.asList(n1, n1), n2.incoming);
        assertEquals(Arrays.asList(n2, n4), n3.incoming);
        assertFalse("back to unmodified", MapPanel.isStale());
    }

    @Test
    public void aCleanConfigIsLeftAloneAndNothingIsPrinted() throws Exception {
        List<MapNode> n = load("clean-links");
        assertEquals(Collections.singletonList(n.get(1)), n.get(0).outgoing);
        assertEquals(Collections.singletonList(n.get(0)), n.get(2).outgoing);
        assertEquals("", TextPanel.getMessage());
        assertFalse(MapPanel.isStale());
        assertFalse(AutoDriveEditor.changeManager.canUndo());
    }
}
