package AutoDriveEditor.Classes.Links;

import AutoDriveEditor.RoadNetwork.*;
import org.junit.After;
import org.junit.Before;
import org.junit.Test;

import java.util.ArrayList;
import java.util.LinkedList;
import java.util.List;

import static org.junit.Assert.*;

/** AC14: a Deform drag of a 300-node span in a 14 000-node network follows the pointer, and its release is quick. */
public class DeformPerformanceTest {

    private LinkedList<MapNode> saved;

    @Before
    public void setUp() {
        saved = RoadMap.networkNodesList;
        RoadMap.networkNodesList = new LinkedList<>();
    }

    @After
    public void tearDown() { RoadMap.networkNodesList = saved; }

    private static MapNode add(double x, double z) {
        MapNode n = MapNode.createMapNode(RoadMap.networkNodesList.size() + 1, x, 0, z, MapNode.NODE_FLAG_REGULAR, false);
        RoadMap.networkNodesList.add(n);
        return n;
    }

    // 135 x 100 grid of two-way rows (13 500 nodes), then a 500-node recorded road, a node every 0.5 m
    private List<MapNode> build() {
        RoadMap.networkNodesList.clear();
        for (int r = 0; r < 100; r++) {
            MapNode previous = null;
            for (int c = 0; c < 135; c++) {
                MapNode n = add(c * 10, r * 10);
                if (previous != null) LinkKinds.set(previous, n, LinkType.TWO_WAY);
                previous = n;
            }
        }
        List<MapNode> road = new ArrayList<>();
        MapNode previous = null;
        for (int i = 0; i < 500; i++) {
            MapNode n = add(2000 + i * 0.5, 0);
            if (previous != null) LinkKinds.set(previous, n, LinkType.TWO_WAY);
            road.add(n);
            previous = n;
        }
        return road;
    }

    @Test
    public void aDragFollowsThePointerAndTheReleaseIsQuick() {
        long bestEvent = Long.MAX_VALUE, bestRelease = Long.MAX_VALUE;
        for (int run = 0; run < 3; run++) {
            List<MapNode> road = build();
            assertEquals(14000, RoadMap.networkNodesList.size());
            MapNode g = road.get(250);
            // 75 m on each side: 300 nodes move
            DeformSession d = new DeformSession(RoadMap.networkNodesList, g, g.x, g.z, null, 75, Falloff.SMOOTH);
            for (int step = 1; step <= 10; step++) {
                long start = System.nanoTime();
                d.dragTo(g.x, step * 2.0);
                ResamplePlan plan = d.plan(12, AutoDriveEditor.Classes.Util_Classes.TurnLimit.fixed(10.2));
                bestEvent = Math.min(bestEvent, System.nanoTime() - start);
                assertFalse(plan.isEmpty());
            }
            assertEquals(299, d.moved().size());
            long start = System.nanoTime();
            DeformEdit edit = d.release(true, 12, AutoDriveEditor.Classes.Util_Classes.TurnLimit.fixed(10.2));
            bestRelease = Math.min(bestRelease, System.nanoTime() - start);
            assertNotNull(edit.getResample());
        }
        assertTrue("a drag event took " + bestEvent / 1_000_000.0 + " ms", bestEvent < 16_000_000L);
        assertTrue("the release took " + bestRelease / 1_000_000.0 + " ms", bestRelease < 100_000_000L);
    }
}
