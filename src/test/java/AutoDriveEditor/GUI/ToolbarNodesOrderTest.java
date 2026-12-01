package AutoDriveEditor.GUI;

import AutoDriveEditor.GUI.Buttons.BaseButton;
import AutoDriveEditor.Managers.NodeDragMover;
import org.junit.After;
import org.junit.Before;
import org.junit.Test;

import javax.swing.*;
import java.awt.*;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

import static org.junit.Assert.*;

public class ToolbarNodesOrderTest {

    // select, place nodes and set their type, edit them (move, rotate, merge), delete
    private static final List<String> NODES_ORDER = Arrays.asList(
            "MultiSelectButton", "NodeButton",
            // Edit (once Edit position, in Alignment) joined the Nodes group on 2026-12-02
            "RotateButton", "EditLocationButton", "MergeNodesButton", "DeleteNodeButton");

    // everything about links: draw them, fix them, then curves
    private static final List<String> LINKS_ORDER = Arrays.asList(
            "LinkButton", "DeformPathButton", "FlipDirectionButton", "CutLinkButton", "ManoeuvreButton");

    private JPanel nodePanel;

    @Before
    public void normalMode() {
        SharedToolbar.reset();
        nodePanel = (JPanel) SharedToolbar.byId("MultiSelectButton").getButton().getParent();
    }

    @After
    public void back() {
        SharedToolbar.reset();
    }

    private List<String> panelOrder() { return panelOrder(nodePanel); }

    private static List<String> panelOrder(JPanel panel) {
        List<String> ids = new ArrayList<>();
        for (Component c : panel.getComponents()) {
            BaseButton b = AutoDriveEditor.Managers.ButtonManager.getButton((AbstractButton) c);
            ids.add(b.getButtonID());
        }
        return ids;
    }

    private Point place(String id) {
        nodePanel.setSize(nodePanel.getPreferredSize());
        nodePanel.doLayout();
        return SharedToolbar.byId(id).getButton().getLocation();
    }

    @Test
    public void nodesFollowTheWorkflow() {
        assertEquals(NODES_ORDER, panelOrder());
    }

    @Test
    public void linksHaveTheirOwnGroupWithTheCurves() {
        JPanel links = (JPanel) SharedToolbar.byId("LinkButton").getButton().getParent();
        assertNotSame(nodePanel, links);
        assertEquals(LINKS_ORDER, panelOrder(links));
    }

    @Test
    public void theMoveToolIsGoneAndRotateFollowsNode() {
        Point node = place("NodeButton");
        assertTrue("Rotate sits right after Node", place("RotateButton").x > node.x);
        assertEquals(node.y, place("RotateButton").y);
    }
}
