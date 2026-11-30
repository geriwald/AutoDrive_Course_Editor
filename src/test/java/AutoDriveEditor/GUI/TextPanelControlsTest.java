package AutoDriveEditor.GUI;

import AutoDriveEditor.Locale.LocaleManager;
import org.junit.BeforeClass;
import org.junit.Test;

import static org.junit.Assert.*;

public class TextPanelControlsTest {

    @BeforeClass
    public static void setUp() {
        System.setProperty("java.awt.headless", "true");
        LocaleManager.setLocale();
        new TextPanel();
    }

    @Test
    public void controlsInTheInfotextAreStyled() {
        TextPanel.showInTextArea("select end node to complete or right click to cancel", true, false);
        assertEquals("select end node to complete or right click to cancel", TextPanel.getMessage());
        String shown = TextPanel.textArea.getText();
        // the editor rewrites the span, but the style stays
        assertTrue(shown, shown.contains("<b>right click</b>"));
    }

    @Test
    public void messagesStillAppendLineByLine() {
        TextPanel.showInTextArea("first", true, false);
        TextPanel.showInTextArea("Hold Ctrl", false, false);
        assertEquals("first\nHold Ctrl", TextPanel.getMessage());
        assertTrue(TextPanel.textArea.getText().contains("Ctrl"));
    }
}
