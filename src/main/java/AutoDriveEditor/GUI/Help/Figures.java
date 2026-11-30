package AutoDriveEditor.GUI.Help;

import AutoDriveEditor.Classes.Util_Classes.ColourUtils;
import AutoDriveEditor.Classes.Util_Classes.NodeSpacing;
import AutoDriveEditor.GUI.RenderThreads.ConnectionDrawThread;
import AutoDriveEditor.GUI.SpacingOverlay;
import com.formdev.flatlaf.extras.FlatSVGIcon;

import javax.swing.*;
import java.awt.*;
import java.awt.geom.RoundRectangle2D;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;

import static AutoDriveEditor.Managers.IconManager.*;
import static AutoDriveEditor.XMLConfig.EditorXML.*;

/**
 * Small illustrations for the Help panel, named in the guide texts as {figure:name} on a line
 * of their own. They draw with the map's own node icon, colours and arrows.
 */
public final class Figures {

    public static final List<String> NAMES = Collections.unmodifiableList(Arrays.asList("line_preview"));

    private Figures() {}

    /** @return the figure, or null for an unknown name */
    public static JComponent create(String name) {
        if ("line_preview".equals(name)) return new LinePreview();
        return null;
    }

    /**
     * A line being drawn, as LinearLine.drawToScreen() shows it: the start node, the intermediate
     * nodes and arrows at 55 % opacity, and the spacing pill of SpacingOverlay at the pointer as it
     * appears for a moment after Ctrl + wheel.
     */
    static final class LinePreview extends JComponent {
        @Override public Dimension getPreferredSize() { return new Dimension(236, 64); }

        @Override
        protected void paintComponent(Graphics g) {
            Graphics2D g2 = (Graphics2D) g.create();
            g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            g2.setColor(LegendSymbols.TILE);
            g2.fill(new RoundRectangle2D.Float(0, 0, getWidth(), getHeight(), 8, 8));
            int node = 11, cy = 22, x0 = 14, step = 40, count = 4;
            Polygon p = new Polygon();
            Graphics2D preview = (Graphics2D) g2.create();
            preview.setComposite(AlphaComposite.SrcOver.derive(0.55f));
            preview.setColor(colourConnectRegular);
            for (int i = 0; i < count; i++) {
                ConnectionDrawThread.drawConnection(preview, p, x0 + i * step, cy, x0 + (i + 1) * step, cy, false, node, node * 1.4, bFilledArrows);
            }
            preview.setColor(ColourUtils.lighten(colourNodeRegular, 50));
            for (int i = 1; i <= count; i++) preview.fillArc(x0 + i * step - node / 2, cy - node / 2, node, node, 0, 360);
            preview.dispose();
            FlatSVGIcon start = getSVGIcon(NODE_ICON, 20, 20);
            if (start != null) {
                addColourFilter(start, new Color(128, 128, 128), colourNodeRegular);
                g2.drawImage(getSVGBufferImage(start, node, node, null), x0 - node / 2, cy - node / 2, null);
            }
            int px = x0 + count * step, py = cy;
            Polygon arrow = new Polygon(new int[]{px, px, px + 3, px + 5, px + 7, px + 5, px + 8}, new int[]{py, py + 11, py + 8, py + 12, py + 11, py + 7, py + 7}, 7);
            g2.setColor(Color.WHITE);
            g2.fill(arrow);
            g2.setColor(Color.BLACK);
            g2.draw(arrow);
            SpacingOverlay.draw(g2, NodeSpacing.format(linearLineNodeDistance), px - 44, py - 6);
            g2.dispose();
        }
    }
}
