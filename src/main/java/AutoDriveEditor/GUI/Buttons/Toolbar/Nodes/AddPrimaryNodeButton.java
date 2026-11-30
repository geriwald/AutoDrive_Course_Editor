package AutoDriveEditor.GUI.Buttons.Toolbar.Nodes;

import AutoDriveEditor.Classes.KeyBinds.Shortcut;
import AutoDriveEditor.Classes.UI_Components.JToggleStateButton;
import AutoDriveEditor.Classes.UI_Components.ScaleAnimIcon;
import AutoDriveEditor.GUI.Buttons.AddNodeBaseButton;
import AutoDriveEditor.Managers.ShortcutManager;

import javax.swing.*;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;

import static AutoDriveEditor.AutoDriveEditor.getMapPanel;
import static AutoDriveEditor.GUI.TextPanel.showInTextArea;
import static AutoDriveEditor.Locale.LocaleManager.getLocaleString;
import static AutoDriveEditor.Managers.IconManager.*;
import static AutoDriveEditor.Managers.ShortcutManager.ShortcutID.NEW_NODE_SHORTCUT;
import static AutoDriveEditor.RoadNetwork.MapNode.NODE_FLAG_REGULAR;
import static AutoDriveEditor.RoadNetwork.MapNode.NODE_FLAG_SUBPRIO;

/**
 * The Add node tool. It has two modes, Normal and Secondary nodes: a right click on the
 * button or a further press of its key (N) switches them. It replaces the former separate
 * Add secondary node tool, whose ID {@link #SECONDARY_BUTTON_ID} now means this tool in
 * Secondary mode.
 */
public class AddPrimaryNodeButton extends AddNodeBaseButton {

    public static final String SECONDARY_BUTTON_ID = "AddSecondaryNodeButton";
    private static final String NORMAL_STATE = "Normal";
    private static final String SECONDARY_STATE = "Secondary";

    @Override
    public String getButtonID() { return "AddPrimaryNodeButton"; }

    @Override
    public String getButtonAction() { return "ActionButton"; }

    @Override
    public String getButtonPanel() { return "Nodes"; }

    @Override
    public boolean hasModes() { return true; }

    @Override
    public String getModeSuffix() { return isSecondary() ? getLocaleString("toolbar_mode_suffix_secondary") : null; }

    @Override
    public java.util.List<String> modeNames() { return java.util.Arrays.asList(getLocaleString("help_mode_main"), getLocaleString("help_mode_secondary")); }

    @Override
    public int currentMode() { return isSecondary() ? 1 : 0; }

    @Override
    public String modeNoun() { return getLocaleString("help_mode_noun_nodes"); }

    @Override
    public String getModeLabel() {
        return getLocaleString(isSecondary() ? "toolbar_label_mode_AddPrimaryNodeButton_secondary" : "toolbar_label_mode_AddPrimaryNodeButton_main");
    }

    public boolean isSecondary() { return nodeType == NODE_FLAG_SUBPRIO; }

    public void setSecondary(boolean secondary) {
        if (secondary != isSecondary()) switchMode();
    }

    @Override
    protected void switchMode() {
        nodeType = isSecondary() ? NODE_FLAG_REGULAR : NODE_FLAG_SUBPRIO;
        // the states list the next icon first: the secondary icon (orange dot), then the normal one
        ((JToggleStateButton) button).nextState();
        updateTooltip();
        if (button.isSelected()) showInTextArea(getInfoText(), true, false);
        getMapPanel().repaint();
    }

    private String modeName() {
        return getLocaleString(isSecondary() ? "toolbar_nodes_connection_type_subprio" : "toolbar_nodes_connection_type_regular");
    }

    @Override
    public String getInfoText() {
        return getLocaleString("toolbar_nodes_create_node_infotext").replace("{current}", modeName());
    }

    public AddPrimaryNodeButton(JPanel panel) {
        ScaleAnimIcon animAddNodeIcon = createScaleAnimIcon(BUTTON_ADD_NODE_REGULAR_ICON, false);
        JToggleStateButton addNodeButton = createAnimToggleStateButton(animAddNodeIcon, panel, null, null, false, false, this);
        addNodeButton.addState(BUTTON_ADD_NODE_SUBPRIO_ICON, SECONDARY_STATE, "");
        addNodeButton.addState(BUTTON_ADD_NODE_REGULAR_ICON, NORMAL_STATE, "");
        button = addNodeButton;
        nodeType = NODE_FLAG_REGULAR;
        button.addMouseListener(new MouseAdapter() {
            @Override
            public void mouseClicked(MouseEvent e) {
                if (button.isEnabled() && SwingUtilities.isRightMouseButton(e)) {
                    switchMode();
                    showInTextArea(getToolTip(), true, false);
                }
            }
        });
    }

    @Override
    public String buildToolTip() {
        String tooltip = getLocaleString("toolbar_nodes_create_node_tooltip").replace("{current}", modeName())
                + "\n" + getLocaleString("toolbar_nodes_create_node_mode_tooltip").replace("{current}", getLocaleString(isSecondary()
                ? "toolbar_nodes_connection_intermediate_secondary" : "toolbar_nodes_connection_intermediate_normal"));
        Shortcut s = ShortcutManager.getUserShortcutByID(NEW_NODE_SHORTCUT);
        return s != null ? tooltip + "\n\n( Shortcut: " + s.getShortcutString() + " )" : tooltip;
    }
}
