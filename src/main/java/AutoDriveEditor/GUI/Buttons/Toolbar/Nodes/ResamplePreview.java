package AutoDriveEditor.GUI.Buttons.Toolbar.Nodes;

import AutoDriveEditor.Classes.Curves.AdaptiveSpacing;
import AutoDriveEditor.GUI.Checks.CheckBadges;
import AutoDriveEditor.GUI.MapPanel;
import AutoDriveEditor.Classes.Curves.PreviewTurnBadges;
import AutoDriveEditor.RoadNetwork.MapNode;
import AutoDriveEditor.RoadNetwork.ResamplePlan;

import javax.swing.*;
import java.awt.*;
import java.awt.geom.Point2D;
import java.awt.image.BufferedImage;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

import static AutoDriveEditor.GUI.MapPanel.nodeSizeScaledHalf;
import static AutoDriveEditor.GUI.MapPanel.worldPosToScreenPos;
import static AutoDriveEditor.Locale.LocaleManager.getLocaleString;

/**
 * The preview of a resample plan on the map (option P3, Géraud 2026-12-01), as the Deform tool
 * shows its live resample: the old path dimmed, one tick per new node, a count label per path.
 * While a plan is shown ({@link #mask}), the map leaves the old nodes and links to {@link #drawPlan}
 * and hides the selection rings.
 */
public final class ResamplePreview {

    private ResamplePreview() {}

    /**
     * The speed view's turn at every node of a span once resampled, its anchors included, in the
     * order of {@link ResamplePlan.Span#chain}: measured forwards, without the old nodes that go.
     */
    public static double[] speedTurns(ResamplePlan.Span s) {
        List<Point2D> chain = new ArrayList<>(s.chain());
        if (!s.forward) java.util.Collections.reverse(chain);
        java.util.Set<MapNode> gone = java.util.Collections.newSetFromMap(new java.util.IdentityHashMap<>());
        gone.addAll(s.removed);
        MapNode from = s.forward ? s.first : s.last, to = s.forward ? s.last : s.first;
        double[] turns = AutoDriveEditor.GUI.Speed.PreviewSpeeds.turns(chain, from, to, s.type, gone);
        if (!s.forward) {
            for (int i = 0, j = turns.length - 1; i < j; i++, j--) {
                double t = turns[i];
                turns[i] = turns[j];
                turns[j] = t;
            }
        }
        return turns;
    }

    // the turn at each new node of a span (the chain's inner points)
    static double[] turns(List<Point2D> chain) {
        if (chain.size() < 3) return new double[0];
        double[] turns = new double[chain.size() - 2];
        for (int i = 1; i + 1 < chain.size(); i++) turns[i - 1] = AdaptiveSpacing.turnDegrees(chain.get(i - 1), chain.get(i), chain.get(i + 1));
        return turns;
    }

    //
    // what the map leaves to the preview (read by the render threads)
    //

    private static volatile java.util.Set<MapNode> hiddenNodes = Collections.emptySet();
    private static volatile java.util.Map<MapNode, java.util.Set<MapNode>> hiddenLinks = Collections.emptyMap();
    private static volatile boolean hidesSelection;

    /** Shows a plan's old nodes and links through the preview instead of the map; null hands them back. */
    public static void mask(ResamplePlan p) {
        java.util.Set<MapNode> nodes = Collections.newSetFromMap(new java.util.IdentityHashMap<>());
        java.util.Map<MapNode, java.util.Set<MapNode>> links = new java.util.IdentityHashMap<>();
        if (p != null) {
            for (ResamplePlan.Span s : p.spans) {
                nodes.addAll(s.removed);
                List<MapNode> old = oldChain(s);
                for (int i = 0; i + 1 < old.size(); i++) {
                    links.computeIfAbsent(old.get(i), k -> Collections.newSetFromMap(new java.util.IdentityHashMap<>())).add(old.get(i + 1));
                    links.computeIfAbsent(old.get(i + 1), k -> Collections.newSetFromMap(new java.util.IdentityHashMap<>())).add(old.get(i));
                }
            }
        }
        hiddenNodes = nodes;
        hiddenLinks = links;
        hidesSelection = p != null;
    }

    private static List<MapNode> oldChain(ResamplePlan.Span s) {
        List<MapNode> old = new ArrayList<>(s.removed.size() + 2);
        old.add(s.first);
        old.addAll(s.removed);
        old.add(s.last);
        return old;
    }

    /** True for an old node the preview draws itself (dimmed): the map skips it. */
    public static boolean hidesNode(MapNode node) { return hiddenNodes.contains(node); }

    /** True for an old link the preview draws itself (dimmed), in either direction: the map skips it. */
    public static boolean hidesLink(MapNode a, MapNode b) {
        java.util.Set<MapNode> other = hiddenLinks.get(a);
        return other != null && other.contains(b);
    }

    /** True while the preview is shown: the selection rings would hide the old and the new nodes. */
    public static boolean hidesSelection() { return hidesSelection; }

    //
    // drawing (option P3, Géraud 2026-12-01)
    //

    /** A count label beside a path: its text and its screen box. */
    public static final class Label {
        public final String text;
        public final Rectangle bounds;

        Label(String text, Rectangle bounds) {
            this.text = text;
            this.bounds = bounds;
        }
    }

    /** Where the preview draws, in screen positions: computed apart from the painting so it can be tested. */
    public static final class Layout {
        /** The old paths, dimmed, one polyline per span from anchor to anchor. */
        public final List<List<Point2D>> oldPaths = new ArrayList<>();
        /** One grey dot per old node that goes. */
        public final List<Point2D> oldDots = new ArrayList<>();
        /** One accent tick across the path per new node, in order. */
        public final List<java.awt.geom.Line2D> ticks = new ArrayList<>();
        public final List<Label> labels = new ArrayList<>();
        /** Always 0: the old nodes are dimmed, no longer marked with a "-" badge. */
        public final int minusBadges = 0;
    }

    private static final Font LABEL_FONT = new Font(Font.SANS_SERIF, Font.BOLD, 12);
    private static final int LABEL_PAD = 7, LABEL_H = 20;

    static double tickHalf() { return Math.max(5, MapPanel.nodeSizeScaled * 0.7); }

    /** The label text of one span: "18 → 39 nodes". */
    public static String spanLabel(ResamplePlan.Span s) {
        return getLocaleString("toolbar_resample_span_label")
                .replace("{old}", String.valueOf(s.removed.size()))
                .replace("{new}", String.valueOf(s.created.size()));
    }

    public static Layout layout(ResamplePlan p) {
        Layout layout = new Layout();
        if (p == null) return layout;
        FontMetrics fm = new BufferedImage(1, 1, BufferedImage.TYPE_INT_ARGB).createGraphics().getFontMetrics(LABEL_FONT);
        double half = tickHalf();
        for (ResamplePlan.Span s : p.spans) {
            List<Point2D> old = new ArrayList<>();
            for (MapNode m : oldChain(s)) old.add(worldPosToScreenPos(m.x, m.z));
            layout.oldPaths.add(old);
            for (int i = 1; i + 1 < old.size(); i++) layout.oldDots.add(old.get(i));
            List<Point2D> chain = new ArrayList<>();
            for (Point2D q : s.chain()) chain.add(worldPosToScreenPos(q.getX(), q.getY()));
            for (int i = 1; i + 1 < chain.size(); i++) {
                Point2D n = normal(chain.get(i - 1), chain.get(i + 1));
                Point2D at = chain.get(i);
                layout.ticks.add(new java.awt.geom.Line2D.Double(at.getX() + n.getX() * half, at.getY() + n.getY() * half,
                        at.getX() - n.getX() * half, at.getY() - n.getY() * half));
            }
            layout.labels.add(label(spanLabel(s), chain, old, fm, half));
        }
        return layout;
    }

    // the unit normal of the direction a -> b, or (0, -1) for a zero-length direction
    private static Point2D normal(Point2D a, Point2D b) {
        double dx = b.getX() - a.getX(), dy = b.getY() - a.getY(), len = Math.hypot(dx, dy);
        return len < 1e-9 ? new Point2D.Double(0, -1) : new Point2D.Double(-dy / len, dx / len);
    }

    // beside the middle of the new path, on the outside of its bend, pushed away until it covers no node
    private static Label label(String text, List<Point2D> chain, List<Point2D> old, FontMetrics fm, double half) {
        int w = fm.stringWidth(text) + 2 * LABEL_PAD;
        int mid = chain.size() / 2;
        Point2D at = chain.get(mid);
        Point2D n = normal(chain.get(Math.max(0, mid - 1)), chain.get(Math.min(chain.size() - 1, mid + 1)));
        // the outside of the bend: away from the middle of the chord
        Point2D a = chain.get(0), b = chain.get(chain.size() - 1);
        double cx = (a.getX() + b.getX()) / 2 - at.getX(), cy = (a.getY() + b.getY()) / 2 - at.getY();
        if (cx * n.getX() + cy * n.getY() > 0) n = new Point2D.Double(-n.getX(), -n.getY());
        List<Point2D> nodes = new ArrayList<>(chain);
        nodes.addAll(old);
        double nodeHalf = Math.max(6, MapPanel.nodeSizeScaledHalf + 2);
        Rectangle box = null;
        for (double d = half + 8; d < half + 400; d += 4) {
            double x = at.getX() + n.getX() * (d + w / 2.0 * Math.abs(n.getX())), y = at.getY() + n.getY() * (d + LABEL_H / 2.0 * Math.abs(n.getY()));
            box = new Rectangle((int) Math.round(x - w / 2.0), (int) Math.round(y - LABEL_H / 2.0), w, LABEL_H);
            boolean free = true;
            for (Point2D p : nodes) {
                if (box.intersects(p.getX() - nodeHalf, p.getY() - nodeHalf, 2 * nodeHalf, 2 * nodeHalf)) {
                    free = false;
                    break;
                }
            }
            if (free) break;
        }
        return new Label(text, box);
    }

    /**
     * The old path and its nodes dimmed grey, one accent tick across the path per new node, the
     * old dots on top, a count label beside each path, and the Speed badge where AutoDrive will
     * still brake; nothing for null. The end anchors stay normal nodes, drawn by the map.
     */
    public static void drawPlan(Graphics g, ResamplePlan p) {
        if (p == null) return;
        Layout layout = layout(p);
        Graphics2D g2 = (Graphics2D) g.create();
        g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        g2.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
        int ns = (int) Math.round(MapPanel.nodeSizeScaled);
        g2.setColor(new Color(70, 70, 70, 170));
        g2.setStroke(new BasicStroke(Math.max(2f, ns / 3f), BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
        for (List<Point2D> old : layout.oldPaths) {
            for (int i = 0; i + 1 < old.size(); i++) g2.draw(new java.awt.geom.Line2D.Double(old.get(i), old.get(i + 1)));
        }
        Color accent = UIManager.getColor("Component.accentColor");
        if (accent == null) accent = new Color(0x3574f0);
        Stroke edge = new BasicStroke(4.5f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND);
        Stroke core = new BasicStroke(2.4f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND);
        // the speed view marks the new nodes with their speed dots instead of ticks
        boolean speedView = AutoDriveEditor.GUI.Speed.SpeedView.isOn();
        for (java.awt.geom.Line2D tick : speedView ? java.util.Collections.<java.awt.geom.Line2D>emptyList() : layout.ticks) {
            g2.setStroke(edge);
            g2.setColor(new Color(20, 20, 20, 170));
            g2.draw(tick);
            g2.setStroke(core);
            g2.setColor(accent.brighter());
            g2.draw(tick);
        }
        int d = Math.max(4, (int) Math.round(ns * 0.75));
        for (Point2D q : layout.oldDots) {
            g2.setColor(new Color(60, 60, 60, 200));
            g2.fill(new java.awt.geom.Ellipse2D.Double(q.getX() - d / 2.0 - 1, q.getY() - d / 2.0 - 1, d + 2, d + 2));
            g2.setColor(new Color(170, 170, 170));
            g2.fill(new java.awt.geom.Ellipse2D.Double(q.getX() - d / 2.0, q.getY() - d / 2.0, d, d));
        }
        if (speedView) {
            for (ResamplePlan.Span s : p.spans) {
                double[] speedTurns = speedTurns(s);
                List<Point2D> chain = s.chain();
                for (int i = 0; i < chain.size(); i++) {
                    LinkButton.drawSpeedDot(g2, worldPosToScreenPos(chain.get(i).getX(), chain.get(i).getY()), speedTurns[i]);
                }
            }
        }
        for (ResamplePlan.Span s : p.spans) {
            List<Point2D> chain = s.chain();
            double[] turns = turns(chain);
            for (int i = 0; i < turns.length; i++) {
                CheckBadges.Badge badge = PreviewTurnBadges.badgeFor(turns[i]);
                if (badge == null) continue;
                Point at = worldPosToScreenPos(chain.get(i + 1).getX(), chain.get(i + 1).getY());
                CheckBadges.draw(g2, at.x, at.y, nodeSizeScaledHalf, badge.glyph, badge.severity, badge.count, false);
            }
        }
        // dark pill, white text: readable on any ground
        g2.setFont(LABEL_FONT);
        FontMetrics fm = g2.getFontMetrics();
        for (Label label : layout.labels) {
            Rectangle r = label.bounds;
            g2.setColor(new Color(30, 31, 34, 230));
            g2.fillRoundRect(r.x, r.y, r.width, r.height, 10, 10);
            g2.setColor(Color.WHITE);
            g2.drawString(label.text, r.x + LABEL_PAD, r.y + (r.height - fm.getHeight()) / 2 + fm.getAscent());
        }
        g2.dispose();
    }
}
