package AutoDriveEditor.GUI.Checks;

import AutoDriveEditor.RoadNetwork.MapNode;

import java.util.*;
import java.util.function.ToDoubleBiFunction;

/** The checks themselves: pure functions of a snapshot, safe to run off the EDT. */
public final class NetworkChecks {

    /** Above this the heightmap scale is a broken estimate (issue #112 gave Integer.MAX_VALUE). */
    public static final double MAX_PLAUSIBLE_SCALE = 64;

    private NetworkChecks() {}

    private static String num(double v) { return String.format(Locale.ROOT, "%.1f", v); }

    private static String whole(double v) { return String.format(Locale.ROOT, "%.0f", v); }

    public static CheckResult heightmap(boolean present, String type, int width, int height) {
        if (!present) return new CheckResult(CheckStatus.ERROR, "checks_heightmap_missing", null);
        return new CheckResult(CheckStatus.OK, "checks_heightmap_ok", null, type, width, height);
    }

    public static CheckResult heightmapScale(boolean heightmapPresent, double scale) {
        if (!heightmapPresent) return new CheckResult(CheckStatus.NOT_APPLICABLE, "checks_scale_no_heightmap", null);
        if (!isScalePlausible(scale)) {
            return new CheckResult(CheckStatus.ERROR, "checks_scale_broken", null, formatScale(scale));
        }
        if (scale == 1) return new CheckResult(CheckStatus.OK, "checks_scale_ok", null, formatScale(scale));
        return new CheckResult(CheckStatus.WARNING, "checks_scale_legacy", null, formatScale(scale));
    }

    public static boolean isScalePlausible(double scale) {
        return Double.isFinite(scale) && scale >= 1 && scale <= MAX_PLAUSIBLE_SCALE;
    }

    private static String formatScale(double scale) {
        if (!Double.isFinite(scale)) return String.valueOf(scale);
        return scale == Math.rint(scale) && Math.abs(scale) < 1e15 ? String.valueOf((long) scale) : String.valueOf(scale);
    }

    /**
     * Nodes whose height the "Fix" action would change, with the rule of
     * {@link NodeHeightFix#isNodeHeightInvalid}. Arguments: total, Y = -1, other Y &lt;= 0 or
     * not a number, more than the threshold under the terrain.
     */
    public static CheckResult nodeHeights(NetworkSnapshot s, ToDoubleBiFunction<Double, Double> terrain, boolean heightmapPresent) {
        if (!heightmapPresent) return new CheckResult(CheckStatus.NOT_APPLICABLE, "checks_heights_no_heightmap", null);
        List<MapNode> invalid = new ArrayList<>();
        List<NodeNote> notes = new ArrayList<>();
        int minusOne = 0, nonPositive = 0, buried = 0;
        for (int i = 0; i < s.size(); i++) {
            double y = s.y[i];
            double ground = terrain.applyAsDouble(s.x[i], s.z[i]);
            if (!NodeHeightFix.isNodeHeightInvalid(y, ground)) continue;
            invalid.add(s.nodes[i]);
            if (y == -1) { minusOne++; notes.add(new NodeNote("finding_height_minus_one")); }
            else if (!Double.isFinite(y) || y <= 0) { nonPositive++; notes.add(new NodeNote("finding_height_nonpositive", num(y))); }
            else { buried++; notes.add(new NodeNote("finding_buried", num(ground - y))); }
        }
        if (invalid.isEmpty()) return new CheckResult(CheckStatus.OK, "checks_heights_ok", null);
        return new CheckResult(CheckStatus.WARNING, invalid.size() == 1 ? "checks_heights_invalid_one" : "checks_heights_invalid", invalid, notes, invalid.size(), minusOne, nonPositive, buried);
    }

    /**
     * Nodes that have another node within {@code distance} metres (3D), found with a grid of
     * cubes one distance wide, so each node is compared with the nodes of its 27 neighbouring
     * cubes only. Arguments: nodes, places (groups of nodes that touch each other).
     */
    public static CheckResult overlaps(NetworkSnapshot s, double distance) {
        int n = s.size();
        if (!(distance > 0)) return new CheckResult(CheckStatus.NOT_APPLICABLE, "checks_overlap_no_distance", null);
        long[] cx = new long[n], cy = new long[n], cz = new long[n];
        boolean[] usable = new boolean[n];
        Map<Long, List<Integer>> grid = new HashMap<>();
        for (int i = 0; i < n; i++) {
            if (!Double.isFinite(s.x[i]) || !Double.isFinite(s.y[i]) || !Double.isFinite(s.z[i])) continue;
            usable[i] = true;
            cx[i] = (long) Math.floor(s.x[i] / distance);
            cy[i] = (long) Math.floor(s.y[i] / distance);
            cz[i] = (long) Math.floor(s.z[i] / distance);
            grid.computeIfAbsent(key(cx[i], cy[i], cz[i]), k -> new ArrayList<>(2)).add(i);
        }
        double d2 = distance * distance;
        int[] parent = new int[n];
        for (int i = 0; i < n; i++) parent[i] = i;
        boolean[] overlapping = new boolean[n];
        for (int i = 0; i < n; i++) {
            if (!usable[i]) continue;
            for (long dx = -1; dx <= 1; dx++) for (long dy = -1; dy <= 1; dy++) for (long dz = -1; dz <= 1; dz++) {
                List<Integer> cell = grid.get(key(cx[i] + dx, cy[i] + dy, cz[i] + dz));
                if (cell == null) continue;
                for (int j : cell) {
                    // each pair once; different cells can share a key, the distance test settles it
                    if (j <= i) continue;
                    double ex = s.x[i] - s.x[j], ey = s.y[i] - s.y[j], ez = s.z[i] - s.z[j];
                    if (ex * ex + ey * ey + ez * ez <= d2) {
                        overlapping[i] = overlapping[j] = true;
                        union(parent, i, j);
                    }
                }
            }
        }
        List<MapNode> found = new ArrayList<>();
        int places = 0;
        for (int i = 0; i < n; i++) {
            if (!overlapping[i]) continue;
            found.add(s.nodes[i]);
            if (find(parent, i) == i) places++;
        }
        if (found.isEmpty()) return new CheckResult(CheckStatus.OK, "checks_overlap_ok", null);
        return new CheckResult(CheckStatus.WARNING, places == 1 ? "checks_overlap_found_one" : "checks_overlap_found", found, found.size(), places);
    }

    private static long key(long x, long y, long z) {
        return x * 73856093L ^ y * 19349663L ^ z * 83492791L;
    }

    private static int find(int[] parent, int i) {
        while (parent[i] != i) {
            parent[i] = parent[parent[i]];
            i = parent[i];
        }
        return i;
    }

    private static void union(int[] parent, int a, int b) {
        int ra = find(parent, a), rb = find(parent, b);
        if (ra != rb) parent[Math.max(ra, rb)] = Math.min(ra, rb);
    }

    /**
     * Nodes beyond the map edge, the rule of the old "Centre Out-Of-Bounds Nodes" item: X outside
     * ±halfX or Z outside ±halfZ metres. Arguments: count, halfX, halfZ.
     */
    public static CheckResult outOfBounds(NetworkSnapshot s, int halfX, int halfZ) {
        List<MapNode> outside = new ArrayList<>();
        List<NodeNote> notes = new ArrayList<>();
        for (int i = 0; i < s.size(); i++) {
            if (s.x[i] > halfX || s.x[i] < -halfX || s.z[i] > halfZ || s.z[i] < -halfZ) {
                outside.add(s.nodes[i]);
                notes.add(new NodeNote("finding_outside", whole(s.x[i]), whole(s.z[i])));
            }
        }
        if (outside.isEmpty()) return new CheckResult(CheckStatus.OK, "checks_bounds_ok", null, halfX, halfZ);
        return new CheckResult(CheckStatus.ERROR, outside.size() == 1 ? "checks_bounds_found_one" : "checks_bounds_found", outside, notes, outside.size(), halfX, halfZ);
    }

    // --- connectivity --------------------------------------------------------------------

    private static long edge(int from, int to) { return ((long) from << 32) | (to & 0xffffffffL); }

    private static Set<Long> edges(NetworkSnapshot s) {
        Set<Long> set = new HashSet<>();
        for (int i = 0; i < s.size(); i++) for (int j : s.out[i]) set.add(edge(i, j));
        return set;
    }

    private static int[] inDegrees(NetworkSnapshot s) {
        int[] d = new int[s.size()];
        for (int i = 0; i < s.size(); i++) for (int j : s.out[i]) if (j != i) d[j]++;
        return d;
    }

    private static List<MapNode> pick(NetworkSnapshot s, boolean[] chosen) {
        List<MapNode> list = new ArrayList<>();
        for (int i = 0; i < chosen.length; i++) if (chosen[i]) list.add(s.nodes[i]);
        return list;
    }

    /** Nodes with no link at all, in or out. Argument: count. */
    public static CheckResult isolated(NetworkSnapshot s) {
        int[] inDeg = inDegrees(s);
        boolean[] lonely = new boolean[s.size()];
        for (int i = 0; i < s.size(); i++) lonely[i] = s.out[i].length == 0 && s.in[i].length == 0 && inDeg[i] == 0;
        List<MapNode> found = pick(s, lonely);
        if (found.isEmpty()) return new CheckResult(CheckStatus.OK, "checks_isolated_ok", null);
        return new CheckResult(CheckStatus.WARNING, found.size() == 1 ? "checks_isolated_found_one" : "checks_isolated_found", found, found.size());
    }

    /**
     * Nodes a vehicle can reach but not leave (dead ends), and nodes it can leave but never reach
     * (no way in); destinations are left out, they may end a road. Arguments: total, dead ends, no way in.
     */
    public static CheckResult deadEnds(NetworkSnapshot s) {
        int[] inDeg = inDegrees(s);
        boolean[] chosen = new boolean[s.size()];
        List<NodeNote> notes = new ArrayList<>();
        int dead = 0, noWayIn = 0;
        for (int i = 0; i < s.size(); i++) {
            if (s.marker[i]) continue;
            int outDeg = 0;
            for (int j : s.out[i]) if (j != i) outDeg++;
            if (inDeg[i] > 0 && outDeg == 0) { chosen[i] = true; dead++; notes.add(new NodeNote("finding_dead_end")); }
            else if (outDeg > 0 && inDeg[i] == 0) { chosen[i] = true; noWayIn++; notes.add(new NodeNote("finding_no_way_in")); }
        }
        List<MapNode> found = pick(s, chosen);
        if (found.isEmpty()) return new CheckResult(CheckStatus.OK, "checks_deadends_ok", null);
        return new CheckResult(CheckStatus.WARNING, "checks_deadends_found", found, notes, found.size(), dead, noWayIn);
    }

    /**
     * Groups of linked nodes cut off from the largest one (links taken in either direction);
     * single nodes are left to {@link #isolated}. Arguments: islands, nodes in them, largest island.
     */
    public static CheckResult islands(NetworkSnapshot s) {
        int n = s.size();
        int[] parent = new int[n];
        for (int i = 0; i < n; i++) parent[i] = i;
        for (int i = 0; i < n; i++) for (int j : s.out[i]) union(parent, i, j);
        int[] size = new int[n];
        for (int i = 0; i < n; i++) size[find(parent, i)]++;
        int main = -1;
        for (int i = 0; i < n; i++) if (main < 0 || size[i] > size[main]) main = i;
        boolean[] chosen = new boolean[n];
        List<NodeNote> notes = new ArrayList<>();
        int islands = 0, largest = 0;
        for (int i = 0; i < n; i++) {
            int root = find(parent, i);
            if (root == main || size[root] < 2) continue;
            chosen[i] = true;
            notes.add(new NodeNote("finding_island"));
            if (root == i) { islands++; largest = Math.max(largest, size[root]); }
        }
        List<MapNode> found = pick(s, chosen);
        if (found.isEmpty()) return new CheckResult(CheckStatus.OK, "checks_islands_ok", null);
        return new CheckResult(CheckStatus.WARNING, islands == 1 ? "checks_islands_found_one" : "checks_islands_found", found, notes,
                representatives(s, parent, chosen), islands, found.size(), largest);
    }

    /**
     * One node per island, so an island is badged once rather than on each of its nodes: the node
     * nearest the island's centroid (mean X and Z), the lowest id on a tie so it stays put.
     */
    private static Set<MapNode> representatives(NetworkSnapshot s, int[] parent, boolean[] chosen) {
        int n = s.size();
        double[] sumX = new double[n], sumZ = new double[n];
        int[] count = new int[n];
        for (int i = 0; i < n; i++) {
            if (!chosen[i]) continue;
            int root = find(parent, i);
            sumX[root] += s.x[i];
            sumZ[root] += s.z[i];
            count[root]++;
        }
        int[] best = new int[n];
        double[] bestD2 = new double[n];
        Arrays.fill(best, -1);
        for (int i = 0; i < n; i++) {
            if (!chosen[i]) continue;
            int root = find(parent, i);
            double dx = s.x[i] - sumX[root] / count[root], dz = s.z[i] - sumZ[root] / count[root];
            double d2 = dx * dx + dz * dz;
            int b = best[root];
            if (b < 0 || d2 < bestD2[root] || (d2 == bestD2[root] && idOf(s, i) < idOf(s, b))) {
                best[root] = i;
                bestD2[root] = d2;
            }
        }
        Set<MapNode> picked = Collections.newSetFromMap(new IdentityHashMap<>());
        for (int b : best) if (b >= 0) picked.add(s.nodes[b]);
        return picked;
    }

    // a snapshot made from plain coordinates has no editor node: its order stands for the id
    private static int idOf(NetworkSnapshot s, int i) {
        return s.nodes[i] == null ? i : s.nodes[i].id;
    }

    /**
     * Destinations a vehicle on the main network cannot drive to, or cannot drive away from. The
     * main network is the largest set of nodes that can all reach each other (strongly connected).
     * Argument: count.
     */
    public static CheckResult unreachableDestinations(NetworkSnapshot s) {
        int n = s.size();
        boolean any = false;
        for (boolean m : s.marker) any |= m;
        if (!any) return new CheckResult(CheckStatus.OK, "checks_unreachable_ok", null);
        int[] comp = strongComponents(s);
        int[] count = new int[n];
        for (int c : comp) count[c]++;
        int core = 0;
        for (int c = 0; c < n; c++) if (count[c] > count[core]) core = c;
        int[][] back = new int[n][];
        int[] fill = new int[n];
        for (int i = 0; i < n; i++) for (int j : s.out[i]) fill[j]++;
        for (int i = 0; i < n; i++) back[i] = new int[fill[i]];
        Arrays.fill(fill, 0);
        for (int i = 0; i < n; i++) for (int j : s.out[i]) back[j][fill[j]++] = i;
        boolean[] reached = reach(s.out, comp, core), leaves = reach(back, comp, core);
        boolean[] chosen = new boolean[n];
        for (int i = 0; i < n; i++) chosen[i] = s.marker[i] && !(reached[i] && leaves[i]);
        List<MapNode> found = pick(s, chosen);
        if (found.isEmpty()) return new CheckResult(CheckStatus.OK, "checks_unreachable_ok", null);
        return new CheckResult(CheckStatus.ERROR, found.size() == 1 ? "checks_unreachable_found_one" : "checks_unreachable_found", found, found.size());
    }

    private static boolean[] reach(int[][] adjacency, int[] comp, int core) {
        int n = adjacency.length;
        boolean[] seen = new boolean[n];
        int[] queue = new int[n];
        int head = 0, tail = 0;
        for (int i = 0; i < n; i++) if (comp[i] == core) { seen[i] = true; queue[tail++] = i; }
        while (head < tail) {
            int i = queue[head++];
            for (int j : adjacency[i]) if (!seen[j]) { seen[j] = true; queue[tail++] = j; }
        }
        return seen;
    }

    /** Tarjan's strongly connected components, without recursion; returns the component of each node. */
    private static int[] strongComponents(NetworkSnapshot s) {
        int n = s.size();
        int[] index = new int[n], low = new int[n], comp = new int[n], edgePos = new int[n];
        Arrays.fill(index, -1);
        boolean[] onStack = new boolean[n];
        int[] stack = new int[n], call = new int[n];
        int sp = 0, counter = 0, comps = 0;
        for (int root = 0; root < n; root++) {
            if (index[root] >= 0) continue;
            int cp = 0;
            call[cp++] = root;
            index[root] = low[root] = counter++;
            stack[sp++] = root;
            onStack[root] = true;
            while (cp > 0) {
                int v = call[cp - 1];
                if (edgePos[v] < s.out[v].length) {
                    int w = s.out[v][edgePos[v]++];
                    if (index[w] < 0) {
                        index[w] = low[w] = counter++;
                        stack[sp++] = w;
                        onStack[w] = true;
                        call[cp++] = w;
                    } else if (onStack[w]) {
                        low[v] = Math.min(low[v], index[w]);
                    }
                } else {
                    cp--;
                    if (cp > 0) low[call[cp - 1]] = Math.min(low[call[cp - 1]], low[v]);
                    if (low[v] == index[v]) {
                        int w;
                        do {
                            w = stack[--sp];
                            onStack[w] = false;
                            comp[w] = comps;
                        } while (w != v);
                        comps++;
                    }
                }
            }
        }
        return comp;
    }

    /**
     * Links the editor stores inconsistently: a node linked to itself, the same link twice, or an
     * incoming entry with no matching outgoing link (a reverse link is not one of them: the editor
     * stores it on the start node only). Arguments: nodes, self links, duplicates, orphan entries.
     */
    public static CheckResult brokenLinks(NetworkSnapshot s) {
        Set<Long> links = edges(s);
        boolean[] chosen = new boolean[s.size()];
        List<NodeNote> notes = new ArrayList<>();
        int self = 0, dup = 0, orphan = 0;
        for (int i = 0; i < s.size(); i++) {
            boolean hasSelf = false, hasDup = false, hasOrphan = false;
            Set<Integer> seenOut = new HashSet<>(), seenIn = new HashSet<>();
            for (int j : s.out[i]) { if (j == i) hasSelf = true; if (!seenOut.add(j)) hasDup = true; }
            for (int j : s.in[i]) {
                if (j == i) hasSelf = true;
                if (!seenIn.add(j)) hasDup = true;
                if (j != i && !links.contains(edge(j, i))) hasOrphan = true;
            }
            if (hasSelf) self++;
            if (hasDup) dup++;
            if (hasOrphan) orphan++;
            chosen[i] = hasSelf || hasDup || hasOrphan;
            if (hasSelf) notes.add(new NodeNote("finding_link_self"));
            else if (hasDup) notes.add(new NodeNote("finding_link_repeated"));
            else if (hasOrphan) notes.add(new NodeNote("finding_link_orphan"));
        }
        List<MapNode> found = pick(s, chosen);
        if (found.isEmpty()) return new CheckResult(CheckStatus.OK, "checks_links_ok", null);
        return new CheckResult(CheckStatus.WARNING, "checks_links_found", found, notes, found.size(), self, dup, orphan);
    }

    // --- geometry ------------------------------------------------------------------------

    /**
     * Links longer than {@code limit} metres: AutoDrive drives straight from node to node, so a
     * long link cuts corners. The nodes are the starts of those links. Arguments: links, longest
     * in metres (text).
     */
    public static CheckResult longSegments(NetworkSnapshot s, double limit) {
        Set<Long> counted = new HashSet<>();
        boolean[] chosen = new boolean[s.size()];
        double[] nodeLongest = new double[s.size()];
        int links = 0;
        double longest = 0;
        for (int i = 0; i < s.size(); i++) {
            for (int j : s.out[i]) {
                if (j == i) continue;
                double dx = s.x[i] - s.x[j], dy = s.y[i] - s.y[j], dz = s.z[i] - s.z[j];
                double d = Math.sqrt(dx * dx + dy * dy + dz * dz);
                if (!(d > limit)) continue;
                chosen[i] = true;
                nodeLongest[i] = Math.max(nodeLongest[i], d);
                if (counted.add(edge(Math.min(i, j), Math.max(i, j)))) links++;
                longest = Math.max(longest, d);
            }
        }
        List<MapNode> found = pick(s, chosen);
        if (found.isEmpty()) return new CheckResult(CheckStatus.OK, "checks_long_ok", null, String.format(Locale.ROOT, "%.0f", limit));
        List<NodeNote> notes = new ArrayList<>();
        for (int i = 0; i < chosen.length; i++) if (chosen[i]) notes.add(new NodeNote("finding_long_link", whole(nodeLongest[i])));
        return new CheckResult(CheckStatus.INFO, links == 1 ? "checks_long_found_one" : "checks_long_found", found, notes, links,
                String.format(Locale.ROOT, "%.0f", longest), String.format(Locale.ROOT, "%.0f", limit));
    }

    // --- speed ---------------------------------------------------------------------------

    /**
     * AutoDrive's corner speed limit in km/h for a turn of {@code angle} degrees, at the default
     * « corner speed » setting of 100% (DrivePathModule.lua, getMaxSpeedForAngle): none under 5
     * degrees, from 60 down to 12 km/h between 5 and 30 degrees, 12 km/h up to 50, then 3 km/h.
     */
    public static double cornerSpeedKmh(double angle) {
        if (angle < 5) return Double.POSITIVE_INFINITY;
        if (angle < 50) return 12 + 48 * (1 - Math.max(0, Math.min(angle - 5, 25)) / (30 - 5));
        return 3;
    }

    /**
     * The turn each node imposes, in degrees: for every link arriving at the node, the gentlest
     * way on (the smallest turn among the links leaving it, going straight back excluded); the
     * node's turn is the worst of those. A fork where every arrival has a gentle way on is no
     * turn, even if one branch-to-branch hairpin exists. Angles are measured like AutoDrive's
     * angleBetween() on X and Z; reverse links are manoeuvres, not turns, and are left out.
     */
    static double[] turnAngles(NetworkSnapshot s) {
        return turns(s, false);
    }

    /**
     * The sharpest turn AutoDrive can drive through each node, in degrees: the largest turn over
     * every arrival and every way on (the speed view: a junction is as slow as its slowest way
     * through). Same measure and same exclusions as {@link #turnAngles}, and only the ways on
     * AutoDrive routes through: within {@link #MAX_ROUTED_TURN} degrees of the arrival. An arrival
     * with no such way on keeps its gentlest one, a corner AutoDrive cannot route through, shown as
     * its turn (the slowest speed).
     */
    static double[] sharpestTurnAngles(NetworkSnapshot s) {
        return turns(s, true);
    }

    // for each arrival a into b: the gentlest way on, or with sharpest the sharpest; the node keeps the worst
    /**
     * AutoDrive's route calculation goes through a node from an arrival to a way on only when the
     * turn is at most 80 degrees (GraphManager.prepareWayPoints, reverse links apart): a sharper way
     * on, such as going back along a two-way road a branch joins, is never driven as a turn.
     */
    static final double MAX_ROUTED_TURN = 80;

    private static double[] turns(NetworkSnapshot s, boolean sharpest) {
        Set<Long> links = edges(s);
        double[] turn = new double[s.size()];
        for (int b = 0; b < s.size(); b++) {
            for (int a : s.in[b]) {
                if (a == b || !links.contains(edge(a, b))) continue;
                double ax = s.x[b] - s.x[a], az = s.z[b] - s.z[a];
                if (ax == 0 && az == 0) continue;
                // the gentlest way on, and the sharpest one AutoDrive routes through
                double gentlest = Double.NaN, sharpestRouted = Double.NaN;
                for (int c : s.out[b]) {
                    if (c == a || c == b || !contains(s.in[c], b)) continue;
                    double cx = s.x[c] - s.x[b], cz = s.z[c] - s.z[b];
                    if (cx == 0 && cz == 0) continue;
                    double t = Math.toDegrees(Math.abs(Math.atan2(ax * cz - az * cx, ax * cx + az * cz)));
                    if (Double.isNaN(gentlest) || t < gentlest) gentlest = t;
                    if (t <= MAX_ROUTED_TURN && (Double.isNaN(sharpestRouted) || t > sharpestRouted)) sharpestRouted = t;
                }
                // the gentlest way on is the routed one whenever one is routed: the checks are unchanged
                double chosen = sharpest && !Double.isNaN(sharpestRouted) ? sharpestRouted : gentlest;
                if (!Double.isNaN(chosen)) turn[b] = Math.max(turn[b], chosen);
            }
        }
        return turn;
    }

    /** Nodes with a turn of 50 degrees or more, where AutoDrive slows to 3 km/h. Arguments: nodes, of which over 100 degrees. */
    public static CheckResult slowTurns(NetworkSnapshot s) {
        double[] angle = turnAngles(s);
        boolean[] chosen = new boolean[s.size()];
        int steep = 0;
        for (int i = 0; i < angle.length; i++) {
            chosen[i] = angle[i] >= 50;
            if (angle[i] > 100) steep++;
        }
        List<MapNode> found = pick(s, chosen);
        if (found.isEmpty()) return new CheckResult(CheckStatus.OK, "checks_slowturns_ok", null);
        return new CheckResult(CheckStatus.INFO, found.size() == 1 ? "checks_slowturns_found_one" : "checks_slowturns_found", found, turnNotes(angle, chosen), found.size(), steep);
    }

    /** Nodes whose sharpest turn is 30 to 50 degrees, where AutoDrive slows to 12 km/h. Argument: nodes. */
    public static CheckResult mediumTurns(NetworkSnapshot s) {
        double[] angle = turnAngles(s);
        boolean[] chosen = new boolean[s.size()];
        for (int i = 0; i < angle.length; i++) chosen[i] = angle[i] >= 30 && angle[i] < 50;
        List<MapNode> found = pick(s, chosen);
        if (found.isEmpty()) return new CheckResult(CheckStatus.OK, "checks_mediumturns_ok", null);
        return new CheckResult(CheckStatus.INFO, found.size() == 1 ? "checks_mediumturns_found_one" : "checks_mediumturns_found", found, turnNotes(angle, chosen), found.size());
    }

    private static List<NodeNote> turnNotes(double[] angle, boolean[] chosen) {
        List<NodeNote> notes = new ArrayList<>();
        for (int i = 0; i < chosen.length; i++) if (chosen[i]) notes.add(new NodeNote("finding_turn", whole(angle[i]), whole(cornerSpeedKmh(angle[i]))));
        return notes;
    }

    /**
     * Reverse links, driven backwards at 5 to 11 km/h, 3 km/h for trucks (SpecialDrivingModule.lua,
     * reverseToPoint). The nodes are the starts of those links. Argument: links.
     */
    public static CheckResult reverseLinks(NetworkSnapshot s) {
        boolean[] chosen = new boolean[s.size()];
        int links = 0;
        for (int a = 0; a < s.size(); a++) {
            for (int b : s.out[a]) {
                if (b == a || contains(s.in[b], a)) continue;
                chosen[a] = true;
                links++;
            }
        }
        List<MapNode> found = pick(s, chosen);
        if (found.isEmpty()) return new CheckResult(CheckStatus.OK, "checks_reverse_ok", null);
        return new CheckResult(CheckStatus.INFO, links == 1 ? "checks_reverse_found_one" : "checks_reverse_found", found, links);
    }

    private static boolean contains(int[] list, int v) {
        for (int x : list) if (x == v) return true;
        return false;
    }
}
