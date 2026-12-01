package AutoDriveEditor.GUI;

import AutoDriveEditor.AutoDriveEditor;
import AutoDriveEditor.GUI.Buttons.BaseButton;
import AutoDriveEditor.GUI.Help.GuidePanel;
import AutoDriveEditor.GUI.Help.ModeSwitchLine;
import AutoDriveEditor.GUI.Help.WrappedText;
import AutoDriveEditor.XMLConfig.EditorXML;
import org.junit.After;
import org.junit.Test;

import javax.swing.*;
import java.awt.*;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.ResourceBundle;

import static org.junit.Assert.*;

public class HelpModesTest {

    @After
    public void restore() {
        AutoDriveEditor.buttonManager.deSelectAll();
    }

    private static <T> List<T> all(Container c, Class<T> type, List<T> into) {
        for (Component ch : c.getComponents()) {
            if (type.isInstance(ch)) into.add(type.cast(ch));
            if (ch instanceof Container) all((Container) ch, type, into);
        }
        return into;
    }

    @Test
    public void theModedToolsNameTheirModes() {
        SharedToolbar.get();
        for (String id : new String[]{"MultiSelectButton"}) {
            BaseButton b = SharedToolbar.byId(id);
            assertNotNull(id, b.modeNames());
            assertEquals(id, 2, b.modeNames().size());
        }
        assertNull(SharedToolbar.byId("DeleteNodeButton").modeNames());
    }

    private GuidePanel guideFor(String id, boolean gameControls) {
        SharedToolbar.get();
        AutoDriveEditor.buttonManager.makeCurrent(SharedToolbar.byId(id).buttonNode);
        GuidePanel guide = new GuidePanel();
        guide.refresh(true);
        return guide;
    }

    @Test
    public void startAChainIsShort() {
        ResourceBundle en = ResourceBundle.getBundle("locale.AutoDriveEditor", new Locale("en", "US"));
        assertEquals("Start a chain", en.getString("help_game_chain_start"));
    }
}
