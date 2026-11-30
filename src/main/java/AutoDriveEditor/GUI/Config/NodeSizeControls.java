package AutoDriveEditor.GUI.Config;

import AutoDriveEditor.Classes.KeyBinds.Shortcut;

import javax.swing.*;
import java.awt.event.ActionEvent;
import java.util.ArrayList;
import java.util.List;

import static AutoDriveEditor.AutoDriveEditor.getMapPanel;
import static AutoDriveEditor.AutoDriveEditor.widgetManager;
import static AutoDriveEditor.Managers.ShortcutManager.ShortcutID.NODE_SIZE_DOWN_SHORTCUT;
import static AutoDriveEditor.Managers.ShortcutManager.ShortcutID.NODE_SIZE_UP_SHORTCUT;
import static AutoDriveEditor.Managers.ShortcutManager.getUserShortcutByID;
import static AutoDriveEditor.Managers.ShortcutManager.registerShortcut;
import static AutoDriveEditor.XMLConfig.EditorXML.nodeSize;
import static AutoDriveEditor.XMLConfig.EditorXML.setNewNodeSize;

/** Changes the node size, from the Settings slider and from the node size shortcuts. */
public final class NodeSizeControls {

    private static final List<Runnable> listeners = new ArrayList<>();

    private NodeSizeControls() {}

    public static void apply(float size) {
        setNewNodeSize(NodeSize.clamp(size));
        if (widgetManager != null) widgetManager.updateAllWidgets();
        for (Runnable r : new ArrayList<>(listeners)) r.run();
    }

    /** The Settings slider follows changes made with the shortcuts. */
    public static void addListener(Runnable r) { listeners.add(r); }

    /** The size shortcuts, once owned by the removed Size + / Size - buttons. */
    public static void registerShortcuts() {
        register(getUserShortcutByID(NODE_SIZE_UP_SHORTCUT), +1);
        register(getUserShortcutByID(NODE_SIZE_DOWN_SHORTCUT), -1);
    }

    private static void register(Shortcut shortcut, int direction) {
        if (shortcut == null) return;
        Action action = new AbstractAction() {
            @Override
            public void actionPerformed(ActionEvent e) { apply(NodeSize.step(nodeSize, direction)); }
        };
        registerShortcut(getMapPanel(), shortcut, action, getMapPanel());
    }
}
