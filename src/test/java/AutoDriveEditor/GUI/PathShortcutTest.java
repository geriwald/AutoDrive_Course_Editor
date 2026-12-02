package AutoDriveEditor.GUI;

import AutoDriveEditor.AutoDriveEditor;
import AutoDriveEditor.Classes.KeyBinds.Shortcut;
import AutoDriveEditor.Managers.ShortcutManager;
import AutoDriveEditor.Managers.ShortcutManager.ShortcutID;
import AutoDriveEditor.XMLConfig.EditorXML;
import org.junit.Test;
import org.w3c.dom.Document;
import org.w3c.dom.Element;

import javax.swing.*;
import javax.xml.parsers.DocumentBuilderFactory;
import java.awt.event.KeyEvent;

import static org.junit.Assert.*;

/** The Path tool is on P (revised 2026-12-02): L no longer selects it, and an untouched old L moves to P. */
public class PathShortcutTest {

    @Test
    public void pSelectsThePathToolAndPlainLSelectsNothing() {
        SharedToolbar.get();
        Shortcut path = ShortcutManager.getDefaultShortcutByID(ShortcutID.NEW_LINEAR_LINE_SHORTCUT);
        assertEquals(KeyEvent.VK_P, path.getKeyCode());
        assertEquals(0, path.getModifier());
        InputMap map = AutoDriveEditor.getMapPanel().getInputMap(JComponent.WHEN_IN_FOCUSED_WINDOW);
        assertEquals(ShortcutID.NEW_LINEAR_LINE_SHORTCUT, map.get(KeyStroke.getKeyStroke(KeyEvent.VK_P, 0)));
        assertNull("plain L is free", map.get(KeyStroke.getKeyStroke(KeyEvent.VK_L, 0)));
    }

    @Test
    public void aProfileStillOnTheOldDefaultLGetsPAndACustomKeyIsKept() throws Exception {
        assertEquals(KeyEvent.VK_P, load(bind("NEW_LINE", "VK_L", "")).getKeyCode());
        Shortcut custom = load(bind("NEW_LINE", "VK_K", "Ctrl"));
        assertEquals(KeyEvent.VK_K, custom.getKeyCode());
        assertEquals(KeyEvent.CTRL_DOWN_MASK, custom.getModifier());
        assertEquals("a profile saved with the new id keeps its L",
                KeyEvent.VK_L, load(bind(ShortcutID.NEW_LINEAR_LINE_SHORTCUT.getXmlDescriptor(), "VK_L", "")).getKeyCode());
    }

    private static Document doc;

    private static Element bind(String id, String key, String modifier) throws Exception {
        doc = DocumentBuilderFactory.newInstance().newDocumentBuilder().newDocument();
        Element root = doc.createElement("EditorConfig");
        Element shortcuts = doc.createElement("Shortcuts");
        Element e = doc.createElement("KeyBind");
        e.setAttribute("ID", id);
        e.setAttribute("Key", key);
        e.setAttribute("Modifier", modifier);
        shortcuts.appendChild(e);
        root.appendChild(shortcuts);
        doc.appendChild(root);
        return root;
    }

    private static Shortcut load(Element root) {
        SharedToolbar.get();
        java.util.List<Shortcut> saved = new java.util.ArrayList<>(ShortcutManager.getAllShortcuts());
        try {
            ShortcutManager.getAllShortcuts().clear();
            EditorXML.readShortcuts(root);
            return ShortcutManager.getUserShortcutByID(ShortcutID.NEW_LINEAR_LINE_SHORTCUT);
        } finally {
            ShortcutManager.getAllShortcuts().clear();
            for (Shortcut s : saved) ShortcutManager.addUserShortcut(s);
        }
    }
}
