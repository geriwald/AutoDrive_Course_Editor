package AutoDriveEditor.GUI;

import AutoDriveEditor.AutoDriveEditor;
import AutoDriveEditor.Classes.KeyBinds.Shortcut;
import AutoDriveEditor.GUI.Buttons.BaseButton;
import AutoDriveEditor.GUI.Help.KeyBindingRows;
import AutoDriveEditor.Managers.ShortcutManager;
import AutoDriveEditor.Managers.ShortcutManager.ShortcutID;
import AutoDriveEditor.XMLConfig.EditorXML;
import org.junit.Test;
import org.w3c.dom.Document;
import org.w3c.dom.Element;

import javax.swing.*;
import javax.xml.parsers.DocumentBuilderFactory;
import java.awt.event.KeyEvent;
import java.util.ArrayList;
import java.util.List;

import static org.junit.Assert.*;

/** The Deform tool is on Shift+P, "deform Path" (revised 2026-12-02); an old unbound entry gets it once. */
public class DeformShortcutTest {

    @Test
    public void shiftPSelectsTheDeformTool() {
        SharedToolbar.get();
        Shortcut deform = ShortcutManager.getDefaultShortcutByID(ShortcutID.DEFORM_PATH_SHORTCUT);
        assertEquals(KeyEvent.VK_P, deform.getKeyCode());
        assertEquals(KeyEvent.SHIFT_DOWN_MASK, deform.getModifier());
        InputMap map = AutoDriveEditor.getMapPanel().getInputMap(JComponent.WHEN_IN_FOCUSED_WINDOW);
        assertEquals(ShortcutID.DEFORM_PATH_SHORTCUT, map.get(KeyStroke.getKeyStroke(KeyEvent.VK_P, KeyEvent.SHIFT_DOWN_MASK)));
        assertEquals("plain P stays the Path tool",
                ShortcutID.NEW_LINEAR_LINE_SHORTCUT, map.get(KeyStroke.getKeyStroke(KeyEvent.VK_P, 0)));
    }

    @Test
    public void shiftPBelongsToNoOtherAction() {
        for (Shortcut s : ShortcutManager.getDefaultShortcutList()) {
            if (s.getId() == ShortcutID.DEFORM_PATH_SHORTCUT) continue;
            boolean primary = s.getKeyCode() == KeyEvent.VK_P && s.getModifier() == KeyEvent.SHIFT_DOWN_MASK;
            boolean alt = s.hasAlt() && s.getAltKeyCode() == KeyEvent.VK_P && s.getAltModifier() == KeyEvent.SHIFT_DOWN_MASK;
            assertFalse(s.getId() + " also on Shift+P", primary || alt);
        }
    }

    @Test
    public void theShortcutShowsOnTheToolAndInTheKeybinds() {
        BaseButton deform = SharedToolbar.byId("DeformPathButton");
        assertEquals("Shift + P", deform.getShortcutKey());
        boolean listed = false;
        List<KeyBindingRows.Binding> all = new ArrayList<>();
        for (Shortcut s : ShortcutManager.getAllShortcuts()) all.add(KeyBindingRows.Binding.of(s));
        for (KeyBindingRows.Group g : KeyBindingRows.build(all))
            for (KeyBindingRows.Binding b : g.rows)
                if (b.id.equals(ShortcutID.DEFORM_PATH_SHORTCUT.name())) listed = b.keys.contains("P") && b.keys.contains("Shift");
        assertTrue("Deform listed with Shift+P", listed);
    }

    @Test
    public void aProfileWithTheOldUnboundEntryGetsShiftPAndAChosenKeyIsKept() throws Exception {
        Shortcut migrated = load(bind("DEFORM_PATH", "", ""));
        assertEquals(KeyEvent.VK_P, migrated.getKeyCode());
        assertEquals(KeyEvent.SHIFT_DOWN_MASK, migrated.getModifier());
        Shortcut custom = load(bind("DEFORM_PATH", "VK_K", "Ctrl"));
        assertEquals(KeyEvent.VK_K, custom.getKeyCode());
        assertEquals(KeyEvent.CTRL_DOWN_MASK, custom.getModifier());
        assertEquals("a profile saved with the new id keeps its choice, even no key",
                0, load(bind(ShortcutID.DEFORM_PATH_SHORTCUT.getXmlDescriptor(), "", "")).getKeyCode());
    }

    private static Element bind(String id, String key, String modifier) throws Exception {
        Document doc = DocumentBuilderFactory.newInstance().newDocumentBuilder().newDocument();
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
        List<Shortcut> saved = new ArrayList<>(ShortcutManager.getAllShortcuts());
        try {
            ShortcutManager.getAllShortcuts().clear();
            EditorXML.readShortcuts(root);
            return ShortcutManager.getUserShortcutByID(ShortcutID.DEFORM_PATH_SHORTCUT);
        } finally {
            ShortcutManager.getAllShortcuts().clear();
            for (Shortcut s : saved) ShortcutManager.addUserShortcut(s);
        }
    }
}
