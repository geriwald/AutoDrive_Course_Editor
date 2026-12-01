package AutoDriveEditor.Classes.KeyBinds;

import AutoDriveEditor.GUI.Help.KeyBindingRows;
import AutoDriveEditor.Locale.LocaleManager;
import AutoDriveEditor.Managers.ShortcutManager;
import AutoDriveEditor.XMLConfig.EditorXML;
import org.junit.Before;
import org.junit.Test;
import org.w3c.dom.Document;
import org.w3c.dom.Element;

import javax.swing.*;
import javax.xml.parsers.DocumentBuilderFactory;
import java.awt.event.KeyEvent;

import static AutoDriveEditor.Managers.ShortcutManager.ShortcutID.*;
import static org.junit.Assert.*;

/** Every action has a Key and an Alternate key, both rebindable, both saved, both checked for conflicts (spec 2.6, AC16). */
public class ShortcutAltKeyTest {

    @Before
    public void defaults() {
        LocaleManager.setLocale();
        new ShortcutManager();
        ShortcutManager.addAllDefaultShortcuts();
    }

    @Test
    public void deleteHasBackspaceAsItsAlternateAndShowsBoth() {
        Shortcut delete = ShortcutManager.getUserShortcutByID(DELETE_SHORTCUT);
        assertEquals(KeyEvent.VK_DELETE, delete.getKeyCode());
        assertEquals(KeyEvent.VK_BACK_SPACE, delete.getAltKeyCode());
        assertEquals("Delete / Backspace", delete.getShortcutString());
        assertEquals(java.util.Arrays.asList("Backspace"), KeyBindingRows.Binding.of(delete).altKeys);
    }

    @Test
    public void bothKeysTriggerTheActionAndARebindMovesTheAlternate() {
        Shortcut delete = ShortcutManager.getUserShortcutByID(DELETE_SHORTCUT);
        JPanel panel = new JPanel();
        ShortcutManager.registerShortcut(null, delete, new AbstractAction() {
            public void actionPerformed(java.awt.event.ActionEvent e) {}
        }, panel);
        InputMap map = panel.getInputMap(JComponent.WHEN_IN_FOCUSED_WINDOW);
        assertEquals(DELETE_SHORTCUT, map.get(KeyStroke.getKeyStroke(KeyEvent.VK_DELETE, 0)));
        assertEquals(DELETE_SHORTCUT, map.get(KeyStroke.getKeyStroke(KeyEvent.VK_BACK_SPACE, 0)));
        delete.updateAltInputMap(KeyEvent.VK_K, 0);
        assertNull(map.get(KeyStroke.getKeyStroke(KeyEvent.VK_BACK_SPACE, 0)));
        assertEquals(DELETE_SHORTCUT, map.get(KeyStroke.getKeyStroke(KeyEvent.VK_K, 0)));
        delete.clearAlt();
        assertNull(map.get(KeyStroke.getKeyStroke(KeyEvent.VK_K, 0)));
        assertEquals("Delete", delete.getShortcutString());
    }

    @Test
    public void anAlternateKeyIsAKeyInUse() {
        assertTrue(ShortcutManager.checkIfShortcutInUse(KeyEvent.VK_BACK_SPACE, 0));
        assertFalse(ShortcutManager.checkIfShortcutInUse(KeyEvent.VK_K, KeyEvent.CTRL_DOWN_MASK | KeyEvent.ALT_DOWN_MASK));
    }

    @Test
    public void theAlternateIsSavedAndReadBackAndAnOldProfileGetsTheDefault() throws Exception {
        Document doc = DocumentBuilderFactory.newInstance().newDocumentBuilder().newDocument();
        Element old = doc.createElement("KeyBind");
        old.setAttribute("ID", "DELTE_NODE");
        old.setAttribute("Key", "VK_DELETE");
        old.setAttribute("Modifier", "");
        Shortcut def = ShortcutManager.getDefaultShortcutByName("DELTE_NODE");
        Shortcut read = ShortcutManager.readShortcut(old, def);
        assertEquals("an older file gets the default alternate", KeyEvent.VK_BACK_SPACE, read.getAltKeyCode());
        old.setAttribute("AltKey", "");
        old.setAttribute("AltModifier", "");
        assertEquals("a cleared alternate stays cleared", 0, ShortcutManager.readShortcut(old, def).getAltKeyCode());
        old.setAttribute("AltKey", "VK_K");
        old.setAttribute("AltModifier", "Ctrl");
        Shortcut k = ShortcutManager.readShortcut(old, def);
        assertEquals(KeyEvent.VK_K, k.getAltKeyCode());
        assertEquals(KeyEvent.CTRL_DOWN_MASK, k.getAltModifier());

        Element saved = EditorXML.buildConfigDocument().getDocumentElement();
        boolean found = false;
        org.w3c.dom.NodeList binds = saved.getElementsByTagName("KeyBind");
        for (int i = 0; i < binds.getLength(); i++) {
            Element e = (Element) binds.item(i);
            assertTrue(e.getAttribute("ID"), e.hasAttribute("AltKey"));
            if (e.getAttribute("ID").equals("DELTE_NODE")) found = e.getAttribute("AltKey").equals("VK_BACK_SPACE");
        }
        assertTrue(found);
    }

    @Test
    public void newActionsAndLaptopFriendlyAlternatesHaveTheirDefaults() {
        assertEquals(KeyEvent.VK_V, ShortcutManager.getUserShortcutByID(SELECT_SHORTCUT).getKeyCode());
        assertEquals(KeyEvent.VK_ESCAPE, ShortcutManager.getUserShortcutByID(CANCEL_SHORTCUT).getKeyCode());
        assertEquals(KeyEvent.VK_ENTER, ShortcutManager.getUserShortcutByID(APPLY_CURVE_SHORTCUT).getKeyCode());
        assertEquals(KeyEvent.VK_EQUALS, ShortcutManager.getUserShortcutByID(NODE_SIZE_UP_SHORTCUT).getAltKeyCode());
        assertEquals(KeyEvent.VK_MINUS, ShortcutManager.getUserShortcutByID(NODE_SIZE_DOWN_SHORTCUT).getAltKeyCode());
    }

    @Test
    public void everyLabelIsAShortActionName() {
        for (Shortcut s : ShortcutManager.getDefaultShortcutList()) {
            String label = s.getLocalizedString();
            assertTrue(label, label.split(" ").length <= 4); // "Node ID on hover" is the longest name of the spec table
            assertFalse(label, label.startsWith("Toggle"));
            assertFalse(label, label.contains("("));
        }
        assertEquals("Delete", ShortcutManager.getUserShortcutByID(DELETE_SHORTCUT).getLocalizedString());
        assertEquals("Straight link", ShortcutManager.getUserShortcutByID(NEW_LINEAR_LINE_SHORTCUT).getLocalizedString());
        assertEquals("Select", ShortcutManager.getUserShortcutByID(SELECT_SHORTCUT).getLocalizedString());
    }
}
