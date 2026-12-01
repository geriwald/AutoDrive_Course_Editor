package AutoDriveEditor.GUI.Checks;

import AutoDriveEditor.Classes.Util_Classes.AsyncLoader;
import AutoDriveEditor.GUI.MapPanel;
import AutoDriveEditor.RoadNetwork.RoadMap;

import javax.swing.SwingUtilities;
import javax.swing.Timer;
import java.util.*;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.function.Consumer;
import java.util.function.ToDoubleBiFunction;

import static AutoDriveEditor.AutoDriveEditor.changeManager;
import static AutoDriveEditor.Classes.Util_Classes.LoggerUtils.LOG;
import static AutoDriveEditor.GUI.MapImage.*;
import static AutoDriveEditor.GUI.MapPanel.mapScale;
import static AutoDriveEditor.GUI.MapPanel.roadMap;
import static AutoDriveEditor.XMLConfig.EditorXML.overlapScanDistance;

/**
 * Runs the checks on their own: a timer polls a fingerprint of what they read, and once it has
 * changed and stayed still for {@link #DEBOUNCE_MS}, the nodes are copied on the EDT and the
 * checks run on a worker. A newer run makes an older one stale, so it is never shown.
 */
public final class ChecksRunner {

    public enum Check { HEIGHTMAP, SCALE, HEIGHTS, ISOLATED, DEAD_ENDS, ISLANDS, UNREACHABLE, LINKS, OVERLAPS, LONG_SEGMENTS, SLOW_TURNS, MEDIUM_TURNS, REVERSE_LINKS, BOUNDS }

    /** AutoDrive drives straight from node to node: longer links cut corners. */
    public static final double LONG_SEGMENT_METRES = 30;

    static final int POLL_MS = 250;
    static final int DEBOUNCE_MS = 500;

    private static final ExecutorService WORKER = Executors.newSingleThreadExecutor(r -> {
        Thread t = new Thread(r, "network-checks");
        t.setDaemon(true);
        return t;
    });

    // read by the map renderer and the hover box; replaced whole by each report
    private static volatile Map<AutoDriveEditor.RoadNetwork.MapNode, NodeFindings> latestFindings = Collections.emptyMap();

    // true while the network differs from the one the shown findings describe
    private static volatile boolean stale;

    // which badges are out of date while stale
    private static final StaleNodes staleNodes = new StaleNodes();

    /** @return true while the shown findings describe an older state of the network */
    public static boolean isStale() { return stale; }

    /** @return true when this node's badge may be out of date: it or a node linked to it changed since the last checks */
    public static boolean isStale(AutoDriveEditor.RoadNetwork.MapNode node) {
        return stale && staleNodes.isStale(node);
    }

    // the speed view's figures, from the same background pass
    private static volatile Map<AutoDriveEditor.RoadNetwork.MapNode, NodeSpeed> latestSpeeds = Collections.emptyMap();

    /** AutoDrive's corner speed at this node from the latest pass, or null for a node it has not seen yet. */
    public static NodeSpeed speedOf(AutoDriveEditor.RoadNetwork.MapNode node) {
        return latestSpeeds.get(node);
    }

    /** What the latest checks found on this node, or null. */
    public static NodeFindings findingsOf(AutoDriveEditor.RoadNetwork.MapNode node) {
        return latestFindings.get(node);
    }

    private final ChangeDebouncer debouncer = new ChangeDebouncer(DEBOUNCE_MS);
    private final AsyncLoader<Report> loader = new AsyncLoader<>(WORKER, SwingUtilities::invokeLater);
    private final Consumer<Report> onReport;
    private final Consumer<Boolean> onStale;
    private final StaleTracker staleTracker = new StaleTracker();
    private Timer timer;

    public ChecksRunner(Consumer<Report> onReport) {
        this(onReport, staleNow -> {});
    }

    /** @param onStale told on the EDT when the shown report goes out of date, or up to date again */
    public ChecksRunner(Consumer<Report> onReport, Consumer<Boolean> onStale) {
        this.onReport = onReport;
        this.onStale = onStale;
    }

    public void start() {
        if (timer != null) return;
        AutoDriveEditor.Managers.ChangeManager.addChangeListener(change -> {
            if (change == null) staleNodes.changed(Collections.emptyList(), Collections.emptyList(), null);
            else staleNodes.changed(change.getChangedNodes(), change.getNeighbourNodes(), RoadMap.networkNodesList);
        });
        timer = new Timer(POLL_MS, e -> {
            Object fingerprint = fingerprint();
            if (staleTracker.observe(fingerprint)) staleChanged();
            if (debouncer.poll(fingerprint, System.currentTimeMillis())) run(fingerprint);
        });
        timer.start();
    }

    /** Checks again at the next poll, after an action whose effect the fingerprint misses. */
    public void recheck() {
        debouncer.force();
    }

    /** Everything the checks read; the checks run again when it changes. */
    private static Object fingerprint() {
        LinkedList<?> nodes = RoadMap.networkNodesList;
        return Arrays.asList(
                System.identityHashCode(roadMap),
                System.identityHashCode(nodes), nodes == null ? 0 : nodes.size(),
                changeManager == null ? 0 : changeManager.getVersion(),
                System.identityHashCode(pdaImage), System.identityHashCode(heightMapImage),
                heightMapScale, mapScale, overlapScanDistance);
    }

    private void staleChanged() {
        if (staleTracker.isStale()) staleNodes.staleWithoutChange();
        else staleNodes.clear();
        stale = staleTracker.isStale();
        onStale.accept(stale);
    }

    private void run(Object fingerprint) {
        if (roadMap == null || RoadMap.networkNodesList == null || pdaImage == null) return;
        long start = System.nanoTime();
        NetworkSnapshot snapshot = NetworkSnapshot.of(RoadMap.networkNodesList);
        double snapshotMillis = (System.nanoTime() - start) / 1e6;
        boolean present = heightMapImage != null;
        String type = !present ? null : heightmapType == HeightmapFormat.USHORT_GREY ? "16-bit grey" : "8-bit RGB";
        Inputs in = new Inputs(snapshot, present, type, present ? heightMapImage.getWidth() : 0, present ? heightMapImage.getHeight() : 0,
                heightMapScale, OutOfBoundsFix.halfExtentX(), OutOfBoundsFix.halfExtentZ(), overlapScanDistance, MapPanel::getYValueFromHeightMap);
        staleTracker.runStarted(fingerprint);
        loader.request(() -> compute(in), report -> {
            report.snapshotMillis = snapshotMillis;
            StringBuilder times = new StringBuilder();
            for (Check c : Check.values()) times.append(", ").append(c.name().toLowerCase(Locale.ROOT)).append(' ').append(fmt(report.get(c).millis));
            LOG.info("Checks: {} nodes, snapshot {} ms on the EDT; off the EDT (ms){}, speeds {}, total {}", report.nodeCount, fmt(snapshotMillis), times, fmt(report.speedMillis), fmt(report.totalMillis));
            latestFindings = report.findings;
            latestSpeeds = report.speeds;
            staleNodes.setBaseline(report.links);
            onReport.accept(report);
            if (staleTracker.reported()) staleChanged();
            // changes recorded before this run (a config load, edits before the first report) are covered by it
            if (!staleTracker.isStale()) staleNodes.clear();
        }, e -> LOG.warn("Checks failed: {}", e.getMessage()));
    }

    private static String fmt(double millis) {
        return String.format(Locale.ROOT, "%.1f", millis);
    }

    /** Runs every check, in {@link Check} order; safe on a worker thread. */
    static Report compute(Inputs in) {
        List<CheckResult> results = new ArrayList<>();
        long all = System.nanoTime();
        results.add(timed(() -> NetworkChecks.heightmap(in.heightmapPresent, in.heightmapType, in.heightmapWidth, in.heightmapHeight)));
        results.add(timed(() -> NetworkChecks.heightmapScale(in.heightmapPresent, in.heightmapScale)));
        results.add(timed(() -> in.heightmapPresent && !NetworkChecks.isScalePlausible(in.heightmapScale)
                // terrain heights divided by a broken scale would judge every node wrongly
                ? new CheckResult(CheckStatus.NOT_APPLICABLE, "checks_heights_bad_scale", null)
                : NetworkChecks.nodeHeights(in.snapshot, in.terrain, in.heightmapPresent)));
        results.add(timed(() -> NetworkChecks.isolated(in.snapshot)));
        results.add(timed(() -> NetworkChecks.deadEnds(in.snapshot)));
        results.add(timed(() -> NetworkChecks.islands(in.snapshot)));
        results.add(timed(() -> NetworkChecks.unreachableDestinations(in.snapshot)));
        results.add(timed(() -> NetworkChecks.brokenLinks(in.snapshot)));
        results.add(timed(() -> NetworkChecks.overlaps(in.snapshot, in.overlapDistance)));
        results.add(timed(() -> NetworkChecks.longSegments(in.snapshot, LONG_SEGMENT_METRES)));
        results.add(timed(() -> NetworkChecks.slowTurns(in.snapshot)));
        results.add(timed(() -> NetworkChecks.mediumTurns(in.snapshot)));
        results.add(timed(() -> NetworkChecks.reverseLinks(in.snapshot)));
        results.add(timed(() -> NetworkChecks.outOfBounds(in.snapshot, in.halfX, in.halfZ)));
        Report report = new Report(results, in.snapshot.size());
        report.findings = CheckFindings.build(report);
        report.links = StaleNodes.linksOf(in.snapshot);
        long speeds = System.nanoTime();
        report.speeds = NodeSpeeds.of(in.snapshot);
        report.speedMillis = (System.nanoTime() - speeds) / 1e6;
        report.totalMillis = (System.nanoTime() - all) / 1e6;
        return report;
    }

    private static CheckResult timed(java.util.function.Supplier<CheckResult> check) {
        long start = System.nanoTime();
        CheckResult r = check.get();
        r.millis = (System.nanoTime() - start) / 1e6;
        return r;
    }

    /** What the checks read, captured on the EDT. */
    static final class Inputs {
        final NetworkSnapshot snapshot;
        final boolean heightmapPresent;
        final String heightmapType;
        final int heightmapWidth, heightmapHeight;
        final double heightmapScale;
        final int halfX, halfZ;
        final double overlapDistance;
        final ToDoubleBiFunction<Double, Double> terrain;

        Inputs(NetworkSnapshot snapshot, boolean heightmapPresent, String heightmapType, int heightmapWidth, int heightmapHeight,
               double heightmapScale, int halfX, int halfZ, double overlapDistance, ToDoubleBiFunction<Double, Double> terrain) {
            this.snapshot = snapshot;
            this.heightmapPresent = heightmapPresent;
            this.heightmapType = heightmapType;
            this.heightmapWidth = heightmapWidth;
            this.heightmapHeight = heightmapHeight;
            this.heightmapScale = heightmapScale;
            this.halfX = halfX;
            this.halfZ = halfZ;
            this.overlapDistance = overlapDistance;
            this.terrain = terrain;
        }
    }

    /** The results of one run, in {@link Check} order. */
    public static final class Report {
        public final List<CheckResult> results;
        public final int nodeCount;
        public double totalMillis, snapshotMillis, speedMillis;
        /** every node's corner speed, for the speed view, built on the worker */
        public Map<AutoDriveEditor.RoadNetwork.MapNode, NodeSpeed> speeds = Collections.emptyMap();
        /** each flagged node with what the checks say about it, built on the worker */
        public Map<AutoDriveEditor.RoadNetwork.MapNode, NodeFindings> findings = Collections.emptyMap();
        /** every node's linked nodes, to know the former neighbours of a node changed later */
        Map<AutoDriveEditor.RoadNetwork.MapNode, AutoDriveEditor.RoadNetwork.MapNode[]> links = Collections.emptyMap();

        Report(List<CheckResult> results, int nodeCount) {
            this.results = Collections.unmodifiableList(results);
            this.nodeCount = nodeCount;
        }

        public CheckResult get(Check check) { return results.get(check.ordinal()); }
    }
}
