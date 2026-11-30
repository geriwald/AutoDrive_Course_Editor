package AutoDriveEditor.GUI;

import AutoDriveEditor.GUI.Buttons.BaseButton;
import AutoDriveEditor.Managers.GameControlsManager;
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

    // select, place nodes and set their priority, connect them, fix connections, edit nodes, delete
    private static final List<String> NODES_ORDER = Arrays.asList(
            "MultiSelectButton",
            "AddPrimaryNodeButton", "AddSecondaryNodeButton", "SwapNodePriorityButton",
            "NormalConnectionButton", "DualConnectionButton", "ReverseConnectionButton",
            "CycleConnectionTypeButton", "FlipDirectionButton",
            "MoveNodeButton", "RotateButton",
            "DeleteNodeButton");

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

    private List<String> panelOrder() {
        List<String> ids = new ArrayList<>();
        for (Component c : nodePanel.getComponents()) {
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
    public void hidingMoveInGameControlsModeOnlyShiftsTheLastRow() {
        List<Point> before = new ArrayList<>();
        for (String id : NODES_ORDER.subList(0, 8)) before.add(place(id));
        GameControlsManager.setGameControls(true);
        for (int i = 0; i < 8; i++) assertEquals(NODES_ORDER.get(i), before.get(i), place(NODES_ORDER.get(i)));
        assertEquals(before.get(0).y, before.get(3).y);
        assertNotEquals(before.get(3).y, before.get(4).y);
    }
}
