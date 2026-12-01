package AutoDriveEditor.GUI;

import AutoDriveEditor.AutoDriveEditor;
import AutoDriveEditor.GUI.Buttons.BaseButton;
import AutoDriveEditor.GUI.Help.GestureGlyph;
import AutoDriveEditor.GUI.Help.GuidePanel;
import AutoDriveEditor.GUI.Help.LegendSymbols;
import AutoDriveEditor.GUI.Help.WrappedText;
import AutoDriveEditor.GUI.ToolPanel.ToolPanel;
import org.junit.After;
import org.junit.Test;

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
    public void noToolHelpRepeatsTheNameAndShortcutOfTheToolPanel() {
        for (BaseButton b : SharedToolbar.get().getToolbarButtons()) {
            if (!(b.getButton() instanceof javax.swing.JToggleButton) || !b.getButton().isVisible()) continue;
            GuidePanel guide = helpFor(b.getButtonID());
            // key caps only inside gesture rows (Ctrl + wheel), never as a shortcut line
            for (Component top : guide.getComponents()) {
                if (top instanceof Container && all((Container) top, GestureGlyph.class).isEmpty() && !(top instanceof GestureGlyph)) {
                    assertTrue(b.getButtonID(), all((Container) top, LegendSymbols.KeyCaps.class).isEmpty() && !(top instanceof LegendSymbols.KeyCaps));
                }
            }
            String name = ToolPanel.toolName(b);
            for (WrappedText t : all(guide, WrappedText.class)) assertNotEquals(b.getButtonID(), name, t.getText());
        }
    }

    @Test
    public void theSelectToolHelpShowsTheMouseSummary() {
        GuidePanel guide = helpFor("MultiSelectButton");
        assertTrue(all(guide, GestureGlyph.class).size() >= 5);
    }
}
