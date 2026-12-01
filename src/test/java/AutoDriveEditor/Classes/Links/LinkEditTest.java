package AutoDriveEditor.Classes.Links;

import AutoDriveEditor.RoadNetwork.LinkKinds;
import AutoDriveEditor.RoadNetwork.LinkType;
import AutoDriveEditor.RoadNetwork.MapNode;
import AutoDriveEditor.RoadNetwork.RoadMap;
import org.junit.Before;
import org.junit.Test;

import java.util.Arrays;
import java.util.LinkedList;

import static org.junit.Assert.*;

/** One undo step for any mix of new nodes and changed links. */
public class LinkEditTest {

    private MapNode a, b;

    @Before
    public void setUp() {
        // already stale, so setStale() needs no editor window
        AutoDriveEditor.GUI.MapPanel.stale = true;
        a = new MapNode(1, 0, 0, 0, MapNode.NODE_FLAG_REGULAR, false);
        b = new MapNode(2, 10, 0, 0, MapNode.NODE_FLAG_REGULAR, false);
        RoadMap.networkNodesList = new LinkedList<>(Arrays.asList(a, b));
        LinkKinds.set(a, b, LinkType.TWO_WAY);
    }

    @Test
    public void undoRemovesTheNewNodesAndPutsTheOldLinksBackRedoDoesItAgain() {
        LinkEdit.Builder edit = new LinkEdit.Builder();
        edit.touch(a);
        edit.touch(b);
        LinkKinds.set(a, b, LinkType.REVERSE);
        MapNode n = edit.newNode(20, 1, 0, MapNode.NODE_FLAG_SUBPRIO);
        edit.touch(n);
        LinkKinds.set(b, n, LinkType.ONE_WAY);
        LinkEdit done = edit.finish();

        assertEquals(3, RoadMap.networkNodesList.size());
        assertEquals(3, n.id);

        done.undo();
        assertEquals(Arrays.asList(a, b), RoadMap.networkNodesList);
        assertEquals(LinkType.TWO_WAY, LinkKinds.kindOf(a, b));
        assertFalse(b.outgoing.contains(n));

        done.redo();
        assertEquals(Arrays.asList(a, b, n), RoadMap.networkNodesList);
        assertEquals(3, n.id);
        assertEquals(LinkType.REVERSE, LinkKinds.kindOf(a, b));
        assertEquals(LinkType.ONE_WAY, LinkKinds.kindOf(b, n));
    }

    @Test
    public void aLinkOnlyEditLeavesTheSelectionAloneANodeEditSelectsOnUndo() {
        LinkEdit.Builder links = new LinkEdit.Builder();
        links.touch(a);
        assertFalse(links.finish().selectsAffectedNodes());
        LinkEdit.Builder nodes = new LinkEdit.Builder();
        nodes.newNode(5, 0, 5, MapNode.NODE_FLAG_REGULAR);
        assertTrue(nodes.finish().selectsAffectedNodes());
    }
}
