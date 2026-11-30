package AutoDriveEditor.GUI.Buttons.ActionBar.ConfigPanel;

import AutoDriveEditor.Classes.UI_Components.DropdownToggleButton;
import AutoDriveEditor.Classes.UI_Components.PopoutJPanel;
import AutoDriveEditor.Classes.UI_Components.ScaleAnimIcon;
import AutoDriveEditor.GUI.Buttons.OptionsBaseButton;
import AutoDriveEditor.Managers.PopupManager;

import javax.swing.*;
import java.awt.event.ActionEvent;

import static AutoDriveEditor.AutoDriveEditor.getMapPanel;
import static AutoDriveEditor.Locale.LocaleManager.getLocaleString;
import static AutoDriveEditor.Managers.IconManager.*;
import static AutoDriveEditor.XMLConfig.EditorXML.bNodeSnapAcquisition;
import static AutoDriveEditor.XMLConfig.EditorXML.bNodeSnapAxisAlignment;
import static AutoDriveEditor.XMLConfig.EditorXML.bNodeSnapEnabled;
import static javax.swing.JLayeredPane.POPUP_LAYER;

/**
 * Toggles snapping to existing nodes ("magnetism") while moving and adding nodes.
 * Independent of grid snapping: when both are on, a node target in range wins.
 * Its dropdown holds the options of the snapping.
 */
public class NodeSnapButton extends OptionsBaseButton {

    private PopoutJPanel snapPopoutJPanel;

    @Override
    public String getButtonID() { return "NodeSnapButton"; }

    @Override
    public String getButtonAction() { return "ActionBarButton"; }

    @Override
    public String getButtonPanel() { return "ActionBar"; }

    @Override
    public void actionPerformed(ActionEvent e) {
        super.actionPerformed(e);
        if (e.getSource() != button) return;
        bNodeSnapEnabled = !bNodeSnapEnabled;
        setSelected(bNodeSnapEnabled);
        updateTooltip();
        forceShowToolTip(button);
        getMapPanel().repaint();
    }

    public NodeSnapButton(JPanel panel) {
        ScaleAnimIcon animNodeSnapIcon = createToggleScalingAnimatedIcon(NODE_SNAP_OFF_ICON, NODE_SNAP_ON_ICON, bNodeSnapEnabled, 20, 20, 1.0f, .25f, 100);
        button = createAnimDropdownToggleButton(animNodeSnapIcon, panel, null, null, bNodeSnapEnabled, false, this);
        createPopupPanel();
        ((DropdownToggleButton) button).addDropdownButtonListener(event -> {
            if (snapPopoutJPanel.isVisible()) {
                PopupManager.hidePopupPanel(button);
            } else {
                PopupManager.showPopupPanel(button);
            }
        });
    }

    private void createPopupPanel() {
        snapPopoutJPanel = PopupManager.makePopupPanel(button, ""); // no title: the first line says what it switches
        snapPopoutJPanel.add(createToggleMirror("actionbar_options_node_snap_toggle"), "span, wrap");

        JCheckBox axisAlignment = new JCheckBox(getLocaleString("actionbar_options_node_snap_axis_alignment"), bNodeSnapAxisAlignment);
        axisAlignment.setToolTipText(getLocaleString("actionbar_options_node_snap_axis_alignment_tooltip"));
        axisAlignment.setOpaque(false);
        axisAlignment.addActionListener(e -> bNodeSnapAxisAlignment = axisAlignment.isSelected());
        snapPopoutJPanel.add(axisAlignment, "span, wrap");

        JCheckBox acquisition = new JCheckBox(getLocaleString("actionbar_options_node_snap_acquisition"), bNodeSnapAcquisition);
        acquisition.setToolTipText(getLocaleString("actionbar_options_node_snap_acquisition_tooltip"));
        acquisition.setOpaque(false);
        acquisition.addActionListener(e -> bNodeSnapAcquisition = acquisition.isSelected());
        snapPopoutJPanel.add(acquisition, "span, wrap");

        getMapPanel().add(snapPopoutJPanel, POPUP_LAYER);
    }

    @Override
    public Boolean modelState() { return bNodeSnapEnabled; }

    @Override
    public void setModelState(boolean on) { bNodeSnapEnabled = on; }

    @Override
    public String buildToolTip() {
        String current = bNodeSnapEnabled ? getLocaleString("actionbar_tooltip_common_on") : getLocaleString("actionbar_tooltip_common_off");
        String next = bNodeSnapEnabled ? getLocaleString("actionbar_tooltip_common_off").toLowerCase() : getLocaleString("actionbar_tooltip_common_on").toLowerCase();
        String statusLine = getLocaleString("actionbar_options_node_snap_status_tooltip").replace("{current}", current).replace("{next}", next);
        return String.format("<html>%s<hr>%s</html>", statusLine, getLocaleString("actionbar_options_node_snap_help_tooltip"));
    }
}
