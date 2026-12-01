package AutoDriveEditor.GUI.View;

import net.miginfocom.swing.MigLayout;
import org.junit.BeforeClass;
import org.junit.Test;

import javax.swing.*;
import java.awt.*;

import static org.junit.Assert.*;

/**
 * A panel docked at its natural height (the Tool panel) is always as tall as its content, alone in
 * the column or not, and follows its content when it changes.
 */
public class DockablePanelNaturalHeightTest {

    private static JPanel column() {
        JPanel column = new JPanel(new MigLayout(DockablePanel.DOCK_LAYOUT, DockablePanel.DOCK_COLUMNS));
        column.setSize(DockablePanel.DOCK_WIDTH, 900);
        return column;
    }

    private static void layout(Container c) {
        c.doLayout();
        for (Component ch : c.getComponents()) if (ch instanceof Container) layout((Container) ch);
    }

    private static JPanel content(int rows) {
        JPanel content = new JPanel(new MigLayout("wrap 1, insets 0, gap 0 4"));
        for (int i = 0; i < rows; i++) content.add(new JLabel("row " + i));
        return content;
    }

    @Test
    public void aloneInTheColumnItKeepsItsNaturalHeight() {
        DockablePanel panel = new DockablePanel(ViewItem.TOOL_PANEL, "panel_tool_title", new PanelState("TestNatural1", true), false, content(3));
        JPanel column = column();
        column.add(panel.getFrame(), DockablePanel.dockConstraint(false));
        layout(column);
        assertEquals(panel.getFrame().getPreferredSize().height, panel.getFrame().getHeight());
        assertTrue(panel.getFrame().getHeight() < 300);
    }

    @Test
    public void itFollowsItsContentWhenTheContentChanges() {
        JPanel content = content(2);
        DockablePanel panel = new DockablePanel(ViewItem.TOOL_PANEL, "panel_tool_title", new PanelState("TestNatural2", true), false, content);
        JPanel column = column();
        column.add(panel.getFrame(), DockablePanel.dockConstraint(false));
        column.add(new JPanel(), DockablePanel.dockConstraint(true));
        layout(column);
        column.validate();
        int before = panel.getFrame().getHeight();
        for (int i = 0; i < 6; i++) content.add(new JLabel("more " + i));
        content.revalidate();
        // Swing validates from the nearest validate root: a scroll pane would stop the new
        // layout there, and the column would keep the old height
        JScrollPane scroll = (JScrollPane) ((BorderLayout) panel.getFrame().getLayout()).getLayoutComponent(BorderLayout.CENTER);
        assertFalse("the content change reaches the column", scroll.isValidateRoot());
        layout(column);
        assertTrue(panel.getFrame().getHeight() > before);
        assertEquals(panel.getFrame().getPreferredSize().height, panel.getFrame().getHeight());
    }

    @BeforeClass
    public static void locale() { AutoDriveEditor.Locale.LocaleManager.setLocale(); }

    @Test
    public void aFillingPanelStillScrollsItsOwnContent() {
        DockablePanel panel = new DockablePanel(ViewItem.HELP_PANEL, "panel_help_title", new PanelState("TestNatural3", true), true, content(3));
        JScrollPane scroll = (JScrollPane) ((BorderLayout) panel.getFrame().getLayout()).getLayoutComponent(BorderLayout.CENTER);
        assertTrue("a filling panel is a validate root, as before", scroll.isValidateRoot());
    }
}
