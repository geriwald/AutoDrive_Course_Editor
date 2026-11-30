package AutoDriveEditor.GUI;

import AutoDriveEditor.AutoDriveEditor;
import AutoDriveEditor.GUI.Buttons.BaseButton;
import AutoDriveEditor.GUI.Help.GuidePanel;
import AutoDriveEditor.GUI.Help.LegendSymbols;
import AutoDriveEditor.GUI.Help.ModeChip;
import AutoDriveEditor.GUI.Help.WrappedText;
import org.junit.Test;

import java.awt.*;
import java.util.ArrayList;
import java.util.List;

import static org.junit.Assert.*;

/** The tool's shortcut sits as key caps right after the mode chip; no separate "( Shortcut: ... )" line. */
public class HelpHeaderShortcutTest {

    private static <T> List<T> all(Container c, Class<T> type, List<T> into) {
        for (Component ch : c.getComponents()) {
            if (type.isInstance(ch)) into.add(type.cast(ch));
            if (ch instanceof Container) all((Container) ch, type, into);
        }
        return into;
    }

    @Test
    public void theShortcutFollowsTheModeChip() {
        SharedToolbar.get();
        // the One-way tool shares its key with Two-way and Reverse: its tooltip has a cycle hint
        for (String id : new String[]{"AddPrimaryNodeButton", "LineAlignButton", "NormalConnectionButton"}) {
            BaseButton tool = SharedToolbar.byId(id);
            AutoDriveEditor.buttonManager.makeCurrent(tool.buttonNode);
            GuidePanel guide = new GuidePanel();
            guide.refresh(true);
            for (WrappedText t : all(guide, WrappedText.class, new ArrayList<>())) {
                assertFalse(id + ": " + t.getText(), t.getText().contains("Shortcut"));
            }
            ModeChip chip = all(guide, ModeChip.class, new ArrayList<>()).get(0);
            List<LegendSymbols.KeyCaps> caps = all(chip.getParent(), LegendSymbols.KeyCaps.class, new ArrayList<>());
            assertEquals(id + " shortcut caps next to the chip", 1, caps.size());
            assertTrue(id + ": " + tool.getShortcutKey(), tool.getShortcutKey().matches("[A-Za-z0-9 +]+"));
        }
        AutoDriveEditor.buttonManager.deSelectAll();
    }
}
