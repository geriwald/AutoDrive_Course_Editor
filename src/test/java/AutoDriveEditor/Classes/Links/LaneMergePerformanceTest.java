package AutoDriveEditor.Classes.Links;

import AutoDriveEditor.RoadNetwork.*;
import org.junit.After;
import org.junit.Before;
import org.junit.Test;

import java.util.ArrayList;
import java.util.LinkedList;
import java.util.List;

import static org.junit.Assert.*;

/** AC13 (spec 2026-12-01-merge-parallel-one-ways): two 500-node lanes in a 14 000-node network merge in under 300 ms. */
public class LaneMergePerformanceTest {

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

    // a 130 x 100 grid of two-way rows (13 000 nodes), then two winding opposite lanes 5 m apart beside it
    private List<MapNode> build() {
        RoadMap.networkNodesList.clear();
        for (int r = 0; r < 100; r++) {
            MapNode previous = null;
            for (int c = 0; c < 130; c++) {
                MapNode n = add(c * 10, r * 10);
                if (previous != null) LinkKinds.set(previous, n, LinkType.TWO_WAY);
                previous = n;
            }
        }
        List<MapNode> lanes = new ArrayList<>();
        MapNode previous = null;
        for (int i = 0; i < 500; i++) {
            MapNode n = add(2000 + i * 6, 40 * Math.sin(i / 15.0) + 2.5);
            if (previous != null) LinkKinds.set(previous, n, LinkType.ONE_WAY);
            lanes.add(n);
            previous = n;
        }
        previous = null;
        for (int i = 499; i >= 0; i--) {
            MapNode n = add(2000 + i * 6, 40 * Math.sin(i / 15.0) - 2.5);
            if (previous != null) LinkKinds.set(previous, n, LinkType.ONE_WAY);
            lanes.add(n);
            previous = n;
        }
        return lanes;
    }

    @Test
    public void twoLongLanesInALargeNetworkMergeQuickly() {
        long best = Long.MAX_VALUE;
        for (int run = 0; run < 3; run++) {
            List<MapNode> lanes = build();
            assertEquals(14000, RoadMap.networkNodesList.size());
            long start = System.nanoTime();
            LaneMergePlan plan = LaneMerger.plan(RoadMap.networkNodesList, lanes, 12, null, AutoDriveEditor.Classes.Util_Classes.TurnLimit.fixed(5));
            assertNull(plan.refusalKey);
            NetworkEdit edit = NetworkEdit.mergeLanes(RoadMap.networkNodesList, plan);
            best = Math.min(best, (System.nanoTime() - start) / 1_000_000);
            assertFalse(edit.isEmpty());
        }
        assertTrue("took " + best + " ms", best < 300);
    }
}
