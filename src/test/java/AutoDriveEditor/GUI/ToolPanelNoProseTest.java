package AutoDriveEditor.GUI;

import AutoDriveEditor.AutoDriveEditor;
import AutoDriveEditor.GUI.Buttons.BaseButton;
import AutoDriveEditor.GUI.Buttons.Toolbar.Nodes.LinkButton;
import AutoDriveEditor.GUI.Help.WrappedText;
import AutoDriveEditor.GUI.ToolPanel.ToolPanel;
import org.junit.After;
import org.junit.Test;

import javax.swing.*;
import java.awt.*;
import java.util.Locale;
import java.util.ResourceBundle;

import static org.junit.Assert.*;

/**
 * The Tool panel holds the state line, the options and the available commands: no explanation
 * prose. What the panel used to explain lives in Help › Steps, nothing lost.
 */
public class ToolPanelNoProseTest {

    private static final ResourceBundle EN = ResourceBundle.getBundle("locale.AutoDriveEditor", new Locale("en", "US"));
    static final int MAX = 40;

    @After
    public void back() { AutoDriveEditor.buttonManager.deSelectAll(); }

    private static void assertNoProse(String id, Container c, Component name) {
        for (Component ch : c.getComponents()) {
            if (ch == name) continue;
            String text = ch instanceof JLabel ? ((JLabel) ch).getText() : ch instanceof WrappedText ? ((WrappedText) ch).getText()
                    : ch instanceof AbstractButton ? ((AbstractButton) ch).getText() : null;
            if (text != null) assertTrue(id + " prose in the Tool panel: " + text, text.replaceAll("<[^>]*>", "").length() <= MAX);
            if (ch instanceof Container) assertNoProse(id, (Container) ch, name);
        }
    }

    @Test
    public void noToolPageExplainsAnything() {
        for (BaseButton tool : SharedToolbar.get().getToolbarButtons()) {
            if (!(tool.getButton() instanceof JToggleButton)) continue;
            ToolPanel panel = new ToolPanel();
            AutoDriveEditor.buttonManager.makeCurrent(tool.buttonNode);
            if (AutoDriveEditor.buttonManager.getCurrentButton() != tool) continue;
            panel.refresh(true);
            assertNoProse(tool.getButtonID(), panel, panel.getNameLabel());
        }
    }

    @Test
    public void theInstructionFactsLiveInTheHelpSteps() {
        assertTrue("Select: an area also removes nodes already selected",
                EN.getString("help_tool_MultiSelectButton_steps").contains("already selected"));
        assertTrue("Spread: other nodes go on the line between the two farthest ones",
                EN.getString("help_tool_DistributeEvenlyButton_steps").contains("two farthest"));
    }
}
