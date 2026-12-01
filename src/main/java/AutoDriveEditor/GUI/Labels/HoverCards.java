package AutoDriveEditor.GUI.Labels;

import AutoDriveEditor.GUI.Checks.CheckBadges;
import AutoDriveEditor.GUI.Checks.CheckStatus;
import AutoDriveEditor.GUI.Labels.MapLabelRenderer.HoverRow;
import AutoDriveEditor.GUI.Labels.MapLabelRenderer.Segment;
import AutoDriveEditor.GUI.ToolPanel.CardGlyphs;
import AutoDriveEditor.GUI.ToolPanel.OptionCard;
import AutoDriveEditor.RoadNetwork.MapNode;

import java.awt.*;
import java.awt.image.BufferedImage;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Function;
import java.util.function.IntFunction;

/**
 * The rows of the map hover boxes. A node's: its type with the option card's node icon, its
 * destination, its ID, then every finding of the checks led by the check's K4 icon. The text
 * comes from the locale through {@code text}, so the rows can be built without the editor.
 */
public final class HoverCards {

    private HoverCards() {}

    /** One finding of the checks, as the hover box tells it: its check's glyph, status and locale text. */
    public static final class Finding {
        public final CheckBadges.Glyph glyph;
        public final CheckStatus severity;
        public final String key;
        public final Object[] args;

        public Finding(CheckBadges.Glyph glyph, CheckStatus severity, String key, Object... args) {
            this.glyph = glyph;
            this.severity = severity;
            this.key = key;
            this.args = args;
        }
    }

    /** One row per finding, each led by its check's icon; the first starts a section, with a rule above it. */
    public static List<HoverRow> findingRows(List<Finding> findings, Function<String, String> text) {
        List<HoverRow> rows = new ArrayList<>();
        for (int i = 0; i < findings.size(); i++) {
            Finding f = findings.get(i);
            rows.add(new HoverRow(i == 0, null, size -> CheckBadges.inlineImage(f.glyph, f.severity, size),
                    MapLabelRenderer.hoverSegments(String.format(text.apply(f.key), f.args), false)));
        }
        return rows;
    }

    /**
     * The card of a node: nothing for an editor-only node (a curve's control point).
     *
     * @param parkingIcon whether a parking destination shows its P badge before its name
     */
    public static List<HoverRow> nodeRows(MapNode node, List<Finding> findings, Function<String, String> text, boolean parkingIcon) {
        return nodeRows(node, findings, text, parkingIcon, null);
    }

    /** @param afterId a row told right after the ID (the speed view's), or null */
    public static List<HoverRow> nodeRows(MapNode node, List<Finding> findings, Function<String, String> text, boolean parkingIcon, HoverRow afterId) {
        List<HoverRow> rows = new ArrayList<>();
        if (!node.isMapNode()) return rows;
        boolean main = !MapNode.isSubprio(node.flag);
        rows.add(new HoverRow(true, null, glyph(CardGlyphs.node(main)),
                Segment.strong(text.apply(main ? "hover_node_main" : "hover_node_secondary"))));
        if (node.hasMapMarker() && node.getMarkerName() != null) {
            rows.add(new HoverRow(false, null, node.isParkDestination() && parkingIcon,
                    Segment.strong(node.getMarkerName()), Segment.muted(MapLabelLayout.groupSuffix(node.getMarkerGroup()))));
        }
        if (node.isParkDestination()) {
            rows.add(new HoverRow(false, null, MapLabelRenderer.hoverSegments("Park Destination " + node.getParkingID(), false)));
        }
        rows.add(new HoverRow(false, null, MapLabelRenderer.hoverSegments(String.format(text.apply("hover_id"), node.id), false)));
        if (afterId != null) rows.add(afterId);
        List<Finding> all = new ArrayList<>(findings);
        // the old Y = -1 mark, told like the heights check does, before the checks have run or without a heightmap
        if (node.y == -1 && all.stream().noneMatch(f -> f.key.equals("finding_height_minus_one"))) {
            all.add(0, new Finding(CheckBadges.Glyph.HEIGHTS, CheckStatus.WARNING, "finding_height_minus_one"));
        }
        rows.addAll(findingRows(all, text));
        return rows;
    }

    /** An option card glyph as a row icon: its 32 x 20 box scaled to the text height. */
    public static IntFunction<Image> glyph(OptionCard.Glyph glyph) {
        return size -> {
            int w = Math.max(1, Math.round(size * (float) OptionCard.Glyph.WIDTH / OptionCard.Glyph.HEIGHT));
            BufferedImage img = new BufferedImage(w, size, BufferedImage.TYPE_INT_ARGB);
            Graphics2D g = img.createGraphics();
            g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            g.setRenderingHint(RenderingHints.KEY_STROKE_CONTROL, RenderingHints.VALUE_STROKE_PURE);
            g.scale((double) w / OptionCard.Glyph.WIDTH, (double) size / OptionCard.Glyph.HEIGHT);
            glyph.paint(g, new Color(30, 30, 30), false);
            g.dispose();
            return img;
        };
    }
}
