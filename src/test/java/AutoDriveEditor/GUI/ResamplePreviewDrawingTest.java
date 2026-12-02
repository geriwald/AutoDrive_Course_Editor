package AutoDriveEditor.GUI;

import AutoDriveEditor.AutoDriveEditor;
import AutoDriveEditor.Classes.Util_Classes.NodeSpacing;
import AutoDriveEditor.GUI.Buttons.BaseButton;
import AutoDriveEditor.GUI.Buttons.Toolbar.Nodes.LinkButton;
import AutoDriveEditor.GUI.Buttons.Toolbar.Nodes.MultiSelectButton;
import AutoDriveEditor.GUI.Buttons.Toolbar.Nodes.ResamplePreview;
import AutoDriveEditor.GUI.Buttons.Toolbar.Nodes.SmartTools;
import AutoDriveEditor.GUI.RenderThreads.SelectionHighlight;
import AutoDriveEditor.GUI.Checks.NodeSpeed;
import AutoDriveEditor.GUI.Speed.SpeedView;
import AutoDriveEditor.Managers.MultiSelectManager;
import AutoDriveEditor.Managers.NodeDragMover;
import AutoDriveEditor.RoadNetwork.*;
import AutoDriveEditor.XMLConfig.EditorXML;
import AutoDriveEditor.XMLConfig.ToolSettings;
import org.junit.After;
import org.junit.Before;
import org.junit.Test;

import java.awt.*;
import java.awt.geom.Line2D;
import java.awt.geom.Point2D;
import java.awt.image.BufferedImage;

import static org.junit.Assert.*;

/**
 * The resample preview's look (option P3, Géraud 2026-12-01), as the Deform tool shows its live
 * resample: no selection rings and no "-" badges, the old path dimmed, one accent tick per new
 * node, the old dots on top, the two end anchors left to the map, and an "N -> M nodes" label
 * beside each path that covers no node.
 */
public class ResamplePreviewDrawingTest {

    private RoadMap savedMap;
    private double savedSpacing;
    private MapNode[] n;
    private ResamplePlan plan;

    @Before
    public void setUp() {
        SharedToolbar.get();
        savedMap = MapPanel.roadMap;
        savedSpacing = ToolSettings.getSpacing();
        ToolSettings.setSpacing(NodeSpacing.MAX);
        MapImage.pdaImage = new BufferedImage(2048, 2048, BufferedImage.TYPE_INT_RGB);
        MapPanel.roadMap = new RoadMap();
        MapPanel.zoomLevel = 4;
        MapPanel.nodeSizeScaled = 11;
        MapPanel.nodeSizeScaledHalf = 5.5f;
        AutoDriveEditor.changeManager.clear();
        MultiSelectManager.clearMultiSelection();
        if (AutoDriveEditor.nodeDragMover == null) AutoDriveEditor.nodeDragMover = new NodeDragMover();
        n = new MapNode[20];
        for (int i = 0; i < n.length; i++) {
            double a = Math.toRadians(195 + 150 * i / 19.0);
            n[i] = new MapNode(i + 1, 20 * Math.cos(a), 0, 20 * Math.sin(a), MapNode.NODE_FLAG_REGULAR, false);
            RoadMap.networkNodesList.add(n[i]);
        }
        for (int i = 0; i + 1 < n.length; i++) LinkKinds.set(n[i], n[i + 1], LinkType.ONE_WAY);
        BaseButton select = SharedToolbar.byId("MultiSelectButton");
        select.getButton().setEnabled(true);
        AutoDriveEditor.buttonManager.makeCurrent(select.buttonNode);
        MultiSelectButton.selectPath(n[5], false);
        plan = SmartTools.planFor(new java.util.ArrayList<>(MultiSelectManager.multiSelectList));
        ResamplePreview.mask(plan);
    }

    @After
    public void tearDown() {
        ResamplePreview.mask(null);
        LinkButton.cancelPending();
        MultiSelectManager.clearMultiSelection();
        AutoDriveEditor.buttonManager.deSelectAll();
        SharedToolbar.reset();
        MapPanel.roadMap = savedMap;
        MapImage.pdaImage = null;
        MapPanel.zoomLevel = 1;
        ToolSettings.setSpacing(savedSpacing);
    }

    @Test
    public void selectionRingsAreHiddenDuringThePreviewOnly() {
        assertTrue(n[5].isSelected());
        assertFalse(SelectionHighlight.isShownSelected(true, false));
        ResamplePreview.mask(null);
        assertTrue(SelectionHighlight.isShownSelected(true, false));
    }

    @Test
    public void theMapLeavesTheOldInsideToThePreviewAndKeepsTheAnchors() {
        assertTrue(ResamplePreview.hidesNode(n[5]));
        assertFalse("an end anchor stays a normal node", ResamplePreview.hidesNode(n[0]));
        assertFalse(ResamplePreview.hidesNode(n[19]));
        assertTrue(ResamplePreview.hidesLink(n[0], n[1]));
        assertTrue(ResamplePreview.hidesLink(n[6], n[5]));
        ResamplePreview.mask(null);
        assertFalse(ResamplePreview.hidesNode(n[5]));
        assertFalse(ResamplePreview.hidesLink(n[0], n[1]));
    }

    @Test
    public void oneTickPerNewNodeOneDotPerOldNodeAndNoMinusBadge() {
        ResamplePreview.Layout layout = ResamplePreview.layout(plan);
        assertEquals(plan.createdCount(), layout.ticks.size());
        assertEquals(plan.removedCount(), layout.oldDots.size());
        assertEquals("the minus badges are gone", 0, layout.minusBadges);
        // each tick crosses the new path at its node
        ResamplePlan.Span s = plan.spans.get(0);
        for (int i = 0; i < s.created.size(); i++) {
            double[] q = s.created.get(i);
            Point at = MapPanel.worldPosToScreenPos(q[0], q[2]);
            Line2D tick = layout.ticks.get(i);
            assertEquals(0, new Point2D.Double((tick.getX1() + tick.getX2()) / 2, (tick.getY1() + tick.getY2()) / 2).distance(at), 1.0);
        }
    }

    @Test
    public void eachPathHasACountLabelThatCoversNoNode() {
        ResamplePreview.Layout layout = ResamplePreview.layout(plan);
        assertEquals(1, layout.labels.size());
        ResamplePreview.Label label = layout.labels.get(0);
        assertEquals("18 → " + plan.createdCount() + " nodes", label.text);
        Rectangle box = label.bounds;
        for (MapNode m : n) {
            Point p = MapPanel.worldPosToScreenPos(m.x, m.z);
            assertFalse("the label covers node " + m.id, box.intersects(new Rectangle(p.x - 6, p.y - 6, 12, 12)));
        }
        for (double[] q : plan.spans.get(0).created) {
            Point p = MapPanel.worldPosToScreenPos(q[0], q[2]);
            assertFalse(box.intersects(new Rectangle(p.x - 6, p.y - 6, 12, 12)));
        }
    }

    @Test
    public void drawingPaintsWithoutError() {
        BufferedImage img = new BufferedImage(800, 600, BufferedImage.TYPE_INT_RGB);
        Graphics2D g = img.createGraphics();
        ResamplePreview.drawPlan(g, plan);
        g.dispose();
    }

    @Test
    public void inTheSpeedViewTheNewNodesTakeTheirSpeedColour() {
        boolean saved = EditorXML.bSpeedView;
        EditorXML.bSpeedView = true;
        try {
            ResamplePlan.Span s = plan.spans.get(0);
            double[] turns = ResamplePreview.speedTurns(s);
            assertEquals(s.created.size() + 2, turns.length);
            BufferedImage img = new BufferedImage(4000, 4000, BufferedImage.TYPE_INT_RGB);
            Graphics2D g = img.createGraphics();
            g.translate(2000, 2000);
            ResamplePreview.drawPlan(g, plan);
            g.dispose();
            int checked = 0;
            for (int i = 0; i < s.created.size(); i++) {
                double[] q = s.created.get(i);
                Point at = MapPanel.worldPosToScreenPos(q[0], q[2]);
                int x = at.x + 2000, y = at.y + 2000;
                if (x < 0 || y < 0 || x >= img.getWidth() || y >= img.getHeight()) continue;
                Color expected = SpeedView.colourOf(new NodeSpeed(turns[i + 1]));
                assertEquals("new node " + i, expected, new Color(img.getRGB(x, y)));
                checked++;
            }
            assertTrue(checked > 0);
        } finally {
            EditorXML.bSpeedView = saved;
        }
    }
}
