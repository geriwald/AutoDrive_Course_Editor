package AutoDriveEditor.GUI.Buttons.Toolbar.Nodes;

import AutoDriveEditor.Classes.KeyBinds.Shortcut;
import AutoDriveEditor.Classes.UI_Components.ScaleAnimIcon;
import AutoDriveEditor.GUI.Buttons.BaseButton;
import AutoDriveEditor.Managers.MultiSelectManager;
import AutoDriveEditor.Managers.SelectionMerge;
import AutoDriveEditor.RoadNetwork.MapNode;
import AutoDriveEditor.RoadNetwork.RoadMap;

import javax.swing.*;
import java.awt.event.ActionEvent;
import java.util.ArrayList;

import static AutoDriveEditor.AutoDriveEditor.*;
import static AutoDriveEditor.Classes.Util_Classes.LoggerUtils.LOG;
import static AutoDriveEditor.GUI.TextPanel.showInTextArea;
import static AutoDriveEditor.Locale.LocaleManager.getLocaleString;
import static AutoDriveEditor.Managers.IconManager.*;
import static AutoDriveEditor.Managers.MultiSelectManager.multiSelectList;
import static AutoDriveEditor.Managers.MultiSelectManager.clearMultiSelection;
import static AutoDriveEditor.Managers.ShortcutManager.ShortcutID.MERGE_NODES_SHORTCUT;
import static AutoDriveEditor.Managers.ShortcutManager.getUserShortcutByID;
import static AutoDriveEditor.Managers.ShortcutManager.registerShortcut;
import static AutoDriveEditor.XMLConfig.AutoSave.resumeAutoSaving;
import static AutoDriveEditor.XMLConfig.AutoSave.suspendAutoSaving;

/**
 * Merges the selected nodes into one in a single click (see {@link SelectionMerge}). Not a tool:
 * it acts on the selection and leaves the current tool on. Greyed with fewer than 2 selected nodes.
 */
public final class MergeNodesButton extends BaseButton implements MultiSelectManager.MultiSelectEventListener {

    // what the button manager last asked for; the selection decides within it
    private boolean allowed = true;

    public MergeNodesButton(JPanel panel) {
        ScaleAnimIcon icon = createScaleAnimIcon(BUTTON_MERGE_NODES_ICON, false);
        button = createAnimButton(icon, panel, null, null, false, false, this);
        MultiSelectManager.addMultiSelectEventListener(this);

        Shortcut shortcut = getUserShortcutByID(MERGE_NODES_SHORTCUT);
        if (shortcut != null) {
            registerShortcut(this, shortcut, new AbstractAction() {
                @Override
                public void actionPerformed(ActionEvent e) {
                    if (button.isEnabled()) mergeSelection();
                }
            }, getMapPanel());
        }
        updateEnabled();
    }

    @Override
    public String getButtonID() { return "MergeNodesButton"; }

    @Override
    public String getButtonAction() { return "ActionButton"; }

    @Override
    public String getButtonPanel() { return "Nodes"; }

    @Override
    public String getInfoText() { return getLocaleString("toolbar_nodes_merge_infotext"); }

    @Override
    public void setEnabled(boolean enabled) {
        allowed = enabled;
        updateEnabled();
    }

    private void updateEnabled() {
        if (button != null) button.setEnabled(allowed && SelectionMerge.canMerge(multiSelectList));
    }

    @Override public void onMultiSelectChange(ArrayList<MapNode> nodeList) { updateEnabled(); }
    @Override public void onMultiSelectAdd(ArrayList<MapNode> addedNodes) { updateEnabled(); }
    @Override public void onMultiSelectRemove(ArrayList<MapNode> removedNodes) { updateEnabled(); }
    @Override public void onMultiSelectCleared() { updateEnabled(); }
    @Override public void onConfigChange() { updateEnabled(); }

    @Override
    public void actionPerformed(ActionEvent e) {
        // an action, not a tool: the current tool stays on
        mergeSelection();
    }

    private void mergeSelection() {
        if (RoadMap.networkNodesList == null) return;
        SelectionMerge.Plan plan = SelectionMerge.plan(RoadMap.networkNodesList, new ArrayList<>(multiSelectList));
        if (plan.refusalKey != null) {
            JOptionPane.showMessageDialog(editor, getLocaleString(plan.refusalKey), getLocaleString("panel_config_tab_keybinds_shortcut_merge_nodes"), JOptionPane.INFORMATION_MESSAGE);
            return;
        }
        if (plan.merge.isEmpty()) return;
        suspendAutoSaving();
        plan.merge.applyAsAction();
        changeManager.addChangeable(plan.merge);
        resumeAutoSaving();
        int merged = plan.merge.getRemovedNodes().size() + 1;
        LOG.info("Merged {} nodes into node {}", merged, plan.keeper.id);
        showInTextArea(String.format(getLocaleString("toolbar_nodes_merge_done"), merged, plan.keeper.id), true, false);
        // the merge is done: nothing stays selected (undo and redo still select what they change)
        clearMultiSelection();
        getMapPanel().repaint();
    }

    @Override
    public String buildToolTip() {
        Shortcut s = getUserShortcutByID(MERGE_NODES_SHORTCUT);
        String text = getLocaleString("toolbar_nodes_merge_tooltip");
        return s != null ? text + "\n\n( Shortcut: " + s.getShortcutString() + " )" : text;
    }
}
