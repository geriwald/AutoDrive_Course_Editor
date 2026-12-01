package AutoDriveEditor.GUI;

import AutoDriveEditor.GUI.Config.Tabs.ConnectionsTab;
import AutoDriveEditor.GUI.Config.Tabs.CurvesTab;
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
        assertEquals("only the transparency slider is left", 1, all(tab, JSlider.class, new ArrayList<>()).size());
    }

    @Test
    public void curvesLosesTheDefaultsAndTheDeadNodeSliders() {
        SharedToolbar.get();
        CurvesTab tab = new CurvesTab();
        List<String> labels = texts(tab);
        for (String gone : new String[]{"Maximum Nodes", "Default Nodes", "Default Priority", "Default Type"}) {
            assertFalse(gone, labels.contains(gone));
        }
        assertTrue(all(tab, JRadioButton.class, new ArrayList<>()).isEmpty());
    }
}
