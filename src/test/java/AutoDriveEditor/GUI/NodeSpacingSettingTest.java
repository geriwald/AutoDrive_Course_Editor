package AutoDriveEditor.GUI;

import AutoDriveEditor.Classes.Util_Classes.NodeSpacing;
import AutoDriveEditor.GUI.Buttons.Toolbar.Nodes.LinkButton;
import AutoDriveEditor.GUI.Config.Tabs.ConnectionsTab;
import AutoDriveEditor.GUI.Help.GestureRow;
import AutoDriveEditor.GUI.Help.MouseControls;
import AutoDriveEditor.GUI.ToolPanel.MapRefresh;
import AutoDriveEditor.GUI.ToolPanel.ToolPanel;
import AutoDriveEditor.XMLConfig.EditorXML;
import AutoDriveEditor.XMLConfig.ToolSettings;
import org.junit.After;
import org.junit.Before;
import org.junit.Test;

import javax.swing.*;
import java.awt.*;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.ResourceBundle;

import static org.junit.Assert.*;

/** Spacing is automatic on curves: Max node spacing is a Settings › Connections setting again, and Ctrl + wheel is gone. */
public class NodeSpacingSettingTest {

    private double saved;
    private int savedSpeed;
    private double savedAccel;

    @Before
    public void save() {
        SharedToolbar.get();
        saved = ToolSettings.getSpacing();
        savedSpeed = ToolSettings.getTargetSpeed();
        savedAccel = ToolSettings.getLateralAcceleration();
    }

    @After
    public void restore() {
        ToolSettings.setSpacing(saved);
        ToolSettings.setTargetSpeed(savedSpeed);
        ToolSettings.setLateralAcceleration(savedAccel);
        AutoDriveEditor.AutoDriveEditor.buttonManager.deSelectAll();
    }

    private static <T> List<T> all(Container c, Class<T> type) {
        List<T> into = new ArrayList<>();
        for (Component ch : c.getComponents()) {
            if (type.isInstance(ch)) into.add(type.cast(ch));
            if (ch instanceof Container) into.addAll(all((Container) ch, type));
        }
        return into;
    }

    private static JSlider spacingSlider(Container tab) {
        for (JSlider s : all(tab, JSlider.class)) if (s.getMaximum() == NodeSpacing.SLIDER_MAX_INDEX) return s;
        throw new AssertionError("no spacing slider");
    }

    private static boolean hasLabel(Container c, String text) {
        for (JLabel l : all(c, JLabel.class)) if (text.equals(l.getText())) return true;
        return false;
    }

    @Test
    public void connectionsSetsTheTargetSpeedNextToTheMaxNodeSpacing() {
        ToolSettings.setTargetSpeed(40);
        ConnectionsTab tab = new ConnectionsTab();
        JComboBox<?> box = null;
        for (JComboBox<?> c : all(tab, JComboBox.class)) if (c.getName() != null && c.getName().equals("TargetSpeed")) box = c;
        assertNotNull("a Target speed choice", box);
        assertEquals(6, box.getItemCount());
        assertEquals("No limit", box.getItemAt(0).toString());
        assertEquals("50 km/h", box.getItemAt(2).toString());
        assertEquals("40 km/h", box.getSelectedItem().toString());
        assertTrue("the tooltip names AutoDrive's Corner speed", box.getToolTipText().contains("Corner speed"));
        int before = MapRefresh.requests();
        box.setSelectedIndex(0);
        assertEquals(AutoDriveEditor.Classes.Util_Classes.TargetSpeed.NO_LIMIT, ToolSettings.getTargetSpeed());
        assertTrue(MapRefresh.requests() > before);
    }

    @Test
    public void connectionsSetsTheMaxLateralAccelerationFromOneToFive() {
        ToolSettings.setLateralAcceleration(3);
        ConnectionsTab tab = new ConnectionsTab();
        JSpinner spinner = null;
        for (JSpinner c : all(tab, JSpinner.class)) if ("LateralAcceleration".equals(c.getName())) spinner = c;
        assertNotNull("a Max lateral acceleration field", spinner);
        assertTrue(hasLabel(tab, "Max lateral acceleration"));
        assertTrue(hasLabel(tab, "m/s\u00b2"));
        SpinnerNumberModel model = (SpinnerNumberModel) spinner.getModel();
        assertEquals(1.0, ((Number) model.getMinimum()).doubleValue(), 0);
        assertEquals(5.0, ((Number) model.getMaximum()).doubleValue(), 0);
        assertEquals(3.0, ((Number) spinner.getValue()).doubleValue(), 1e-9);
        assertTrue("the tooltip says it is to calibrate in game", spinner.getToolTipText().contains("calibrat"));
        int before = MapRefresh.requests();
        spinner.setValue(4.5);
        assertEquals(4.5, ToolSettings.getLateralAcceleration(), 1e-9);
        assertTrue(MapRefresh.requests() > before);
    }

    @Test
    public void connectionsSetsTheMaxNodeSpacingFromOneToTwelveMetres() {
        ToolSettings.setSpacing(7);
        ConnectionsTab tab = new ConnectionsTab();
        JSlider slider = spacingSlider(tab);
        assertEquals(0, slider.getMinimum());
        assertEquals(NodeSpacing.toSliderIndex(7), slider.getValue());
        assertTrue(hasLabel(tab, "7.0 m"));
        int before = MapRefresh.requests();
        slider.setValue(NodeSpacing.SLIDER_MAX_INDEX);
        assertEquals(12.0, ToolSettings.getSpacing(), 1e-9);
        assertEquals(12.0, EditorXML.linearLineNodeDistance, 1e-9);
        assertTrue("shown beside the slider", hasLabel(tab, "12.0 m"));
        assertTrue("pending paths follow at once", MapRefresh.requests() > before);
        slider.setValue(NodeSpacing.toSliderIndex(4.5));
        assertEquals(4.5, ToolSettings.getSpacing(), 1e-9);
    }

    @Test
    public void theToolPanelNoLongerHasASpacingSlider() {
        ToolPanel p = new ToolPanel();
        AutoDriveEditor.AutoDriveEditor.buttonManager.makeCurrent(SharedToolbar.byId("LinkButton").buttonNode);
        p.refresh(true);
        assertTrue(all(p, JSlider.class).isEmpty());
        assertFalse(hasLabel(p, "Max node spacing"));
    }

    @Test
    public void ctrlWheelIsNoLongerASpacingGesture() {
        LinkButton link = (LinkButton) SharedToolbar.byId("LinkButton");
        for (GestureRow r : link.controls().rows()) assertFalse(r.meaningKey, r.meaningKey.contains("wheel"));
        for (boolean middle : new boolean[]{false, true})
            for (GestureRow r : MouseControls.rows(middle)) assertFalse(r.meaningKey, r.meaningKey.contains("spacing"));
        ResourceBundle en = ResourceBundle.getBundle("locale.AutoDriveEditor", new Locale("en", "US"));
        assertFalse(en.containsKey("controls_link_ctrl_wheel"));
        assertFalse(en.containsKey("help_mouse_ctrl_wheel_spacing"));
        assertFalse(en.getString("help_tool_LinkButton_steps").contains("wheel"));
    }
}
