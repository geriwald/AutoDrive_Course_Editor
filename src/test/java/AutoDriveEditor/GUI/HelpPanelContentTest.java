package AutoDriveEditor.GUI;

import AutoDriveEditor.AutoDriveEditor;
import AutoDriveEditor.GUI.Buttons.BaseButton;
import AutoDriveEditor.GUI.Help.ControlsTable;
import AutoDriveEditor.GUI.Help.GestureGlyph;
import AutoDriveEditor.GUI.Help.GuidePanel;
import AutoDriveEditor.GUI.Help.LegendSymbols;
import AutoDriveEditor.GUI.Help.WrappedText;
import AutoDriveEditor.GUI.ToolPanel.ToolPanel;
import org.junit.After;
import org.junit.Test;

import javax.swing.*;
import java.awt.*;
import java.util.ArrayList;
import java.util.List;

import static org.junit.Assert.*;

/** The Help panel shows what the tool does and its gestures; the Tool panel above it has the name and the settings (spec 8). */
public class HelpPanelContentTest {

    private static <T> List<T> all(Container c, Class<T> type) {
        List<T> into = new ArrayList<>();
        collect(c, type, into);
        return into;
    }

    private static <T> void collect(Container c, Class<T> type, List<T> into) {
        for (Component ch : c.getComponents()) {
            if (type.isInstance(ch)) into.add(type.cast(ch));
            if (ch instanceof Container) collect((Container) ch, type, into);
        }
    }

    private static GuidePanel helpFor(String id) {
        SharedToolbar.get();
        AutoDriveEditor.buttonManager.makeCurrent(SharedToolbar.byId(id).buttonNode);
        GuidePanel guide = new GuidePanel();
        guide.refresh(true);
        return guide;
    }

    @After
    public void back() { AutoDriveEditor.buttonManager.deSelectAll(); }

    @Test
    public void theHelpStartsWithTheToolIconAndNameThenStepsAndControls() {
        for (BaseButton b : SharedToolbar.get().getToolbarButtons()) {
            if (!(b.getButton() instanceof javax.swing.JToggleButton) || !b.getButton().isVisible()) continue;
            String id = b.getButtonID();
            GuidePanel guide = helpFor(id);
            JLabel header = guide.getHeaderLabel();
            assertEquals(id, ToolPanel.toolName(b), header.getText());
            assertNotNull(id + " icon", header.getIcon());
            assertTrue(id + " bold", header.getFont().isBold());
            assertSame(id + " header first", header, firstLabel(guide));
            List<String> titles = new ArrayList<>();
            for (JLabel l : all(guide, JLabel.class)) if (l != header && l.getFont().isBold()) titles.add(l.getText());
            assertTrue(id + " " + titles, titles.indexOf("Steps") >= 0 && titles.indexOf("Steps") < titles.indexOf("Controls"));
            assertFalse(id, titles.contains("Mouse"));
            ControlsTable table = all(guide, ControlsTable.class).get(0);
            assertEquals(id, b.controls().rows().size(), table.rowCount());
            // shortcut key caps live in the Tool panel header, not in the Help
            for (LegendSymbols.KeyCaps caps : all(guide, LegendSymbols.KeyCaps.class)) {
                assertTrue(id, isInside(caps, table));
            }
        }
    }

    private static JLabel firstLabel(Container c) {
        for (Component ch : c.getComponents()) {
            if (ch instanceof JLabel) return (JLabel) ch;
            if (ch instanceof Container) {
                JLabel l = firstLabel((Container) ch);
                if (l != null) return l;
            }
        }
        return null;
    }

    private static boolean isInside(Component c, Container root) {
        for (Component p = c; p != null; p = p.getParent()) if (p == root) return true;
        return false;
    }

    @Test
    public void theControlsTableHasLightGridLines() {
        ControlsTable table = all(helpFor("NodeButton"), ControlsTable.class).get(0);
        Color grid = table.gridColour(), bg = UIManager.getColor("Panel.background"), fg = UIManager.getColor("Label.foreground");
        assertNotEquals(bg, grid);
        assertTrue("grid " + grid + " is nearer the background than the text", distance(grid, bg) < distance(grid, fg));
    }

    private static int distance(Color a, Color b) {
        return Math.abs(a.getRed() - b.getRed()) + Math.abs(a.getGreen() - b.getGreen()) + Math.abs(a.getBlue() - b.getBlue());
    }

    @Test
    public void showingAControlHighlightsItsRow() {
        GuidePanel guide = helpFor("LinkButton");
        guide.setShowShortcuts(true);
        String key = SharedToolbar.byId("LinkButton").controls().rows().get(2).meaningKey;
        guide.showControl(key);
        ControlsTable table = all(guide, ControlsTable.class).get(0);
        assertEquals("back from the Shortcuts view", key, table.highlightedKey());
        assertNotEquals(table.rowComponent(0).getBackground(), table.rowComponent(2).getBackground());
        assertTrue(table.rowComponent(2).isOpaque());
    }

    @Test
    public void theSelectToolHelpShowsTheMouseSummary() {
        GuidePanel guide = helpFor("MultiSelectButton");
        assertTrue(all(guide, GestureGlyph.class).size() >= 5);
    }

    @Test
    public void theHelpTextIsOneStepSmallerThanTheBaseFont() {
        float base = UIManager.getFont("Label.font").getSize2D(), body = base - 1;
        for (String id : new String[]{"LinkButton", "MultiSelectButton"}) {
            GuidePanel guide = helpFor(id);
            assertEquals(id + " body", body, GuidePanel.bodyFont().getSize2D(), 0.01);
            for (WrappedText t : all(guide, WrappedText.class)) assertEquals(id + ": " + t.getText(), body, t.getFont().getSize2D(), 0.01);
            for (JLabel l : all(guide, JLabel.class)) {
                if (l == guide.getHeaderLabel()) assertEquals(id + " title", body * 1.2f, l.getFont().getSize2D(), 0.01);
                else if (l.getText() != null && (l.getText().equals("Steps") || l.getText().equals("Controls")))
                    assertEquals(id + " heading", body, l.getFont().getSize2D(), 0.01);
            }
        }
    }
}
