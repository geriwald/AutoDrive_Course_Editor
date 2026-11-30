package AutoDriveEditor.GUI;

import AutoDriveEditor.GUI.Help.GuidePanel;
import net.miginfocom.swing.MigLayout;

import javax.swing.*;
import java.awt.*;
import java.awt.event.*;
import java.util.ArrayList;
import java.util.List;

import static AutoDriveEditor.AutoDriveEditor.editor;
import static AutoDriveEditor.AutoDriveEditor.editorSplitPane;
import static AutoDriveEditor.Classes.Util_Classes.LoggerUtils.LOG;
import static AutoDriveEditor.Locale.LocaleManager.getLocaleString;
import static AutoDriveEditor.XMLConfig.EditorXML.*;

/**
 * The text panel: the message line the tools write to, and under it a guide to the selected
 * tool, or the mouse rules and the map legend when no tool is selected. It sits docked under the
 * map, or floats in a small window above it.
 */
public class TextPanel extends JPanel {

    // Text Area
    public static JPanel textPanel;

    public static JTextArea textArea;

    private static TextPanel instance;
    private static JDialog floatingWindow;
    private static final List<Runnable> stateListeners = new ArrayList<>();

    private final GuidePanel guide;
    private final JToggleButton floatToggle;
    private final JLabel moveGrip;

    public TextPanel() {
        textPanel = this;
        instance = this;
        setLayout(new BorderLayout());

        //
        // Set up the text area
        //

        textArea = new JTextArea("Welcome to the AutoDrive Editor... Load a config to start editing..\n", 2, 20);
        JScrollPane scrollPane = new JScrollPane(textArea);
        scrollPane.setVerticalScrollBarPolicy(JScrollPane.VERTICAL_SCROLLBAR_NEVER);
        textArea.setEditable(false);
        textArea.setFont(new Font("Monospaced", Font.PLAIN, 11));

        guide = new GuidePanel();

        JToggleButton shortcutsToggle = smallToggle(getLocaleString("help_textpanel_shortcuts"), getLocaleString("help_textpanel_shortcuts_tooltip"));
        shortcutsToggle.addActionListener(e -> guide.setShowShortcuts(shortcutsToggle.isSelected()));
        floatToggle = smallToggle(getLocaleString("help_textpanel_float"), getLocaleString("help_textpanel_float_tooltip"));
        floatToggle.addActionListener(e -> setFloating(floatToggle.isSelected()));

        // only shown while floating: drag it to move the window
        moveGrip = new JLabel(new GripIcon(false));
        moveGrip.setCursor(Cursor.getPredefinedCursor(Cursor.MOVE_CURSOR));
        moveGrip.setVisible(false);
        WindowDragger mover = new WindowDragger(false);
        moveGrip.addMouseListener(mover);
        moveGrip.addMouseMotionListener(mover);

        JPanel top = new JPanel(new MigLayout("insets 0, gap 4, hidemode 3", "", "[fill]"));
        top.add(moveGrip, "gapleft 2");
        top.add(scrollPane, "growx, pushx");
        top.add(shortcutsToggle, "aligny top");
        top.add(floatToggle, "aligny top, gapright 4");
        add(top, BorderLayout.NORTH);

        JScrollPane guideScroll = new JScrollPane(guide, ScrollPaneConstants.VERTICAL_SCROLLBAR_AS_NEEDED, ScrollPaneConstants.HORIZONTAL_SCROLLBAR_NEVER);
        guideScroll.setBorder(BorderFactory.createEmptyBorder());
        add(guideScroll, BorderLayout.CENTER);

        guide.addPropertyChangeListener("guideRebuilt", e -> {
            if (!bTextPanelFloating && editorSplitPane != null && isVisible()) editorSplitPane.resetToPreferredSizes();
        });
        addComponentListener(new ComponentAdapter() {
            @Override public void componentResized(ComponentEvent e) { guide.refresh(false); }
        });
        // follows tool changes, setting changes and rebinds
        new Timer(300, e -> { if (isShowing()) guide.refresh(false); }).start();
        guide.refresh(true);
    }

    public GuidePanel getGuide() { return guide; }

    private static JToggleButton smallToggle(String text, String tooltip) {
        JToggleButton b = new JToggleButton(text);
        b.setToolTipText(tooltip);
        b.putClientProperty("JButton.buttonType", "toolBarButton");
        // FlatLaf ignores a margin set in the style property
        b.setMargin(new Insets(1, 6, 1, 6));
        b.setFocusable(false);
        return b;
    }

    public static void showInTextArea(String text, boolean clearAll, boolean outputToLogFile) {
        if (clearAll) {
            textArea.selectAll();
            textArea.replaceSelection(null);
        }
        if (outputToLogFile) LOG.info(text);
        if (!textArea.getText().isEmpty()) {
            textArea.append("\n" + text);
        } else {
            textArea.append(text);
        }
    }

    //
    // Visibility and docked / floating mode
    //

    /** Called whenever the panel is shown, hidden, docked or floated, to sync the menus and buttons. */
    public static void addStateListener(Runnable r) { stateListeners.add(r); }

    private static void fireStateChanged() {
        for (Runnable r : stateListeners) r.run();
    }

    public static boolean isPanelVisible() { return bTextPanelVisible; }

    public static boolean isFloating() { return bTextPanelFloating; }

    public static void setPanelVisible(boolean visible) {
        bTextPanelVisible = visible;
        if (bTextPanelFloating && floatingWindow != null) {
            floatingWindow.setVisible(visible);
        } else if (textPanel != null) {
            textPanel.setVisible(visible);
            if (editorSplitPane != null) editorSplitPane.resetToPreferredSizes();
        }
        if (editorSplitPane != null) editorSplitPane.repaint();
        fireStateChanged();
    }

    public static void setFloating(boolean floating) {
        if (instance == null || editorSplitPane == null) return;
        bTextPanelFloating = floating;
        instance.floatToggle.setSelected(floating);
        instance.floatToggle.setText(getLocaleString(floating ? "help_textpanel_dock" : "help_textpanel_float"));
        instance.floatToggle.setToolTipText(getLocaleString(floating ? "help_textpanel_dock_tooltip" : "help_textpanel_float_tooltip"));
        instance.moveGrip.setVisible(floating);
        if (floating) {
            editorSplitPane.setBottomComponent(null);
            if (floatingWindow == null) createFloatingWindow();
            ((JPanel) floatingWindow.getContentPane()).add(instance, BorderLayout.CENTER);
            instance.setVisible(true);
            floatingWindow.setBounds(floatingBounds());
            floatingWindow.validate();
            floatingWindow.setVisible(bTextPanelVisible);
        } else {
            if (floatingWindow != null) {
                floatingWindow.setVisible(false);
                floatingWindow.getContentPane().remove(instance);
            }
            editorSplitPane.setBottomComponent(instance);
            instance.setVisible(bTextPanelVisible);
            editorSplitPane.resetToPreferredSizes();
        }
        editorSplitPane.revalidate();
        editorSplitPane.repaint();
        fireStateChanged();
    }

    /** Puts the panel in its saved mode once the editor window is showing. */
    public static void applyStartupMode() {
        if (bTextPanelFloating) setFloating(true);
    }

    private static Rectangle floatingBounds() {
        if (textPanelFloatWidth > 100 && textPanelFloatHeight > 60) {
            return new Rectangle(textPanelFloatX, textPanelFloatY, textPanelFloatWidth, textPanelFloatHeight);
        }
        Rectangle frame = editor != null ? editor.getBounds() : new Rectangle(0, 0, 1280, 960);
        int width = Math.min(1100, frame.width - 120);
        return new Rectangle(frame.x + 60, frame.y + frame.height - 320, width, 260);
    }

    private static void createFloatingWindow() {
        floatingWindow = new JDialog(editor, false);
        floatingWindow.setUndecorated(true);
        floatingWindow.setType(Window.Type.UTILITY);
        // keyboard shortcuts keep going to the editor window
        floatingWindow.setFocusableWindowState(false);
        JPanel content = new JPanel(new BorderLayout());
        Color border = UIManager.getColor("Component.borderColor");
        content.setBorder(BorderFactory.createLineBorder(border != null ? border : Color.GRAY));
        JLabel resizeGrip = new JLabel(new GripIcon(true));
        resizeGrip.setCursor(Cursor.getPredefinedCursor(Cursor.SE_RESIZE_CURSOR));
        WindowDragger resizer = new WindowDragger(true);
        resizeGrip.addMouseListener(resizer);
        resizeGrip.addMouseMotionListener(resizer);
        JPanel south = new JPanel(new FlowLayout(FlowLayout.RIGHT, 0, 0));
        south.add(resizeGrip);
        content.add(south, BorderLayout.SOUTH);
        floatingWindow.setContentPane(content);
        floatingWindow.addComponentListener(new ComponentAdapter() {
            @Override public void componentMoved(ComponentEvent e) { storeBounds(); }
            @Override public void componentResized(ComponentEvent e) { storeBounds(); }
        });
    }

    private static void storeBounds() {
        Rectangle r = floatingWindow.getBounds();
        textPanelFloatX = r.x;
        textPanelFloatY = r.y;
        textPanelFloatWidth = r.width;
        textPanelFloatHeight = r.height;
    }

    /** Moves (or resizes) the floating window while one of its grips is dragged. */
    private static class WindowDragger extends MouseAdapter {
        private final boolean resize;
        private Point pressScreen;
        private Rectangle pressBounds;

        WindowDragger(boolean resize) { this.resize = resize; }

        @Override
        public void mousePressed(MouseEvent e) {
            if (floatingWindow == null || !floatingWindow.isVisible()) return;
            pressScreen = e.getLocationOnScreen();
            pressBounds = floatingWindow.getBounds();
        }

        @Override
        public void mouseDragged(MouseEvent e) {
            if (pressScreen == null) return;
            int dx = e.getXOnScreen() - pressScreen.x, dy = e.getYOnScreen() - pressScreen.y;
            if (resize) {
                floatingWindow.setSize(Math.max(360, pressBounds.width + dx), Math.max(120, pressBounds.height + dy));
                floatingWindow.validate();
            } else {
                floatingWindow.setLocation(pressBounds.x + dx, pressBounds.y + dy);
            }
        }

        @Override
        public void mouseReleased(MouseEvent e) { pressScreen = null; }
    }

    /** Dotted grip: a column of dots to move, a corner of dots to resize. */
    private static class GripIcon implements Icon {
        private final boolean corner;

        GripIcon(boolean corner) { this.corner = corner; }

        @Override public int getIconWidth() { return corner ? 12 : 8; }
        @Override public int getIconHeight() { return corner ? 12 : 30; }

        @Override
        public void paintIcon(Component c, Graphics g, int x, int y) {
            Color dot = UIManager.getColor("Label.disabledForeground");
            g.setColor(dot != null ? dot : Color.GRAY);
            if (corner) {
                for (int i = 0; i < 3; i++) for (int j = 0; j <= i; j++) g.fillRect(x + 9 - j * 4, y + 1 + i * 4, 2, 2);
            } else {
                for (int i = 0; i < 6; i++) { g.fillRect(x + 1, y + 3 + i * 4, 2, 2); g.fillRect(x + 5, y + 3 + i * 4, 2, 2); }
            }
        }
    }
}
