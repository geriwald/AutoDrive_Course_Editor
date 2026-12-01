package AutoDriveEditor.GUI.Checks;

import AutoDriveEditor.Locale.LocaleManager;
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
    public void theFixCountsLinksOfEachKindNotEntries() {
        MapNode a = new MapNode(1, 0, 50, 0, 0, false), b = new MapNode(2, 10, 50, 0, 0, false), c = new MapNode(3, 20, 50, 0, 0, false);
        // a -> b stored twice on both ends, b -> c twice on b only: two links stored twice
        a.outgoing.addAll(Arrays.asList(b, b));
        b.incoming.addAll(Arrays.asList(a, a));
        b.outgoing.addAll(Arrays.asList(c, c));
        c.incoming.add(b);
        LinkFix fix = new LinkFix(Arrays.asList(a, b, c));
        assertEquals(0, fix.selfLinks());
        assertEquals(2, fix.repeatedLinks());
        assertEquals(0, fix.orphanEntries());
    }

    @Test
    public void theLoadMessageCountsEachKindAndLeavesOutTheEmptyOnes() {
        LocaleManager.setLocale();
        assertEquals("Fixed 3 inconsistent links on load: 1 linked to itself, 2 stored twice.", LinkFix.loadMessage(1, 2, 0));
        assertEquals("Fixed 1 inconsistent link on load: 1 incoming entry without a link.", LinkFix.loadMessage(0, 0, 1));
        assertEquals("Fixed 2 inconsistent links on load: 2 incoming entries without a link.", LinkFix.loadMessage(0, 0, 2));
    }

    @Test
    public void aCleanNetworkNeedsNoFix() {
        MapNode a = new MapNode(1, 0, 50, 0, 0, false), b = new MapNode(2, 10, 50, 0, 0, false);
        a.outgoing.add(b);
        b.incoming.add(a);
        assertTrue(new LinkFix(Arrays.asList(a, b)).isEmpty());
    }
}
