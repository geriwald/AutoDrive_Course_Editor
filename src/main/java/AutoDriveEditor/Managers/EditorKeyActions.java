package AutoDriveEditor.Managers;

import AutoDriveEditor.Classes.KeyBinds.Shortcut;
import AutoDriveEditor.GUI.Buttons.Toolbar.Nodes.LinkButton;
import AutoDriveEditor.GUI.Buttons.Toolbar.Nodes.ManoeuvreButton;
import AutoDriveEditor.GUI.Buttons.Toolbar.Nodes.ResamplePreview;
import AutoDriveEditor.GUI.Buttons.Toolbar.Nodes.SelectionTools;

import javax.swing.*;
import javax.swing.text.JTextComponent;
import java.awt.*;
import java.awt.event.ActionEvent;

import static AutoDriveEditor.AutoDriveEditor.buttonManager;
import static AutoDriveEditor.Managers.ShortcutManager.ShortcutID.*;
import static AutoDriveEditor.Managers.ShortcutManager.getUserShortcutByID;
import static AutoDriveEditor.Managers.ShortcutManager.registerShortcut;

/** The keybinds that belong to no tool button: Select, Cancel, Apply curve, Resample, Speed View and the Select page's Tools. */
public final class EditorKeyActions {

    private EditorKeyActions() {}

    public static void install(JComponent panel) {
        register(panel, SELECT_SHORTCUT, () -> { if (buttonManager != null) buttonManager.selectDefaultTool(); });
        register(panel, CANCEL_SHORTCUT, NodeDragMover::escape);
        register(panel, APPLY_CURVE_SHORTCUT, () -> { if (!ResamplePreview.applyKey() && !ManoeuvreButton.applyKey()) LinkButton.applyKey(); });
        register(panel, RESAMPLE_PATH_SHORTCUT, EditorKeyActions::resample);
        register(panel, MERGE_LANES_SHORTCUT, EditorKeyActions::mergeLanes);
        register(panel, SPEED_VIEW_SHORTCUT, EditorKeyActions::toggleSpeedView);
        // the Tools section of the Select page: they act on the selection from any tool
        register(panel, ALIGN_NODES_ON_LINE_SHORTCUT, EditorKeyActions::alignOnLine);
        register(panel, DISTRIBUTE_NODES_EVENLY_SHORTCUT, () -> SelectionTools.run(SelectionTools.Tool.SPREAD));
        register(panel, FIX_HEIGHT_SHORTCUT, () -> SelectionTools.run(SelectionTools.Tool.FIX_HEIGHT));
        register(panel, ALIGN_NODES_HORIZONTALLY_SHORTCUT, () -> waitForReference(SelectionTools.Tool.ALIGN_H));
        register(panel, ALIGN_NODES_VERTICALLY_SHORTCUT, () -> waitForReference(SelectionTools.Tool.ALIGN_V));
    }

    /** The Align key: the selection on the line between its ends. */
    public static void alignOnLine() { SelectionTools.run(SelectionTools.Tool.ALIGN_LINE); }

    // the reference node is clicked in the Select tool
    private static void waitForReference(SelectionTools.Tool tool) {
        if (buttonManager == null || SelectionTools.refusal(tool) != null) return;
        if (!(buttonManager.getCurrentButton() instanceof AutoDriveEditor.GUI.Buttons.Toolbar.Nodes.MultiSelectButton)) buttonManager.selectDefaultTool();
        SelectionTools.run(tool);
    }

    /** The Speed View key: the same switch as View › Speed View. */
    public static void toggleSpeedView() {
        AutoDriveEditor.GUI.View.ViewState.toggle(AutoDriveEditor.GUI.View.ViewItem.SPEED_VIEW);
    }

    /** The Resample key: the preview of the selected paths, in the Select tool. */
    public static void resample() {
        if (buttonManager == null || MultiSelectManager.multiSelectList.isEmpty() || ResamplePreview.isActive()) return;
        if (!(buttonManager.getCurrentButton() instanceof AutoDriveEditor.GUI.Buttons.Toolbar.Nodes.MultiSelectButton)) buttonManager.selectDefaultTool();
        ResamplePreview.start();
    }

    /** The Merge into two-way key: the merge preview of the selected lanes, in the Select tool. */
    public static void mergeLanes() {
        if (buttonManager == null || MultiSelectManager.multiSelectList.isEmpty() || ResamplePreview.isMerging()) return;
        if (!(buttonManager.getCurrentButton() instanceof AutoDriveEditor.GUI.Buttons.Toolbar.Nodes.MultiSelectButton)) buttonManager.selectDefaultTool();
        ResamplePreview.startMerge();
    }

    private static void register(JComponent panel, ShortcutManager.ShortcutID id, Runnable run) {
        Shortcut shortcut = getUserShortcutByID(id);
        // an action with no key (Resample, until one is bound) waits for the Keybinds tab
        if (shortcut == null || shortcut.getKeyCode() == 0) return;
        registerShortcut(null, shortcut, new AbstractAction() {
            @Override
            public void actionPerformed(ActionEvent e) {
                // a key typed in a text field stays there
                if (KeyboardFocusManager.getCurrentKeyboardFocusManager().getFocusOwner() instanceof JTextComponent) return;
                run.run();
            }
        }, panel);
    }
}
