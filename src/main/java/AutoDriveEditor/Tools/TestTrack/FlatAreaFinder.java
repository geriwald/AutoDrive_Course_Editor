package AutoDriveEditor.Tools.TestTrack;

import java.awt.geom.Point2D;
import java.awt.geom.Rectangle2D;
import java.awt.image.BufferedImage;
import java.awt.image.Raster;

/**
 * Finds a free rectangle for the test network: a grid over the map, one cell per heightmap
 * pixel, where a cell is blocked when the terrain is not at the map's common height or when
 * something (a building, a road node, a field, the map edge) is near. The rectangle must cover
 * free cells only; among those, the one whose hub is nearest the spawn wins, trying the four
 * mirror images of the layout. World (x, z), the map centred on 0.
 */
public final class FlatAreaFinder {

    public final int pixels;
    public final double mapSize, metresPerPixel;
    private final boolean[] blocked;

    public FlatAreaFinder(int pixels, double mapSize) {
        this.pixels = pixels;
        this.mapSize = mapSize;
        this.metresPerPixel = mapSize / (pixels - 1);
        this.blocked = new boolean[pixels * pixels];
    }

    /**
     * A finder whose blocked cells are the heightmap pixels more than {@code tolerance} raw units
     * from its most common value (the flat ground).
     */
    public static FlatAreaFinder fromHeightmap(BufferedImage heightmap, double mapSize, int tolerance) {
        if (heightmap.getWidth() != heightmap.getHeight()) throw new IllegalArgumentException("heightmap is not square");
        int n = heightmap.getWidth();
        Raster r = heightmap.getRaster();
        int[] values = new int[n * n];
        r.getSamples(0, 0, n, n, 0, values);
        int[] histogram = new int[65536];
        for (int v : values) histogram[v & 0xffff]++;
        int flat = 0;
        for (int v = 1; v < histogram.length; v++) if (histogram[v] > histogram[flat]) flat = v;
        FlatAreaFinder f = new FlatAreaFinder(n, mapSize);
        for (int i = 0; i < values.length; i++) f.blocked[i] = Math.abs(values[i] - flat) > tolerance;
        f.flatValue = flat;
        return f;
    }

    private int flatValue = -1;

    /** The raw heightmap value of the flat ground, or -1 without a heightmap. */
    public int flatValue() { return flatValue; }

    private int col(double x) { return (int) Math.round((x + mapSize / 2) / metresPerPixel); }

    private double worldOf(int index) { return index * metresPerPixel - mapSize / 2; }

    public boolean isBlocked(double x, double z) {
        int i = col(x), j = col(z);
        if (i < 0 || j < 0 || i >= pixels || j >= pixels) return true;
        return blocked[j * pixels + i];
    }

    public void blockDisk(double x, double z, double radius) {
        int i0 = Math.max(0, col(x - radius)), i1 = Math.min(pixels - 1, col(x + radius));
        int j0 = Math.max(0, col(z - radius)), j1 = Math.min(pixels - 1, col(z + radius));
        for (int j = j0; j <= j1; j++) {
            for (int i = i0; i <= i1; i++) {
                if (Math.hypot(worldOf(i) - x, worldOf(j) - z) <= radius) blocked[j * pixels + i] = true;
            }
        }
    }

    /** Blocks the inside of the polygon and everything within the margin of its edges. */
    public void blockPolygon(double[] xs, double[] zs, double margin) {
        double minX = Double.POSITIVE_INFINITY, maxX = Double.NEGATIVE_INFINITY, minZ = Double.POSITIVE_INFINITY, maxZ = Double.NEGATIVE_INFINITY;
        for (int k = 0; k < xs.length; k++) {
            minX = Math.min(minX, xs[k]);
            maxX = Math.max(maxX, xs[k]);
            minZ = Math.min(minZ, zs[k]);
            maxZ = Math.max(maxZ, zs[k]);
        }
        int i0 = Math.max(0, col(minX - margin)), i1 = Math.min(pixels - 1, col(maxX + margin));
        int j0 = Math.max(0, col(minZ - margin)), j1 = Math.min(pixels - 1, col(maxZ + margin));
        for (int j = j0; j <= j1; j++) {
            for (int i = i0; i <= i1; i++) {
                double x = worldOf(i), z = worldOf(j);
                if (inside(xs, zs, x, z) || edgeDistance(xs, zs, x, z) <= margin) blocked[j * pixels + i] = true;
            }
        }
    }

    public void blockEdge(double margin) {
        int m = (int) Math.ceil(margin / metresPerPixel);
        for (int j = 0; j < pixels; j++) {
            for (int i = 0; i < pixels; i++) {
                if (i < m || j < m || i >= pixels - m || j >= pixels - m) blocked[j * pixels + i] = true;
            }
        }
    }

    private static boolean inside(double[] xs, double[] zs, double x, double z) {
        boolean in = false;
        for (int a = 0, b = xs.length - 1; a < xs.length; b = a++) {
            if ((zs[a] > z) != (zs[b] > z) && x < (xs[b] - xs[a]) * (z - zs[a]) / (zs[b] - zs[a]) + xs[a]) in = !in;
        }
        return in;
    }

    private static double edgeDistance(double[] xs, double[] zs, double x, double z) {
        double best = Double.POSITIVE_INFINITY;
        for (int a = 0, b = xs.length - 1; a < xs.length; b = a++) {
            double ex = xs[a] - xs[b], ez = zs[a] - zs[b], l2 = ex * ex + ez * ez;
            double t = l2 < 1e-12 ? 0 : Math.max(0, Math.min(1, ((x - xs[b]) * ex + (z - zs[b]) * ez) / l2));
            best = Math.min(best, Math.hypot(xs[b] + t * ex - x, zs[b] + t * ez - z));
        }
        return best;
    }

    /** The chosen area: where the layout goes, and how far its hub is from the spawn. */
    public static final class Result {
        public final Placement placement;
        public final double hubDistance;

        Result(Placement placement, double hubDistance) {
            this.placement = placement;
            this.hubDistance = hubDistance;
        }
    }

    /**
     * @param local the layout's bounds (its margin included)
     * @param hub   the layout's hub, local
     * @return the free placement whose hub is nearest the spawn, or null when nothing fits
     */
    public Result find(Rectangle2D local, Point2D hub, Point2D spawn) {
        double w = local.getWidth(), h = local.getHeight();
        int wp = (int) Math.ceil(w / metresPerPixel) + 1, hp = (int) Math.ceil(h / metresPerPixel) + 1;
        if (wp > pixels || hp > pixels) return null;
        int[] sum = integral();
        double u = hub.getX() - local.getMinX(), v = hub.getY() - local.getMinY();
        double sx = spawn.getX(), sz = spawn.getY();
        double bestD2 = Double.POSITIVE_INFINITY;
        int bi = -1, bj = -1;
        boolean bfx = false, bfy = false;
        int stride = pixels + 1;
        for (int j = 0; j + hp <= pixels; j++) {
            for (int i = 0; i + wp <= pixels; i++) {
                int free = sum[(j + hp) * stride + i + wp] - sum[j * stride + i + wp] - sum[(j + hp) * stride + i] + sum[j * stride + i];
                if (free != 0) continue;
                double x0 = worldOf(i), z0 = worldOf(j);
                // the hub lies in the rectangle: a rectangle further than the best hub cannot do better
                double ex = Math.max(0, Math.max(x0 - sx, sx - x0 - w)), ez = Math.max(0, Math.max(z0 - sz, sz - z0 - h));
                if (ex * ex + ez * ez >= bestD2) continue;
                for (int f = 0; f < 4; f++) {
                    boolean fx = (f & 1) != 0, fy = (f & 2) != 0;
                    double hx = fx ? x0 + w - u : x0 + u;
                    double hz = fy ? z0 + v : z0 + h - v;
                    double d2 = (hx - sx) * (hx - sx) + (hz - sz) * (hz - sz);
                    if (d2 < bestD2) {
                        bestD2 = d2;
                        bi = i;
                        bj = j;
                        bfx = fx;
                        bfy = fy;
                    }
                }
            }
        }
        if (bi < 0) return null;
        return new Result(new Placement(local, worldOf(bi), worldOf(bj), bfx, bfy), Math.sqrt(bestD2));
    }

    // summed-area table of blocked cells, (pixels + 1)² entries
    private int[] integral() {
        int stride = pixels + 1;
        int[] s = new int[stride * stride];
        for (int j = 0; j < pixels; j++) {
            int row = 0;
            for (int i = 0; i < pixels; i++) {
                row += blocked[j * pixels + i] ? 1 : 0;
                s[(j + 1) * stride + i + 1] = s[j * stride + i + 1] + row;
            }
        }
        return s;
    }
}
