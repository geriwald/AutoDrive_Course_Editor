package AutoDriveEditor.Classes.Links;

import AutoDriveEditor.RoadNetwork.*;
import org.junit.After;
import org.junit.Before;
import org.junit.Test;

import java.util.ArrayList;
import java.util.LinkedList;
import java.util.List;

import static org.junit.Assert.*;

/** AC15: plan plus Apply of a 500-node path in a 14 000-node network stays well under a frame budget. */
public class ResamplePerformanceTest {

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

    // 135 x 100 grid of two-way rows (13 500 nodes), then a 500-node winding one-way road beside it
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
        List<MapNode> path = new ArrayList<>();
        MapNode previous = null;
        for (int i = 0; i < 500; i++) {
            MapNode n = add(2000 + i * 6, 40 * Math.sin(i / 15.0));
            if (previous != null) LinkKinds.set(previous, n, LinkType.ONE_WAY);
            path.add(n);
            previous = n;
        }
        return path;
    }

    @Test
    public void aLongPathInALargeNetworkIsResampledQuickly() {
        long best = Long.MAX_VALUE;
        for (int run = 0; run < 3; run++) {
            List<MapNode> path = build();
            assertEquals(14000, RoadMap.networkNodesList.size());
            long start = System.nanoTime();
            ResamplePlan plan = PathResampler.plan(RoadMap.networkNodesList, path, 12, null);
            NetworkEdit edit = NetworkEdit.resample(RoadMap.networkNodesList, plan);
            best = Math.min(best, (System.nanoTime() - start) / 1_000_000);
            assertFalse(edit.isEmpty());
            assertEquals(498, edit.getRemovedNodes().size());
        }
        assertTrue("took " + best + " ms", best < 200);
    }
}
