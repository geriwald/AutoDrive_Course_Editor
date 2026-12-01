package AutoDriveEditor.GUI;

import AutoDriveEditor.GUI.Help.ControlText;

import javax.swing.*;
import java.awt.*;

import static AutoDriveEditor.Classes.Util_Classes.LoggerUtils.LOG;

public class TextPanel extends JPanel {

    // Text Area
    public static JPanel textPanel;

    // the message lines; shown as HTML so the key names and mouse words get their style
    public static JEditorPane textArea;
    private static final StringBuilder message = new StringBuilder();
    private static final java.util.List<java.util.function.Consumer<String>> listeners = new java.util.concurrent.CopyOnWriteArrayList<>();

    /** Hears the current tool's live state (see {@link #showToolState}), e.g. the Tool panel's state line. */
    public static void addMessageListener(java.util.function.Consumer<String> listener) { listeners.add(listener); }

    public TextPanel() {
        textPanel = this;
        setLayout(new BoxLayout(this, BoxLayout.X_AXIS));

        //
        // Set up the text area
        //

        textArea = new JEditorPane("text/html", "");
        textArea.putClientProperty(JEditorPane.HONOR_DISPLAY_PROPERTIES, true);
        JScrollPane scrollPane = new JScrollPane(textArea);
        scrollPane.setVerticalScrollBarPolicy(JScrollPane.VERTICAL_SCROLLBAR_NEVER);
        // a flat edge with a small inset instead of the theme's rounded field border
        scrollPane.setBorder(BorderFactory.createEmptyBorder(3, 6, 3, 6));
        textArea.setEditable(false);
        textArea.setFont(new Font("Monospaced", Font.PLAIN, 11));
        scrollPane.setPreferredSize(new Dimension((int) getPreferredSize().getWidth(), 60));
        add(scrollPane);
        message.setLength(0);
        showInTextArea("Welcome to the AutoDrive Editor... Load a config to start editing..", true, false);
    }

    /** @return the plain text of the message lines */
    public static String getMessage() { return message.toString(); }

    /**
     * Shows the current tool's live state ("Pick the end node", "2 pending links...") in the text panel
     * and in the Tool panel's state line.
     */
    public static void showToolState(String text) {
        showInTextArea(text, true, false);
        for (java.util.function.Consumer<String> l : listeners) l.accept(text);
    }

    /** Shows a message in the text panel only: status, results and errors that are not the current tool's state. */
    public static void showInTextArea(String text, boolean clearAll, boolean outputToLogFile) {
        if (clearAll) message.setLength(0);
        if (outputToLogFile) LOG.info(text);
        if (message.length() > 0) message.append("\n");
        message.append(text);
        String html = "<html>" + message.toString().replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;").replace("\n", "<br>") + "</html>";
        textArea.setText(ControlText.toHtml(html));
        textArea.setCaretPosition(0);
    }
}
