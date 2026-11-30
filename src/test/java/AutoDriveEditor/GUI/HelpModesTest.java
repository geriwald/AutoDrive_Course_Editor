package AutoDriveEditor.GUI;

import AutoDriveEditor.AutoDriveEditor;
import AutoDriveEditor.GUI.Buttons.BaseButton;
import AutoDriveEditor.GUI.Buttons.LinerLineBaseButton;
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

    private final boolean game = EditorXML.bGameControls;

    @After
    public void restore() {
        EditorXML.bGameControls = game;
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
        for (String id : new String[]{"MultiSelectButton", "AddPrimaryNodeButton", "NormalConnectionButton", "DualConnectionButton", "ReverseConnectionButton"}) {
            BaseButton b = SharedToolbar.byId(id);
            assertNotNull(id, b.modeNames());
            assertEquals(id, 2, b.modeNames().size());
        }
        LinerLineBaseButton oneWay = (LinerLineBaseButton) SharedToolbar.byId("NormalConnectionButton");
        oneWay.setIntermediateSecondary(true);
        assertEquals(1, oneWay.currentMode());
        oneWay.setIntermediateSecondary(false);
        assertEquals(0, oneWay.currentMode());
        assertNull(SharedToolbar.byId("DeleteNodeButton").modeNames());
    }

    private GuidePanel guideFor(String id, boolean gameControls) {
        SharedToolbar.get();
        EditorXML.bGameControls = gameControls;
        AutoDriveEditor.buttonManager.makeCurrent(SharedToolbar.byId(id).buttonNode);
        GuidePanel guide = new GuidePanel();
        guide.refresh(true);
        return guide;
    }

    @Test
    public void theSelectToolShowsOneListInGameControls() {
        GuidePanel guide = guideFor("MultiSelectButton", true);
        for (JLabel l : all(guide, JLabel.class, new ArrayList<>())) {
            assertFalse(l.getText(), String.valueOf(l.getText()).startsWith("With the"));
        }
        for (WrappedText t : all(guide, WrappedText.class, new ArrayList<>())) {
            assertFalse(t.getText(), t.getText().contains("Right click the tool button"));
        }
    }

    @Test
    public void theModeSwitchComesRightUnderTheHeader() {
        for (String id : new String[]{"MultiSelectButton", "AddPrimaryNodeButton", "NormalConnectionButton"}) {
            for (boolean gameControls : new boolean[]{true, false}) {
                GuidePanel guide = guideFor(id, gameControls);
                List<Component> order = new ArrayList<>();
                for (Component c : guide.getComponents()) order.add(c);
                int mode = -1, firstText = -1;
                for (int i = 0; i < order.size(); i++) {
                    if (mode < 0 && !all((Container) order.get(i), ModeSwitchLine.class, new ArrayList<>()).isEmpty() || order.get(i) instanceof ModeSwitchLine) mode = mode < 0 ? i : mode;
                    if (firstText < 0 && order.get(i) instanceof WrappedText) firstText = i;
                }
                assertTrue(id + " has a mode switch", mode >= 0);
                assertTrue(id + " mode switch before the description", mode < firstText);
                for (WrappedText t : all(guide, WrappedText.class, new ArrayList<>())) {
                    assertFalse(id + ": " + t.getText(), t.getText().contains("Right click the tool button"));
                }
            }
        }
    }

    @Test
    public void startAChainIsShort() {
        ResourceBundle en = ResourceBundle.getBundle("locale.AutoDriveEditor", new Locale("en", "US"));
        assertEquals("Start a chain", en.getString("help_game_chain_start"));
    }
}
