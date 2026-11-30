package AutoDriveEditor.GUI.Labels;

import java.awt.geom.Point2D;
import java.awt.geom.Rectangle2D;
import java.util.List;

/**
 * Pure geometry for the labels drawn on the map (marker names, debug text and
 * the node hover box). Kept free of Graphics so it can be unit tested.
 */
public final class MapLabelLayout {

    public static final double CHIP_PAD_X = 4;
    public static final double CHIP_PAD_Y = 1;
    // distance between the marker pin centre and the label edge
    public static final double PIN_GAP = 11;
    // distance between the hovered node edge and the hover box
    public static final double HOVER_GAP = 4;

    private MapLabelLayout() {}

    public static double chipWidth(double textWidth) {
        return textWidth + 2 * CHIP_PAD_X;
    }

    // space between a leading icon (the parking badge) and the text
    public static final double ICON_GAP = 3;
    // marker_icon.svg: the pin tip sits 7.23 units below the centre of its 20-unit viewBox
    public static final double PIN_TIP_RATIO = 7.229 / 20;

    public static double chipWidth(double textWidth, double iconWidth) {
        return iconWidth > 0 ? chipWidth(textWidth) + iconWidth + ICON_GAP : chipWidth(textWidth);
    }

    public static Rectangle2D chipIconBounds(Rectangle2D chip, double iconSize) {
        return new Rectangle2D.Double(chip.getX() + CHIP_PAD_X, chip.getCenterY() - iconSize / 2, iconSize, iconSize);
    }

    /** Centre of the marker pin icon so that its tip touches the top edge of the node, whatever the zoom. */
    public static Point2D markerPinCentre(double nodeX, double nodeY, double iconSize, double nodeHalf) {
        return new Point2D.Double(nodeX, nodeY - nodeHalf - iconSize * PIN_TIP_RATIO);
    }

    public static double chipHeight(double ascent, double descent) {
        return ascent + descent + 2 * CHIP_PAD_Y;
    }

    public static Rectangle2D markerLabelBounds(double pinX, double pinY, double w, double h, boolean left) {
        double x = left ? pinX - PIN_GAP - w : pinX + PIN_GAP;
        return new Rectangle2D.Double(x, pinY - h / 2, w, h);
    }

    /**
     * Places a marker label to the right of its pin, or to the left when the right
     * side would overlap a label already placed in this frame. When both sides
     * overlap, the right side wins. The chosen bounds are appended to placed.
     */
    public static Rectangle2D placeMarkerLabel(double pinX, double pinY, double w, double h, List<Rectangle2D> placed) {
        Rectangle2D right = markerLabelBounds(pinX, pinY, w, h, false);
        Rectangle2D chosen = right;
        if (overlapsAny(right, placed)) {
            Rectangle2D left = markerLabelBounds(pinX, pinY, w, h, true);
            if (!overlapsAny(left, placed)) chosen = left;
        }
        placed.add(chosen);
        return chosen;
    }

    private static boolean overlapsAny(Rectangle2D r, List<Rectangle2D> placed) {
        for (Rectangle2D p : placed) {
            if (r.intersects(p)) return true;
        }
        return false;
    }

    public static Rectangle2D centredLabelBounds(double cx, double cy, double w, double h) {
        return new Rectangle2D.Double(cx - w / 2, cy - h / 2, w, h);
    }

    /** Hover box to the right of the node, vertically centred on it, kept inside the panel. */
    public static Rectangle2D hoverBoxBounds(double nodeX, double nodeY, double nodeHalf, double w, double h, double panelW, double panelH) {
        double x = nodeX + nodeHalf + HOVER_GAP;
        double y = nodeY - h / 2;
        x = Math.max(0, Math.min(x, panelW - w));
        y = Math.max(0, Math.min(y, panelH - h));
        return new Rectangle2D.Double(x, y, w, h);
    }

    /**
     * Hover box that avoids the labels drawn in this frame: right of the node, else left,
     * below, above; when every place overlaps a label, the least covered one.
     */
    public static Rectangle2D hoverBoxBounds(double nodeX, double nodeY, double nodeHalf, double w, double h, double panelW, double panelH, List<Rectangle2D> avoid) {
        double gap = nodeHalf + HOVER_GAP;
        double[][] places = {
                {nodeX + gap, nodeY - h / 2},
                {nodeX - gap - w, nodeY - h / 2},
                {nodeX - w / 2, nodeY + gap},
                {nodeX - w / 2, nodeY - gap - h}};
        Rectangle2D best = null;
        double bestCover = Double.MAX_VALUE;
        for (double[] place : places) {
            double x = Math.max(0, Math.min(place[0], panelW - w));
            double y = Math.max(0, Math.min(place[1], panelH - h));
            Rectangle2D box = new Rectangle2D.Double(x, y, w, h);
            double cover = 0;
            for (Rectangle2D label : avoid) {
                Rectangle2D inter = box.createIntersection(label);
                if (!inter.isEmpty()) cover += inter.getWidth() * inter.getHeight();
            }
            if (cover == 0) return box;
            if (cover < bestCover) {
                bestCover = cover;
                best = box;
            }
        }
        return best;
    }

    /**
     * Splits a hover line into a header and a value, so the header can be drawn
     * muted and the value bold: "X: 12.5" gives {"X:", "12.5"}, "Node ID 10454"
     * gives {"Node ID", "10454"}. Text without either shape comes back whole.
     */
    public static String[] splitLabelValue(String text) {
        int colon = text.indexOf(": ");
        if (colon > 0) {
            return new String[]{text.substring(0, colon + 1), text.substring(colon + 2)};
        }
        int space = text.lastIndexOf(' ');
        if (space > 0 && space < text.length() - 1) {
            String head = text.substring(0, space);
            String tail = text.substring(space + 1);
            if (!head.isBlank() && tail.chars().allMatch(Character::isDigit)) {
                return new String[]{head, tail};
            }
        }
        return new String[]{text};
    }

    /** Clickable box of a marker pin: its drawn width, from the top of the head down to the tip. */
    public static Rectangle2D pinHitBounds(double pinCentreX, double pinCentreY, double iconSize) {
        double halfWidth = iconSize * 0.3;
        double top = pinCentreY - iconSize * 0.45;
        return new Rectangle2D.Double(pinCentreX - halfWidth, top, 2 * halfWidth, pinCentreY + iconSize * PIN_TIP_RATIO - top);
    }

    /** The marker whose pin or label contains the point, the last drawn one first, or null. */
    public static <T> T markerAt(List<MarkerHit<T>> hits, double x, double y) {
        for (int i = hits.size() - 1; i >= 0; i--) {
            MarkerHit<T> hit = hits.get(i);
            if ((hit.pin != null && hit.pin.contains(x, y)) || (hit.label != null && hit.label.contains(x, y))) return hit.target;
        }
        return null;
    }

    /** Text shown after a destination name for its group; nothing for AutoDrive's default group "All". */
    public static String groupSuffix(String group) {
        return group == null || group.isEmpty() || group.equals("All") ? "" : "  " + group;
    }
}
