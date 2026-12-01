package AutoDriveEditor.GUI;

import AutoDriveEditor.AutoDriveEditor;
import AutoDriveEditor.GUI.Buttons.BaseButton;
import AutoDriveEditor.GUI.Help.GestureGlyph;
import AutoDriveEditor.GUI.Help.GestureRow;
import AutoDriveEditor.GUI.Help.LegendSymbols;
import AutoDriveEditor.GUI.Help.WrappedText;
import AutoDriveEditor.Locale.LocaleManager;
import AutoDriveEditor.Managers.MultiSelectManager;
import AutoDriveEditor.RoadNetwork.MapNode;
import AutoDriveEditor.GUI.ToolPanel.ToolPanel;
import AutoDriveEditor.Managers.ButtonManager;
import org.junit.After;
import org.junit.Test;

import javax.swing.*;
import java.awt.*;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

import static org.junit.Assert.*;

/** The Tool panel: header (icon, name, shortcut), the tool's options page, its live state line, the cancel rule. */
public class ToolPanelTest {

    private static <T> List<T> all(Container c, Class<T> type, List<T> into) {
        for (Component ch : c.getComponents()) {
            if (type.isInstance(ch)) into.add(type.cast(ch));
            if (ch instanceof Container) all((Container) ch, type, into);
        }
        return into;
    }

    private static ToolPanel panelFor(String id) {
        SharedToolbar.get();
        BaseButton tool = SharedToolbar.byId(id);
        ToolPanel panel = new ToolPanel();
        AutoDriveEditor.buttonManager.makeCurrent(tool.buttonNode);
        panel.refresh(true);
        return panel;
    }

    @After
    public void deselect() { AutoDriveEditor.buttonManager.deSelectAll(); }

    @Test
    public void theHeaderShowsTheToolIconNameAndShortcut() {
        for (String id : new String[]{"MultiSelectButton", "DeleteNodeButton", "FlipDirectionButton", "LineAlignButton"}) {
            ToolPanel panel = panelFor(id);
            BaseButton tool = SharedToolbar.byId(id);
            JLabel name = panel.getNameLabel();
            assertEquals(id, ToolPanel.toolName(tool), name.getText());
            assertFalse(id, name.getText().isEmpty());
            assertTrue(id + " bold name", name.getFont().isBold());
            assertNotNull(id + " icon", panel.getIconLabel().getIcon());
            assertEquals(24, panel.getIconLabel().getIcon().getIconWidth());
            List<LegendSymbols.KeyCaps> caps = all(name.getParent(), LegendSymbols.KeyCaps.class, new ArrayList<>());
            assertEquals(id + " shortcut caps", tool.getShortcutKey().isEmpty() ? 0 : 1, caps.size());
        }
    }

    @Test
    public void eachCommandHasATooltipWithItsHelpRow() {
        ToolPanel panel = panelFor("NodeButton");
        for (ToolPanel.CommandCell cell : all(panel.getGesturesBar(), ToolPanel.CommandCell.class, new ArrayList<>())) {
            GestureRow row = cell.getRow();
            String meaning = LocaleManager.getLocaleString(row.meaningKey);
            assertEquals(meaning, cell.getToolTipText());
            JToolTip tip = cell.createToolTip();
            GestureGlyph glyph = all(tip, GestureGlyph.class, new ArrayList<>()).get(0);
            assertSame("the same row as the Help table", row, glyph.getRow());
            List<String> texts = new ArrayList<>();
            for (WrappedText t : all(tip, WrappedText.class, new ArrayList<>())) texts.add(t.getText());
            for (JLabel l : all(tip, JLabel.class, new ArrayList<>())) texts.add(l.getText());
            assertTrue(texts.toString(), texts.contains(meaning));
            assertTrue(texts.toString(), texts.contains("Click to open the Help panel"));
            assertTrue(tip.getPreferredSize().width > 0 && tip.getPreferredSize().height > 0);
        }
    }

    @Test
    public void toolNamesAreShort() {
        for (BaseButton b : SharedToolbar.get().getToolbarButtons()) {
            if (!(b.getButton() instanceof JToggleButton)) continue;
            String name = ToolPanel.toolName(b);
            assertTrue(b.getButtonID() + ": " + name, name.length() <= 20);
        }
        assertEquals("Align on line", ToolPanel.toolName(SharedToolbar.byId("LineAlignButton")));
        assertEquals("Edit", ToolPanel.toolName(SharedToolbar.byId("EditLocationButton")));
    }

    @Test
    public void theGenericCancelSentenceIsGone() {
        for (String id : new String[]{"MultiSelectButton", "CutLinkButton", "LinkButton"}) {
            for (WrappedText t : all(panelFor(id), WrappedText.class, new ArrayList<>())) {
                assertFalse(id, t.getText().contains("cancels what is in progress"));
            }
        }
    }

    @Test
    public void theShortcutHasItsCaption() {
        ToolPanel panel = panelFor("NodeButton");
        LegendSymbols.KeyCaps caps = all(panel, LegendSymbols.KeyCaps.class, new ArrayList<>()).get(0);
        Container header = caps.getParent();
        int at = java.util.Arrays.asList(header.getComponents()).indexOf(caps);
        Component before = header.getComponent(at - 1);
        assertTrue(before instanceof JLabel);
        assertEquals("Shortcut:", ((JLabel) before).getText());
    }

    private static List<String> barKeys(ToolPanel panel) {
        List<String> keys = new ArrayList<>();
        for (GestureGlyph g : all(panel.getGesturesBar(), GestureGlyph.class, new ArrayList<>())) keys.add(g.getRow().meaningKey);
        return keys;
    }

    @Test
    public void theGesturesBarShowsTheGesturesOfTheCurrentStateAsIconsOnly() {
        for (String id : new String[]{"MultiSelectButton", "NodeButton", "LinkButton", "CutLinkButton"}) {
            ToolPanel panel = panelFor(id);
            BaseButton tool = SharedToolbar.byId(id);
            List<String> expected = new ArrayList<>();
            for (GestureRow r : tool.controls().available()) if (!isEnterOrEsc(r)) expected.add(r.meaningKey);
            assertEquals(id, expected, barKeys(panel));
            JComponent bar = panel.getGesturesBar();
            assertFalse(id + " a separator line above", all(bar, JSeparator.class, new ArrayList<>()).isEmpty());
            for (JLabel l : all(bar, JLabel.class, new ArrayList<>())) {
                assertTrue(id + " no text but the title: " + l.getText(), l.getText() == null || l.getText().isEmpty() || l.getText().equals("Available commands") || l.getText().equals("(hover or click for details)"));
            }
            for (WrappedText t : all(bar, WrappedText.class, new ArrayList<>())) fail(id + " no text in the bar");
        }
    }

    private static boolean isEnterOrEsc(GestureRow r) {
        return r.isKeysOnly() && (r.keys.contains("Enter") || r.keys.contains("Esc"));
    }

    @Test
    public void theGesturesBarNeverShowsEnterOrEscButTheHelpKeepsThem() {
        for (BaseButton tool : SharedToolbar.get().getToolbarButtons()) {
            if (!(tool.getButton() instanceof JToggleButton)) continue;
            ToolPanel panel = panelFor(tool.getButtonID());
            MapNode node = new MapNode(1, 0, 0, 0, MapNode.NODE_FLAG_REGULAR, false);
            MultiSelectManager.addToMultiSelectList(node);
            try {
                panel.refresh(false);
                for (GestureGlyph g : all(panel.getGesturesBar(), GestureGlyph.class, new ArrayList<>()))
                    assertFalse(tool.getButtonID() + " " + g.getRow(), isEnterOrEsc(g.getRow()));
            } finally {
                MultiSelectManager.clearMultiSelection();
            }
        }
        List<String> linkRows = new ArrayList<>();
        for (GestureRow r : SharedToolbar.byId("LinkButton").controls().rows()) linkRows.add(r.meaningKey);
        assertTrue("the Help still lists Enter: " + linkRows, linkRows.contains("controls_link_enter"));
        assertTrue("the Help still lists Esc: " + linkRows, linkRows.contains("controls_link_esc"));
    }

    @Test
    public void theCommandsTitleHasADimHint() {
        ToolPanel panel = panelFor("NodeButton");
        JLabel title = null, hint = null;
        for (JLabel l : all(panel.getGesturesBar(), JLabel.class, new ArrayList<>())) {
            if ("Available commands".equals(l.getText())) title = l;
            if ("(hover or click for details)".equals(l.getText())) hint = l;
        }
        assertNotNull(title);
        assertNotNull("the hint follows the title", hint);
        assertSame("on the title's line", title.getParent(), hint.getParent());
        java.util.List<Component> line = java.util.Arrays.asList(title.getParent().getComponents());
        assertEquals(line.indexOf(title) + 1, line.indexOf(hint));
        assertEquals(UIManager.getColor("Label.disabledForeground"), hint.getForeground());
        assertNotEquals("the hint is dimmer than the title", title.getForeground(), hint.getForeground());
    }

    @Test
    public void theCommandsHaveATitleAndLightDividers() {
        ToolPanel panel = panelFor("NodeButton");
        JComponent bar = panel.getGesturesBar();
        List<JLabel> labels = all(bar, JLabel.class, new ArrayList<>());
        boolean titled = false;
        for (JLabel l : labels) if ("Available commands".equals(l.getText())) titled = true;
        assertTrue("the list has its title", titled);
        int glyphs = all(bar, GestureGlyph.class, new ArrayList<>()).size();
        List<ToolPanel.CommandDivider> dividers = all(bar, ToolPanel.CommandDivider.class, new ArrayList<>());
        assertEquals("a divider between two commands", glyphs - 1, dividers.size());
        Color bg = UIManager.getColor("Panel.background"), fg = UIManager.getColor("Label.foreground");
        Color line = dividers.get(0).getForeground();
        double share = distance(line, bg) / (double) distance(fg, bg);
        assertTrue("very light but clearly visible: " + share, share >= 0.2 && share <= 0.35);
        assertTrue("padding on each side", dividers.get(0).getPreferredSize().width >= 9);
    }

    private static int distance(Color a, Color b) {
        return Math.abs(a.getRed() - b.getRed()) + Math.abs(a.getGreen() - b.getGreen()) + Math.abs(a.getBlue() - b.getBlue());
    }

    @Test
    public void theGesturesBarNeverShowsTheSameGlyphTwice() {
        for (BaseButton tool : SharedToolbar.get().getToolbarButtons()) {
            if (!(tool.getButton() instanceof JToggleButton)) continue;
            ToolPanel panel = panelFor(tool.getButtonID());
            MapNode node = new MapNode(1, 0, 0, 0, MapNode.NODE_FLAG_REGULAR, false);
            MultiSelectManager.addToMultiSelectList(node);
            try {
                panel.refresh(false);
                Set<String> glyphs = new HashSet<>();
                for (GestureGlyph g : all(panel.getGesturesBar(), GestureGlyph.class, new ArrayList<>())) {
                    assertTrue(tool.getButtonID() + " " + g.getRow(), glyphs.add(g.getRow().mouse + " " + g.getRow().keys));
                }
            } finally {
                MultiSelectManager.clearMultiSelection();
            }
        }
    }

    @Test
    public void theGesturesBarFollowsTheToolState() {
        ToolPanel panel = panelFor("MultiSelectButton");
        MultiSelectManager.clearMultiSelection();
        panel.refresh(false);
        assertFalse(barKeys(panel).contains("controls_delete_key"));
        MapNode node = new MapNode(1, 0, 0, 0, MapNode.NODE_FLAG_REGULAR, false);
        MultiSelectManager.addToMultiSelectList(node);
        try {
            panel.refresh(false);
            assertTrue(barKeys(panel).contains("controls_delete_key"));
        } finally {
            MultiSelectManager.clearMultiSelection();
        }
    }

    @Test
    public void clickingAGestureShowsItsHelpRow() {
        ToolPanel panel = panelFor("NodeButton");
        List<String> shown = new ArrayList<>();
        panel.setControlHandler(shown::add);
        GestureGlyph glyph = all(panel.getGesturesBar(), GestureGlyph.class, new ArrayList<>()).get(1);
        Component target = glyph.getParent();
        assertTrue(target instanceof ToolPanel.CommandCell);
        for (java.awt.event.MouseListener l : target.getMouseListeners()) {
            l.mouseClicked(new java.awt.event.MouseEvent(target, java.awt.event.MouseEvent.MOUSE_CLICKED, 0, 0, 2, 2, 1, false, java.awt.event.MouseEvent.BUTTON1));
        }
        assertEquals(java.util.Collections.singletonList(glyph.getRow().meaningKey), shown);
        assertEquals(Cursor.HAND_CURSOR, target.getCursor().getType());
    }

    @Test
    public void aToolWithoutOptionsShowsNoPage() {
        assertNull(SharedToolbar.byId("CutLinkButton").createToolOptions());
        assertNull(panelFor("CutLinkButton").getOptionsPage());
    }

    @Test
    public void theStateLineNeverShowsTheInstructions() {
        for (BaseButton tool : SharedToolbar.get().getToolbarButtons()) {
            ToolPanel panel = new ToolPanel();
            AutoDriveEditor.buttonManager.makeCurrent(tool.buttonNode);
            if (AutoDriveEditor.buttonManager.getCurrentButton() != tool) continue;
            String state = panel.getStateText(), info = tool.getInfoText();
            if (info != null && !info.isEmpty()) assertNotEquals(tool.getButtonID(), info, state);
            assertTrue(tool.getButtonID() + " short state: " + state, state.length() <= 40);
        }
    }

    @Test
    public void globalMessagesStayInTheTextPanelAndLeaveTheStateLineAlone() {
        ToolPanel panel = panelFor("CutLinkButton");
        BaseButton tool = SharedToolbar.byId("CutLinkButton");
        String scan = "Network scan completed, Checked 14012 Roadmap nodes --- Found 51 nodes overlapping --- Time Taken 38.67ms";
        TextPanel.showInTextArea(scan, true, true);
        assertEquals("the text panel shows the scan result", scan, TextPanel.getMessage());
        assertEquals("the Tool panel keeps the tool's own state", tool.stateText(), panel.getStateText());
    }

    @Test
    public void selectingAnyToolResetsTheStateLineToItsStateOrEmpty() {
        SharedToolbar.get();
        ToolPanel panel = new ToolPanel();
        for (BaseButton tool : SharedToolbar.get().getToolbarButtons()) {
            TextPanel.showToolState("stale line of the previous tool");
            AutoDriveEditor.buttonManager.makeCurrent(tool.buttonNode);
            if (AutoDriveEditor.buttonManager.getCurrentButton() != tool) continue;
            assertEquals(tool.getButtonID(), tool.stateText(), panel.getStateText());
        }
    }

    @Test
    public void withoutToolThePanelIsEmpty() {
        SharedToolbar.get();
        // only during start-up is there no tool
        ButtonManager.currentButton = null;
        ToolPanel panel = new ToolPanel();
        panel.refresh(true);
        assertEquals(0, panel.getComponentCount());
    }
}
