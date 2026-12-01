package AutoDriveEditor.GUI.Buttons.Toolbar.Nodes;

import AutoDriveEditor.Managers.ShortcutManager;
import AutoDriveEditor.GUI.Help.GestureRow;
import AutoDriveEditor.GUI.Help.ToolControls;
import AutoDriveEditor.Classes.UI_Components.ScaleAnimIcon;
import AutoDriveEditor.GUI.Buttons.BaseButton;
import AutoDriveEditor.RoadNetwork.MapNode;

import javax.swing.*;
import java.awt.event.MouseEvent;

import static AutoDriveEditor.AutoDriveEditor.getMapPanel;
import static AutoDriveEditor.GUI.MapPanel.getNodeAtScreenPosition;
import static AutoDriveEditor.Locale.LocaleManager.getLocaleString;
import static AutoDriveEditor.Managers.IconManager.*;
import static AutoDriveEditor.Managers.MultiSelectManager.*;

public class MultiSelectButton extends BaseButton {

    public static final String STATE_EMPTY = ToolControls.STATE_EMPTY, STATE_SELECTED = ToolControls.STATE_SELECTED;

    @Override
    public ToolControls controls() {
        // the selection rows are shared with the tools that work on a selection (ToolControls.onSelection)
        java.util.List<GestureRow> selection = ToolControls.selectionRows();
        String area = selection.get(0).meaningKey, clear = selection.get(1).meaningKey, esc = selection.get(2).meaningKey;
        ToolControls.Builder b = ToolControls.builder()
                .row(new GestureRow(GestureRow.Mouse.LEFT_CLICK, "controls_select_click"))
                .row(selection.get(0))
                .row(ToolControls.moveRow());
        boolean middlePans = AutoDriveEditor.GUI.Help.MouseControls.middlePans(AutoDriveEditor.XMLConfig.EditorXML.bMiddleMouseMove);
        if (middlePans) b.row(new GestureRow(GestureRow.Mouse.MIDDLE_DRAG, "help_mouse_pan"));
        return b.row(new GestureRow(GestureRow.Mouse.WHEEL, "help_mouse_wheel_zoom"))
                .row(selection.get(1))
                .row(selection.get(2))
                .row(GestureRow.keys("controls_delete_key", "Delete"))
                .state(STATE_EMPTY, "controls_select_click", area, ToolControls.moveRow().meaningKey)
                .state(STATE_SELECTED, "controls_select_click", area, ToolControls.moveRow().meaningKey,
                        clear, esc, "controls_delete_key")
                .stateFrom(ToolControls::selectionState)
                .build();
    }

    @Override
    public String getButtonID() { return "MultiSelectButton"; }

    @Override
    public String getButtonAction() { return "ActionButton"; }

    @Override
    public String getButtonPanel() { return "Nodes"; }

    @Override
    public String getInfoText() { return getLocaleString("toolbar_nodes_select_infotext"); }

    @Override
    public Boolean useMultiSelection() { return true; }

    @Override
    public Boolean usePanelEdgeScrolling() { return true; }

    public MultiSelectButton(JPanel panel) {
        // one fixed icon: a toolbar icon never follows the tool's settings (spec 3.1)
        ScaleAnimIcon icon = createScaleAnimIcon(SELECTION_ICON, false);
        button = createAnimToggleButton(icon, panel, null, null, false, false, this);
        // the shape is chosen in the Tool panel; the saved choice applies at once
        setUseRectangularSelection(AutoDriveEditor.XMLConfig.EditorXML.bUseRectangularSelection);
    }

    @Override
    public JComponent createToolOptions() { return new AutoDriveEditor.GUI.ToolPanel.SelectOptionsPage(() -> {}); }

    @Override
    public void mousePressed(MouseEvent e) {
        MapNode selectedNode = getNodeAtScreenPosition(e.getX(), e.getY());
        if (selectedNode != null ) {
            if (selectedNode.isSelectable()) {
                if (!multiSelectList.contains(selectedNode)) {
                    addToMultiSelectList(selectedNode);
                    selectedNode.setSelected(true);
                } else {
                    removeFromMultiSelectList(selectedNode);
                    selectedNode.setSelected(false);
                }
                getMapPanel().repaint();
            }
        }
    }

    @Override
    protected ShortcutManager.ShortcutID toolTipShortcut() { return ShortcutManager.ShortcutID.SELECT_SHORTCUT; }
}
