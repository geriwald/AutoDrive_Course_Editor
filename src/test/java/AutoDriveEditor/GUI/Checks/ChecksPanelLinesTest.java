package AutoDriveEditor.GUI.Checks;

import AutoDriveEditor.RoadNetwork.LinkKinds;
import AutoDriveEditor.RoadNetwork.LinkType;
import AutoDriveEditor.RoadNetwork.MapNode;
import org.junit.Test;

import javax.swing.*;
import java.awt.*;
import java.util.Arrays;

import static org.junit.Assert.*;

/** The Checks actions sit on the line they fix (AC12). */
public class ChecksPanelLinesTest {

    private static JButton button(Container line, String text) {
        for (Component c : line.getComponents()) {
            if (c instanceof JButton && text.equals(((JButton) c).getText()) && c.isVisible()) return (JButton) c;
            if (c instanceof Container) {
                JButton b = button((Container) c, text);
                if (b != null) return b;
            }
        }
        return null;
    }

    @Test
    public void linkedToItselfLongLinksAndAMissingHeightmapShowTheirActionOnTheirLine() {
        AutoDriveEditor.Locale.LocaleManager.setLocale();
        MapNode a = new MapNode(1, 0, 50, 0, 0, false), b = new MapNode(2, 100, 50, 0, 0, false);
        LinkKinds.set(a, b, LinkType.TWO_WAY);
        a.outgoing.add(a);
        ChecksRunner.Report report = ChecksRunner.compute(new ChecksRunner.Inputs(NetworkSnapshot.of(Arrays.asList(a, b)), false,
                "none", 0, 0, 1, 1024, 1024, 0.1, (x, z) -> 50.0));
        ChecksPanel panel = new ChecksPanel();
        panel.show(report);
        assertNotNull("Fix on the inconsistent links line", button(panel.lineOf(ChecksRunner.Check.LINKS), "Fix links"));
        assertNotNull("Subdivide on the long links line", button(panel.lineOf(ChecksRunner.Check.LONG_SEGMENTS), "Subdivide"));
        assertNotNull("Load heightmap on the heightmap line", button(panel.lineOf(ChecksRunner.Check.HEIGHTMAP), "Load heightmap…"));
        assertNull("no Fix on the dead ends line", button(panel.lineOf(ChecksRunner.Check.DEAD_ENDS), "Fix links"));
    }
}
