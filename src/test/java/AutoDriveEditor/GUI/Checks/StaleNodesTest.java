package AutoDriveEditor.GUI.Checks;

import AutoDriveEditor.RoadNetwork.MapNode;
import org.junit.Test;

import java.util.Arrays;
import java.util.Collections;

import static org.junit.Assert.*;

public class StaleNodesTest {

    private final MapNode a = new MapNode(1, 0, 50, 0, 0, false), b = new MapNode(2, 10, 50, 0, 0, false),
            c = new MapNode(3, 20, 50, 0, 0, false), far = new MapNode(4, 500, 50, 0, 0, false);

    private final java.util.List<MapNode> network = Arrays.asList(a, b, c, far);

    {
        a.outgoing.add(b);
        b.incoming.add(a);
        c.outgoing.add(b);   // c links to b, b does not list it: still connected
    }

    @Test
    public void nothingIsStaleAtFirst() {
        StaleNodes s = new StaleNodes();
        assertFalse(s.isStale(a));
    }

    @Test
    public void theChangedNodesAndTheNodesLinkedToThemGoStale() {
        StaleNodes s = new StaleNodes();
        s.changed(Collections.singletonList(b), Collections.emptyList(), network);
        assertTrue(s.isStale(b));
        assertTrue(s.isStale(a));
        assertTrue(s.isStale(c));
        assertFalse(s.isStale(far));
    }

    @Test
    public void neighbourNodesReportedByTheChangeGoStaleToo() {
        StaleNodes s = new StaleNodes();
        s.changed(Collections.emptyList(), Collections.singletonList(far), network);
        assertTrue(s.isStale(far));
        assertFalse(s.isStale(a));
    }

    @Test
    public void aChangeThatReportsNoNodeMakesEverythingStale() {
        StaleNodes s = new StaleNodes();
        s.changed(Collections.emptyList(), Collections.emptyList(), network);
        assertTrue(s.isStale(far));
    }

    @Test
    public void staleWithoutAnyReportedChangeMeansEverything() {
        StaleNodes s = new StaleNodes();
        s.staleWithoutChange();
        assertTrue(s.isStale(a));
        StaleNodes t = new StaleNodes();
        t.changed(Collections.singletonList(far), Collections.emptyList(), network);
        t.staleWithoutChange();       // the change is known: stays partial
        assertFalse(t.isStale(a));
    }

    @Test
    public void changesAddUpUntilTheChecksAreFreshAgain() {
        StaleNodes s = new StaleNodes();
        s.changed(Collections.singletonList(a), Collections.emptyList(), network);
        s.changed(Collections.singletonList(far), Collections.emptyList(), network);
        assertTrue(s.isStale(a));
        assertTrue(s.isStale(far));
        s.clear();
        assertFalse(s.isStale(a));
        assertFalse(s.isStale(far));
    }

    @Test
    public void nodesLinkedBeforeTheChangeGoStaleToo() {
        // a - b - c, then b is deleted with its links
        MapNode x = new MapNode(1, 0, 50, 0, 0, false), y = new MapNode(2, 10, 50, 0, 0, false), z = new MapNode(3, 20, 50, 0, 0, false);
        x.outgoing.add(y); y.incoming.add(x);
        y.outgoing.add(z); z.incoming.add(y);
        StaleNodes s = new StaleNodes();
        s.setBaseline(StaleNodes.linksOf(NetworkSnapshot.of(Arrays.asList(x, y, z))));
        x.outgoing.clear();
        z.incoming.clear();
        y.incoming.clear();
        y.outgoing.clear();
        s.changed(Collections.singletonList(y), Collections.emptyList(), Arrays.asList(x, z));
        assertTrue(s.isStale(y));
        assertTrue(s.isStale(x));
        assertTrue(s.isStale(z));
    }
}
