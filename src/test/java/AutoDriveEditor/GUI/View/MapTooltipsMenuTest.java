package AutoDriveEditor.GUI.View;

import AutoDriveEditor.GUI.Labels.MapTooltips;
import org.junit.After;
import org.junit.Test;

import javax.swing.*;
import java.awt.*;
import java.util.ArrayList;
import java.util.List;

import static org.junit.Assert.*;

/** The View menu's Map tooltips radio group, in step with the setting. */
public class MapTooltipsMenuTest {

    @After
    public void reset() {
        MapTooltips.set(MapTooltips.SIMPLE);
    }

    private static List<JRadioButtonMenuItem> radios(JMenu menu) {
        List<JRadioButtonMenuItem> found = new ArrayList<>();
        for (Component c : menu.getMenuComponents()) {
            if (c instanceof JRadioButtonMenuItem) found.add((JRadioButtonMenuItem) c);
            if (c instanceof JMenu) found.addAll(radios((JMenu) c));
        }
        return found;
    }

    @Test
    public void oneRadioPerModeInStepWithTheSetting() {
        MapTooltips.set(MapTooltips.SIMPLE);
        List<JRadioButtonMenuItem> items = radios(ViewMenu.create());
        assertEquals(3, items.size());
        assertTrue(items.get(1).isSelected());
        items.get(2).doClick();
        assertEquals(MapTooltips.DETAILED, MapTooltips.current());
        MapTooltips.set(MapTooltips.OFF);
        assertTrue(items.get(0).isSelected());
        assertFalse(items.get(2).isSelected());
    }
}
