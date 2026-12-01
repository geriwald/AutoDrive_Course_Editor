package AutoDriveEditor.GUI.View;

import AutoDriveEditor.AutoDriveEditor;
import AutoDriveEditor.Locale.LocaleManager;
import AutoDriveEditor.Managers.IconManager;
import com.formdev.flatlaf.extras.FlatSVGIcon;
import org.junit.BeforeClass;
import org.junit.Test;

import javax.swing.*;
import java.awt.*;
import java.util.ArrayList;
import java.util.List;

import static org.junit.Assert.*;

/** The title bar of every dockable panel: a pin to float or dock it, and a rule under it. */
public class DockablePanelChromeTest {

    @BeforeClass
    public static void setUp() {
        System.setProperty("java.awt.headless", "true");
        LocaleManager.setLocale();
        if (AutoDriveEditor.iconManager == null) AutoDriveEditor.iconManager = new IconManager();
    }

    private static DockablePanel panel() {
        return new DockablePanel(ViewItem.LEGEND_PANEL, "panel_legend_title", new PanelState("test"), false, new JPanel());
    }

    private static JComponent header(DockablePanel p) {
        return (JComponent) ((BorderLayout) p.getFrame().getLayout()).getLayoutComponent(BorderLayout.NORTH);
    }

    private static <T extends Component> List<T> find(Container root, Class<T> type) {
        List<T> found = new ArrayList<>();
        for (Component c : root.getComponents()) {
            if (type.isInstance(c)) found.add(type.cast(c));
            if (c instanceof Container) found.addAll(find((Container) c, type));
        }
        return found;
    }

    private static JButton pin(DockablePanel p) {
        for (JButton b : find(header(p), JButton.class)) if (b.getIcon() instanceof FlatSVGIcon && ((FlatSVGIcon) b.getIcon()).getName().contains("pin")) return b;
        fail("no pin button in the title bar");
        return null;
    }

    @Test
    public void theTitleBarHasNoFloatOrDockText() {
        for (JButton b : find(header(panel()), JButton.class)) {
            assertNotEquals("Float", b.getText());
            assertNotEquals("Dock", b.getText());
        }
    }

    @Test
    public void aDockedPanelShowsAPinnedPinThatFloatsIt() {
        DockablePanel p = panel();
        JButton pin = pin(p);
        assertEquals("", pin.getText());
        assertTrue(((FlatSVGIcon) pin.getIcon()).getName().endsWith("/pin_icon.svg"));
        assertEquals("Float", pin.getToolTipText());

        pin.doClick();

        assertTrue(p.isFloating());
        assertTrue(((FlatSVGIcon) pin.getIcon()).getName().endsWith("/unpin_icon.svg"));
        assertEquals("Dock", pin.getToolTipText());

        pin.doClick();
        assertFalse(p.isFloating());
        assertTrue(((FlatSVGIcon) pin.getIcon()).getName().endsWith("/pin_icon.svg"));
    }

    @Test
    public void theCloseButtonStays() {
        boolean close = false;
        for (JButton b : find(header(panel()), JButton.class)) close |= "×".equals(b.getText());
        assertTrue(close);
    }

    @Test
    public void aThinRuleSeparatesTheTitleBarFromTheContent() {
        DockablePanel p = panel();
        List<JSeparator> rules = find(header(p), JSeparator.class);
        assertEquals(1, rules.size());
        assertEquals(SwingConstants.HORIZONTAL, rules.get(0).getOrientation());
        // the rule sits under the title row, across the whole width
        Container bar = rules.get(0).getParent();
        assertEquals(BorderLayout.SOUTH, ((BorderLayout) bar.getLayout()).getConstraints(rules.get(0)));
    }
}
