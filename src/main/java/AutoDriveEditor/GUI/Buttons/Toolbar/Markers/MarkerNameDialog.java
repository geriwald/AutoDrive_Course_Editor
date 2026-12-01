package AutoDriveEditor.GUI.Buttons.Toolbar.Markers;

import javax.swing.*;
import java.awt.*;

/**
 * OK/Cancel option dialog for the marker add/edit tools that opens with the caret in the marker
 * name field (existing text selected), so the user can type straight away. Enter confirms through
 * the default OK button and Esc cancels, both provided by JOptionPane.
 */
final class MarkerNameDialog {

    private MarkerNameDialog() {}

    static JOptionPane createOptionPane(Object message, Icon icon, JTextField nameField) {
        return new JOptionPane(message, JOptionPane.INFORMATION_MESSAGE, JOptionPane.OK_CANCEL_OPTION, icon) {
            // JOptionPane.createDialog calls this once the dialog window is activated, which is the
            // reliable moment to move focus. The UI already makes OK the root pane's default button.
            @Override
            public void selectInitialValue() {
                nameField.selectAll();
                nameField.requestFocusInWindow();
            }
        };
    }

    /** Shows the dialog modally and returns OK_OPTION, CANCEL_OPTION or CLOSED_OPTION. */
    static int show(Component parent, Object message, String title, Icon icon, JTextField nameField) {
        JOptionPane pane = createOptionPane(message, icon, nameField);
        JDialog dialog = pane.createDialog(parent, title);
        dialog.setVisible(true);
        dialog.dispose();
        Object value = pane.getValue();
        return value instanceof Integer ? (Integer) value : JOptionPane.CLOSED_OPTION;
    }
}
