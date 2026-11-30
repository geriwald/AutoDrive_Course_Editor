package AutoDriveEditor.Classes.UI_Components;

import AutoDriveEditor.Locale.LocaleManager;
import com.formdev.flatlaf.FlatClientProperties;
import org.junit.BeforeClass;
import org.junit.Test;

import javax.swing.*;
import java.awt.*;

import static org.junit.Assert.*;

/** The dropdowns of the Action Bar open in their own window, above the docked and floating panels. */
public class PopoutJPanelTest {

    @BeforeClass
    public static void setUp() {
        System.setProperty("java.awt.headless", "true");
        LocaleManager.setLocale();
    }

    @Test
    public void dropdownsAskForAHeavyWeightPopup() {
        PopoutJPanel panel = new PopoutJPanel(new FlowLayout(), "", PopoutJPanel.Justification.LEFT, false);
        assertEquals(Boolean.TRUE, panel.getClientProperty(FlatClientProperties.POPUP_FORCE_HEAVY_WEIGHT));
    }

    @Test
    public void theDropdownOpensUnderItsButtonOnScreen() {
        PopoutJPanel panel = new PopoutJPanel(new FlowLayout(), "", PopoutJPanel.Justification.LEFT, false);
        Point p = panel.screenLocationUnder(new Point(500, 40), 30, 60, 120);
        assertEquals(new Point(500, 42 + 30), p);
        PopoutJPanel right = new PopoutJPanel(new FlowLayout(), "", PopoutJPanel.Justification.RIGHT, false);
        assertEquals(new Point(500 + 60 - 120, 72), right.screenLocationUnder(new Point(500, 40), 30, 60, 120));
    }

    // docked at the bottom of the map (curve panel)

    private static final Dimension PANEL = new Dimension(300, 120);

    @Test
    public void dockedPanelSitsCentredAtTheBottomOfTheMap() {
        Rectangle map = new Rectangle(100, 50, 1000, 700);
        Rectangle screen = new Rectangle(0, 0, 1920, 1080);
        Point p = PopoutJPanel.dockAtBottom(map, screen, PANEL, 10);
        assertEquals(new Point(100 + 500 - 150, 50 + 700 - 120 - 10), p);
    }

    @Test
    public void dockedPanelStaysAboveTheTaskbarWhenTheMapRunsUnderIt() {
        // the window reaches below the work area (taskbar at the bottom, 40 px)
        Rectangle map = new Rectangle(0, 80, 1920, 1000);
        Rectangle workArea = new Rectangle(0, 0, 1920, 1040);
        Point p = PopoutJPanel.dockAtBottom(map, workArea, PANEL, 10);
        assertEquals(1040 - 120 - 10, p.y);
        assertTrue(p.y + PANEL.height <= workArea.y + workArea.height);
    }

    @Test
    public void dockedPanelStaysInsideAMapPartlyOffScreenToTheRight() {
        Rectangle map = new Rectangle(1500, 100, 1000, 600);
        Rectangle screen = new Rectangle(0, 0, 1920, 1080);
        Point p = PopoutJPanel.dockAtBottom(map, screen, PANEL, 10);
        // centred on the visible part of the map, 1500..1920
        assertEquals(1500 + 210 - 150, p.x);
        assertTrue(p.x >= 1500 && p.x + PANEL.width <= 1920);
    }

    @Test
    public void dockedPanelNeverGoesAboveTheVisibleTopWhenTheMapIsTooShort() {
        Rectangle map = new Rectangle(0, 500, 800, 100);
        Rectangle screen = new Rectangle(0, 0, 1920, 1080);
        Point p = PopoutJPanel.dockAtBottom(map, screen, PANEL, 10);
        assertEquals(500, p.y);
    }

    @Test
    public void dockedPanelWiderThanTheMapStartsAtItsLeftEdge() {
        Rectangle map = new Rectangle(40, 0, 200, 600);
        Rectangle screen = new Rectangle(0, 0, 1920, 1080);
        assertEquals(40, PopoutJPanel.dockAtBottom(map, screen, PANEL, 10).x);
    }

    // floating (the curve panel moved by its grip)

    @Test
    public void aFloatingPanelStaysWhereItWasPut() {
        Rectangle screen = new Rectangle(0, 0, 1920, 1040);
        assertEquals(new Point(300, 200), PopoutJPanel.clampToArea(new Point(300, 200), PANEL, screen));
    }

    @Test
    public void aFloatingPanelIsPulledBackInsideTheWorkArea() {
        Rectangle workArea = new Rectangle(0, 0, 1920, 1040);
        assertEquals(new Point(1920 - 300, 1040 - 120), PopoutJPanel.clampToArea(new Point(1900, 1030), PANEL, workArea));
        assertEquals(new Point(0, 0), PopoutJPanel.clampToArea(new Point(-50, -80), PANEL, workArea));
    }

    @Test
    public void aFloatingPanelOnASecondScreenUsesThatScreen() {
        Rectangle right = new Rectangle(1920, 0, 1280, 1024);
        assertEquals(new Point(1920, 500), PopoutJPanel.clampToArea(new Point(1800, 500), PANEL, right));
    }
}
