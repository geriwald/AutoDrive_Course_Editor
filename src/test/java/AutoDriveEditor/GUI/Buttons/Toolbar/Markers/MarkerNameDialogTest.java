package AutoDriveEditor.GUI.Buttons.Toolbar.Markers;

import org.junit.Test;

import javax.swing.*;
import java.awt.*;
import java.awt.event.KeyEvent;

import static org.junit.Assert.*;

/**
 * The marker add/edit dialogs must put the caret in the name field as soon as they open, with the
 * existing name selected, while Enter still confirms (OK is the default button) and Esc cancels.
 * Headless: the pane is hosted in a bare JRootPane (no window), and JOptionPane.selectInitialValue()
 * is exactly what JOptionPane.createDialog calls once the dialog window is activated. Real keyboard
 * focus transfer itself is not observable headless, so the field records its focus requests.
 */
public class MarkerNameDialogTest {

    private static class RecordingField extends JTextField {
        int focusRequests;
        RecordingField(String text) { super(text); }
        @Override public boolean requestFocusInWindow() { focusRequests++; return super.requestFocusInWindow(); }
        @Override public void requestFocus() { focusRequests++; super.requestFocus(); }
    }

    private static JRootPane host(JOptionPane pane) {
        JRootPane root = new JRootPane();
        root.getContentPane().add(pane);
        return root;
    }

    private static JButton findButton(Container c, String text) {
        for (Component child : c.getComponents()) {
            if (child instanceof JButton && text.equals(((JButton) child).getText())) return (JButton) child;
            if (child instanceof Container) {
                JButton b = findButton((Container) child, text);
                if (b != null) return b;
            }
        }
        return null;
    }

    @Test
    public void openingTheDialogFocusesTheNameFieldAndSelectsTheExistingName() {
        RecordingField name = new RecordingField("Farm silo");
        JOptionPane pane = MarkerNameDialog.createOptionPane(new Object[]{"Name", name}, null, name);
        host(pane);

        pane.selectInitialValue();

        assertTrue("name field must request focus when the dialog opens", name.focusRequests > 0);
        assertEquals("existing name must be selected so typing replaces it", "Farm silo", name.getSelectedText());
    }

    @Test
    public void emptyNameFieldStillGetsTheFocus() {
        RecordingField name = new RecordingField("");
        JOptionPane pane = MarkerNameDialog.createOptionPane(new Object[]{"Name", name}, null, name);
        host(pane);

        pane.selectInitialValue();

        assertTrue(name.focusRequests > 0);
    }

    @Test
    public void enterInTheNameFieldConfirmsThroughTheDefaultOkButton() {
        RecordingField name = new RecordingField("x");
        JOptionPane pane = MarkerNameDialog.createOptionPane(new Object[]{"Name", name}, null, name);
        JRootPane root = host(pane);

        pane.selectInitialValue();

        JButton ok = findButton(pane, UIManager.getString("OptionPane.okButtonText", pane.getLocale()));
        assertNotNull("OK button must exist", ok);
        assertSame("OK must be the default button so Enter confirms", ok, root.getDefaultButton());
        // A JTextField without ActionListeners lets Enter fall through to the root pane default button.
        assertEquals(0, name.getActionListeners().length);
    }

    @Test
    public void escapeClosesThePane() {
        RecordingField name = new RecordingField("x");
        JOptionPane pane = MarkerNameDialog.createOptionPane(new Object[]{"Name", name}, null, name);

        Object binding = pane.getInputMap(JComponent.WHEN_IN_FOCUSED_WINDOW)
                .get(KeyStroke.getKeyStroke(KeyEvent.VK_ESCAPE, 0));
        assertNotNull("Esc must be bound on the option pane", binding);
        assertNotNull(pane.getActionMap().get(binding));
    }

    @Test
    public void paneIsAnOkCancelPane() {
        JTextField name = new JTextField();
        JOptionPane pane = MarkerNameDialog.createOptionPane(new Object[]{"Name", name}, null, name);
        assertEquals(JOptionPane.OK_CANCEL_OPTION, pane.getOptionType());
        assertEquals(JOptionPane.INFORMATION_MESSAGE, pane.getMessageType());
    }
}
