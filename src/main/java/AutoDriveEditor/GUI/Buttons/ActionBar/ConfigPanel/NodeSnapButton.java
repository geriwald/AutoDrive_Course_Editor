package AutoDriveEditor.GUI.Buttons.ActionBar.ConfigPanel;

import AutoDriveEditor.Classes.UI_Components.ScaleAnimIcon;
import AutoDriveEditor.GUI.Buttons.OptionsBaseButton;

import javax.swing.*;
import java.awt.event.ActionEvent;

import static AutoDriveEditor.AutoDriveEditor.getMapPanel;
import static AutoDriveEditor.Locale.LocaleManager.getLocaleString;
import static AutoDriveEditor.Managers.IconManager.*;
import static AutoDriveEditor.XMLConfig.EditorXML.bNodeSnapEnabled;

/**
 * Toggles snapping to existing nodes ("magnetism") while moving and adding nodes.
 * Independent of grid snapping: when both are on, a node target in range wins.
 */
public class NodeSnapButton extends OptionsBaseButton {

    @Override
    public String getButtonID() { return "NodeSnapButton"; }

    @Override
    public String getButtonAction() { return "ActionBarButton"; }

    @Override
    public String getButtonPanel() { return "ActionBar"; }

    @Override
    public void actionPerformed(ActionEvent e) {
        super.actionPerformed(e);
        bNodeSnapEnabled = !bNodeSnapEnabled;
        setSelected(bNodeSnapEnabled);
        updateTooltip();
        forceShowToolTip(button);
        getMapPanel().repaint();
    }

    public NodeSnapButton(JPanel panel) {
        ScaleAnimIcon animNodeSnapIcon = createToggleScalingAnimatedIcon(NODE_SNAP_OFF_ICON, NODE_SNAP_ON_ICON, bNodeSnapEnabled, 20, 20, 1.0f, .25f, 100);
        button = createAnimToggleButton(animNodeSnapIcon, panel, null, null, bNodeSnapEnabled, false, this);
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
