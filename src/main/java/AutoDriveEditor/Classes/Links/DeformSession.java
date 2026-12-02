package AutoDriveEditor.Classes.Links;

import AutoDriveEditor.Classes.Util_Classes.TurnLimit;
import AutoDriveEditor.RoadNetwork.*;

import java.util.*;

/**
 * One Deform drag (spec 2026-12-01-path-deform-tool, 3.4 to 3.8): from the press to the release
 * or the cancel. The nodes really move while the pointer moves, so the map draws them live; every
 * position is recomputed from the press positions, never accumulated, so the wheel can go back
 * and forth. Heights follow the hybrid rule: a node that lay on the ground (within
 * {@link PathResampler#GROUND_TOLERANCE}) takes the ground at its new place, any other keeps its
 * height. The release returns one undo step; the cancel puts everything back.
 */
public final class DeformSession {

    private final LinkedList<MapNode> network;
    private final PathWalk walk;
    private final PathDeform deform;
    private final PathResampler.Terrain terrain;
    private final double pressX, pressZ;
    // every node the drag may move, in ray order (the grabbed node first), with {x, y, z} at the press
    private final Map<MapNode, double[]> press = new LinkedHashMap<>();
    private final Set<MapNode> onGround = Collections.newSetFromMap(new IdentityHashMap<>());
    private double radius, dx, dz;
    private Falloff falloff;
    private Map<MapNode, Double> weights;
    private boolean open = true;

    /**
     * @param terrain the heightmap, or null without one (every height is kept)
     */
    public DeformSession(LinkedList<MapNode> network, MapNode grabbed, double pressX, double pressZ,
                         PathResampler.Terrain terrain, double radius, Falloff falloff) {
        this.network = network;
        this.walk = new PathWalk(network);
        this.deform = PathDeform.of(walk, grabbed);
        this.terrain = terrain;
        this.pressX = pressX;
        this.pressZ = pressZ;
        this.radius = PathDeform.clampRadius(radius);
        this.falloff = falloff;
        remember(grabbed);
        for (PathDeform.Ray ray : deform.rays()) for (MapNode n : ray.nodes) remember(n);
        weights = deform.weights(this.radius, falloff);
    }

    private void remember(MapNode n) {
        if (press.containsKey(n)) return;
        press.put(n, new double[]{n.x, n.y, n.z});
        if (terrain != null) {
            double ground = terrain.heightAt(n.x, n.z);
            if (!Double.isNaN(ground) && Math.abs(n.y - ground) <= PathResampler.GROUND_TOLERANCE) onGround.add(n);
        }
    }

    public MapNode grabbed() { return deform.grabbed(); }

    public double radius() { return radius; }

    public Falloff falloff() { return falloff; }

    /** The press position of the grabbed node, {x, z}. */
    public double[] grabbedPress() {
        double[] p = press.get(deform.grabbed());
        return new double[]{p[0], p[2]};
    }

    /** The pointer moved: the drag vector is the pointer minus the press point. */
    public void dragTo(double worldX, double worldZ) {
        dx = worldX - pressX;
        dz = worldZ - pressZ;
        apply();
    }

    public void setRadius(double r) {
        radius = PathDeform.clampRadius(r);
        weights = deform.weights(radius, falloff);
        apply();
    }

    /** Wheel notches: a negative rotation (wheel up) grows the radius. */
    public void wheel(int notches) { setRadius(PathDeform.wheel(radius, notches)); }

    public void setFalloff(Falloff f) {
        falloff = f;
        weights = deform.weights(radius, falloff);
        apply();
    }

    /** The weight of every node that moves, by identity; the grabbed node at 1. */
    public Map<MapNode, Double> weights() { return Collections.unmodifiableMap(weights); }

    /** The nodes that move, in ray order, the grabbed node first. */
    public List<MapNode> moved() {
        List<MapNode> moved = new ArrayList<>();
        for (MapNode n : press.keySet()) if (weights.containsKey(n)) moved.add(n);
        return moved;
    }

    /** On each ray, the first node that does not move. */
    public List<MapNode> fixedEnds() { return deform.fixedEnds(weights); }

    /** The nodes of the deformed span: the moved ones, then the fixed ends. */
    public List<MapNode> span() {
        List<MapNode> span = moved();
        for (MapNode n : fixedEnds()) if (!span.contains(n)) span.add(n);
        return span;
    }

    public boolean hasMoved() { return dx != 0 || dz != 0; }

    private void apply() {
        for (Map.Entry<MapNode, double[]> e : press.entrySet()) {
            MapNode n = e.getKey();
            double[] p = e.getValue();
            Double w = weights.get(n);
            if (w == null) {
                n.x = p[0];
                n.y = p[1];
                n.z = p[2];
                continue;
            }
            n.x = p[0] + w * dx;
            n.z = p[2] + w * dz;
            n.y = p[1];
            if (onGround.contains(n)) {
                double ground = terrain.heightAt(n.x, n.z);
                if (!Double.isNaN(ground)) n.y = ground;
            }
        }
    }

    /** The resample of the deformed span at the nodes' current positions; nothing is changed. */
    public ResamplePlan plan(double maxSpacing, TurnLimit turnLimit) {
        return PathResampler.plan(walk, span(), maxSpacing, terrain, turnLimit);
    }

    /** Puts every node back where it was at the press. */
    public void cancel() {
        dx = 0;
        dz = 0;
        apply();
        open = false;
    }

    public boolean isOpen() { return open; }

    /**
     * Ends the drag: the moved positions stay and, with {@code resample}, the deformed span is
     * resampled.
     *
     * @return the undo step, or null when the drag ended where it started (nothing changed)
     */
    public DeformEdit release(boolean resample, double maxSpacing, TurnLimit turnLimit) {
        if (!hasMoved()) {
            cancel();
            return null;
        }
        open = false;
        boolean wasStale = DeformEdit.isStaleSafe();
        Map<MapNode, double[]> before = new LinkedHashMap<>(), after = new LinkedHashMap<>();
        for (MapNode n : moved()) {
            before.put(n, press.get(n));
            after.put(n, new double[]{n.x, n.y, n.z});
        }
        List<MapNode> ends = fixedEnds();
        NetworkEdit edit = null;
        if (resample) {
            ResamplePlan plan = plan(maxSpacing, turnLimit);
            if (!plan.isEmpty()) edit = NetworkEdit.resample(network, plan);
        }
        DeformEdit.setStaleSafe(true);
        return new DeformEdit(before, after, edit, ends, wasStale);
    }
}
