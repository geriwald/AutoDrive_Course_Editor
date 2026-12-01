package AutoDriveEditor.GUI.Buttons.Toolbar.Nodes;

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
    public String buildToolTip() {
        return getLocaleString("toolbar_nodes_select_name_tooltip");
    }
}
