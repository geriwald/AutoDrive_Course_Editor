package AutoDriveEditor.GUI;

import AutoDriveEditor.GUI.Config.Tabs.ConnectionsTab;
import org.junit.Test;

import javax.swing.*;
import java.awt.*;
import java.util.ArrayList;
import java.util.List;

import static org.junit.Assert.*;

/** Settings › Connections and Settings › Curves lose what the Tool panel now holds (spec 2.5). */
public class SettingsMovedToToolPanelTest {

    private static <T> List<T> all(Container c, Class<T> type, List<T> into) {
        for (Component ch : c.getComponents()) {
            if (type.isInstance(ch)) into.add(type.cast(ch));
            if (ch instanceof Container) all((Container) ch, type, into);
        }
        return into;
    }

    private static List<String> texts(Container c) {
        List<String> out = new ArrayList<>();
        for (JLabel l : all(c, JLabel.class, new ArrayList<>())) if (l.getText() != null) out.add(l.getText().trim());
        return out;
    }

    @Test
    public void connectionsKeepsOnlyTheDisplaySettings() {
        SharedToolbar.get();
        ConnectionsTab tab = new ConnectionsTab();
        List<String> labels = texts(tab);
        assertFalse(labels.toString(), labels.contains("Create End Node"));
        assertFalse(labels.toString(), labels.contains("Linear Line Spacing"));
        assertTrue(labels.toString(), labels.contains("Display Solid Arrows"));
        assertTrue("Max node spacing is back here: " + labels, labels.contains("Max node spacing"));
        assertEquals("the spacing and the transparency sliders", 2, all(tab, JSlider.class, new ArrayList<>()).size());
    }

    @Test
    public void theCurvesTabIsGoneAndTheEditorTabHasTheLegacyAlignmentSetting() {
        SharedToolbar.get();
        assertFalse(AutoDriveEditor.GUI.Config.ConfigGUI.TABS.containsKey("panel_config_list_curves"));
        List<String> labels = texts(new AutoDriveEditor.GUI.Config.Tabs.EditorTab());
        assertTrue(labels.toString(), labels.contains("Display legacy alignment tools (H, V, Z)"));
        assertFalse(labels.toString(), labels.toString().contains("Reopen"));
    }
}
