package AutoDriveEditor.GUI.Checks;

import AutoDriveEditor.RoadNetwork.MapNode;
import org.junit.Test;

import java.util.Arrays;
import java.util.Collections;

import static org.junit.Assert.*;

public class LinkFixTest {

    @Test
    public void theFixDropsSelfLinksDuplicatesAndOrphanEntriesAndCanBeReverted() {
        MapNode a = new MapNode(1, 0, 50, 0, 0, false), b = new MapNode(2, 10, 50, 0, 0, false), c = new MapNode(3, 20, 50, 0, 0, false);
        a.outgoing.addAll(Arrays.asList(b, a, b));
        b.incoming.add(a);
        b.incoming.add(c);        // c does not drive to b
        c.outgoing.add(a);        // a reverse link: kept
        LinkFix fix = new LinkFix(Arrays.asList(a, b, c));
        assertEquals(Arrays.asList(a, b), fix.getChangedNodes());
        fix.apply();
        assertEquals(Collections.singletonList(b), a.outgoing);
        assertEquals(Collections.singletonList(a), b.incoming);
        assertEquals(Collections.singletonList(a), c.outgoing);
        fix.revert();
        assertEquals(Arrays.asList(b, a, b), a.outgoing);
        assertEquals(Arrays.asList(a, c), b.incoming);
    }

    @Test
    public void aCleanNetworkNeedsNoFix() {
        MapNode a = new MapNode(1, 0, 50, 0, 0, false), b = new MapNode(2, 10, 50, 0, 0, false);
        a.outgoing.add(b);
        b.incoming.add(a);
        assertTrue(new LinkFix(Arrays.asList(a, b)).isEmpty());
    }
}
