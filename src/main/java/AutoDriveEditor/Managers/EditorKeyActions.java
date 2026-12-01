package AutoDriveEditor.Managers;

import AutoDriveEditor.Classes.KeyBinds.Shortcut;
import AutoDriveEditor.GUI.Buttons.Toolbar.Nodes.LinkButton;

import javax.swing.*;
import javax.swing.text.JTextComponent;
import java.awt.*;
import java.awt.event.ActionEvent;

import static AutoDriveEditor.AutoDriveEditor.buttonManager;
import static AutoDriveEditor.Managers.ShortcutManager.ShortcutID.*;
import static AutoDriveEditor.Managers.ShortcutManager.getUserShortcutByID;
import static AutoDriveEditor.Managers.ShortcutManager.registerShortcut;

/** The keybinds that belong to no tool button: Select, Cancel and Apply curve. */
public final class EditorKeyActions {

    private EditorKeyActions() {}

    public static void install(JComponent panel) {
        register(panel, SELECT_SHORTCUT, () -> { if (buttonManager != null) buttonManager.selectDefaultTool(); });
        register(panel, CANCEL_SHORTCUT, NodeDragMover::escape);
        register(panel, APPLY_CURVE_SHORTCUT, LinkButton::applyKey);
    }

    private static void register(JComponent panel, ShortcutManager.ShortcutID id, Runnable run) {
        Shortcut shortcut = getUserShortcutByID(id);
        if (shortcut == null) return;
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
