package AutoDriveEditor.GUI.Help;

import javax.swing.*;
import java.awt.*;
import java.awt.event.ComponentAdapter;
import java.awt.event.ComponentEvent;
import java.util.ArrayList;
import java.util.List;

import static AutoDriveEditor.AutoDriveEditor.editor;
import static AutoDriveEditor.Locale.LocaleManager.getLocaleString;
import static AutoDriveEditor.XMLConfig.EditorXML.bControlsPanelVisible;

/**
 * Floating window holding the {@link ControlsPanel}. It opens beside the map's right edge,
 * stays above the editor window and keeps its open state in EditorConfig.xml.
 */
public final class ControlsWindow {

    private static JDialog dialog;
    private static ControlsPanel panel;
    private static String shownSignature = "";
    private static final List<Runnable> listeners = new ArrayList<>();
    // a rebind or a colour change shows up within a second while the window is open
    private static final Timer refresh = new Timer(1000, e -> refreshIfChanged());

    private ControlsWindow() {}

    /** Called by the toggle button and the Help menu item to follow the window state. */
    public static void addStateListener(Runnable r) { listeners.add(r); }

    public static boolean isOpen() { return dialog != null && dialog.isVisible(); }

    public static void toggle() { setOpen(!isOpen()); }

    public static void setOpen(boolean open) {
        if (open == isOpen()) return;
        if (open) {
            if (dialog == null) create();
            panel.rebuild();
            shownSignature = ControlsPanel.signature();
            place();
            dialog.setVisible(true);
            refresh.start();
        } else {
            dialog.setVisible(false);
        }
    }

    /** Reopens the window at startup when it was open on exit. */
    public static void restoreFromConfig() {
        if (bControlsPanelVisible) SwingUtilities.invokeLater(() -> setOpen(true));
    }

    private static void refreshIfChanged() {
        String now = ControlsPanel.signature();
        if (!now.equals(shownSignature)) {
            shownSignature = now;
            panel.rebuild();
        }
    }

    private static void create() {
        dialog = new JDialog(editor, getLocaleString("help_panel_title"), false);
        dialog.setType(Window.Type.UTILITY);
        dialog.setDefaultCloseOperation(WindowConstants.HIDE_ON_CLOSE);
        dialog.setFocusableWindowState(false);
        panel = new ControlsPanel();
        JScrollPane scroll = new JScrollPane(panel, ScrollPaneConstants.VERTICAL_SCROLLBAR_AS_NEEDED, ScrollPaneConstants.HORIZONTAL_SCROLLBAR_NEVER);
        scroll.setBorder(BorderFactory.createEmptyBorder());
        scroll.getVerticalScrollBar().setUnitIncrement(16);
        dialog.setContentPane(scroll);
        dialog.addComponentListener(new ComponentAdapter() {
            @Override public void componentShown(ComponentEvent e) { stateChanged(true); }
            @Override public void componentHidden(ComponentEvent e) { stateChanged(false); }
        });
    }

    private static void stateChanged(boolean open) {
        bControlsPanelVisible = open;
        if (!open) refresh.stop();
        for (Runnable r : listeners) r.run();
    }

    private static void place() {
        int width = 440;
        if (editor == null) {
            dialog.setSize(width, 720);
            return;
        }
        Rectangle frame = editor.getBounds();
        int height = Math.min(Math.max(frame.height - 140, 420), 980);
        dialog.setSize(width, height);
        Rectangle screen = editor.getGraphicsConfiguration().getBounds();
        // beside the editor window when there is room, else over the right edge of the map
        int x = frame.x + frame.width + 4;
        if (x + width > screen.x + screen.width) x = frame.x + frame.width - width - 16;
        dialog.setLocation(x, frame.y + 100);
    }
}
