package AutoDriveEditor.GUI.View;

import net.miginfocom.swing.MigLayout;

import javax.swing.*;
import java.awt.*;
import java.awt.event.*;
import java.util.ArrayList;
import java.util.List;

import static AutoDriveEditor.AutoDriveEditor.editor;
import static AutoDriveEditor.Managers.IconManager.PANEL_PIN_ICON;
import static AutoDriveEditor.Managers.IconManager.PANEL_UNPIN_ICON;
import static AutoDriveEditor.Managers.IconManager.getSVGIcon;
import static AutoDriveEditor.Locale.LocaleManager.getLocaleString;

/**
 * Hosts a panel (Help, Legend, Checks) that is either docked in a column on the right of the map or
 * floating in a small undecorated window above it. Its {@link PanelState} keeps the choice and
 * the window bounds; the View menu shows and hides it through {@link ViewState}.
 */
public class DockablePanel {

    public static final int DOCK_WIDTH = 360;
    /** The insets of every docked panel's content (top left bottom right): more on the right, so text keeps clear of the edge and the scrollbar. */
    public static final String CONTENT_INSETS = "6 8 8 14";
    static final String DOCK_LAYOUT = "wrap 1, insets 0 0 0 0, gap 0 4", DOCK_COLUMNS = "[" + DOCK_WIDTH + "!]";
    private static final List<DockablePanel> panels = new ArrayList<>();
    private static JPanel sideDock;
    // the editor's content pane, or a stand-in under test
    private static Container dockHost;

    private final ViewItem item;
    private final boolean fillsDock;
    private final PanelState state;
    private final JPanel frame;
    private final JLabel moveGrip;
    private final JButton pin;
    private JDialog window;

    /**
     * @param fillsDock when docked, take the height left by the other panels (else keep its natural height)
     */
    public DockablePanel(ViewItem item, String titleKey, PanelState state, boolean fillsDock, JComponent content, JComponent... headerExtras) {
        this.item = item;
        this.state = state;
        this.fillsDock = fillsDock;

        moveGrip = new JLabel(new Grip(false));
        moveGrip.setCursor(Cursor.getPredefinedCursor(Cursor.MOVE_CURSOR));
        JLabel title = new JLabel(getLocaleString(titleKey));
        title.setFont(title.getFont().deriveFont(Font.BOLD));
        pin = pinButton();
        pin.addActionListener(e -> setFloating(!state.floating));
        JButton close = headerButton("×", getLocaleString("panel_close_tooltip"));
        close.addActionListener(e -> ViewState.setShown(item, false));

        JPanel header = new JPanel(new MigLayout("insets 2 6 2 2, gap 4, hidemode 3"));
        header.add(moveGrip);
        header.add(title, "pushx");
        for (JComponent extra : headerExtras) header.add(extra);
        header.add(pin);
        header.add(close);
        WindowDragger mover = new WindowDragger(false);
        for (Component c : new Component[]{header, title, moveGrip}) {
            c.addMouseListener(mover);
            c.addMouseMotionListener(mover);
        }

        // a panel at its natural height lets a content change re-lay the column or the window out:
        // a scroll pane is otherwise a validate root, and the new layout would stop inside it
        JScrollPane scroll = new JScrollPane(content, ScrollPaneConstants.VERTICAL_SCROLLBAR_AS_NEEDED, ScrollPaneConstants.HORIZONTAL_SCROLLBAR_NEVER) {
            @Override public boolean isValidateRoot() { return fillsDock; }
        };
        scroll.setBorder(BorderFactory.createEmptyBorder());
        scroll.getVerticalScrollBar().setUnitIncrement(16);

        frame = new JPanel(new BorderLayout()) {
            @Override
            public void invalidate() {
                super.invalidate();
                if (!fillsDock) scheduleWindowFit();
            }
        };
        // a thin rule in the theme's separator colour sets the title bar off from the content
        JSeparator rule = new JSeparator();
        rule.putClientProperty("FlatLaf.style", "height: 1; stripeIndent: 0");
        JPanel titleBar = new JPanel(new BorderLayout());
        titleBar.add(header, BorderLayout.CENTER);
        titleBar.add(rule, BorderLayout.SOUTH);
        frame.add(titleBar, BorderLayout.NORTH);
        frame.add(scroll, BorderLayout.CENTER);
        Color border = UIManager.getColor("Component.borderColor");
        frame.setBorder(BorderFactory.createMatteBorder(1, 1, 1, 1, border != null ? border : Color.GRAY));

        panels.add(this);
        ViewState.setApplier(item, shown -> place());
        updateHeader();
    }

    /** The panel with its header, as it is docked; used by previews. */
    public JPanel getFrame() { return frame; }

    public boolean isFloating() { return state.floating; }

    public void setFloating(boolean floating) {
        state.floating = floating;
        updateHeader();
        place();
    }

    /** Shows the panels that were open when the editor closed, once the editor window is up. */
    public static void restoreAll() {
        for (DockablePanel p : panels) p.place();
    }

    /** The title bar's pin: it floats a docked panel and docks a floating one; see {@link #showPinned}. */
    public static JButton pinButton() {
        JButton b = headerButton("", null);
        b.setMargin(new Insets(2, 3, 2, 3));
        return b;
    }

    /** Shows the pin pinned while the panel is docked, and unpinned while it floats. */
    public static void showPinned(JButton pin, boolean floating) {
        pin.setIcon(getSVGIcon(floating ? PANEL_UNPIN_ICON : PANEL_PIN_ICON));
        pin.setToolTipText(getLocaleString(floating ? "panel_dock" : "panel_float"));
    }

    private static JButton headerButton(String text, String tooltip) {
        JButton b = new JButton(text);
        b.setToolTipText(tooltip);
        b.putClientProperty("JButton.buttonType", "toolBarButton");
        // FlatLaf ignores a margin set in the style property
        b.setMargin(new Insets(0, 5, 0, 5));
        b.setFocusable(false);
        return b;
    }

    private void updateHeader() {
        showPinned(pin, state.floating);
        moveGrip.setVisible(state.floating);
    }

    private void place() {
        if (host() == null) return;
        Container parent = frame.getParent();
        if (parent != null) parent.remove(frame);
        boolean displayed = ViewState.isDisplayed(item);
        if (window != null && (!displayed || !state.floating)) window.setVisible(false);
        if (displayed) {
            if (state.floating) {
                if (window == null) createWindow();
                ((JPanel) window.getContentPane()).add(frame, BorderLayout.CENTER);
                window.setBounds(state.hasBounds() ? new Rectangle(state.x, state.y, state.width, state.height) : defaultBounds());
                window.validate();
                window.setVisible(true);
                fitWindow();
            } else {
                // the panels that fill the column share the height left by the others evenly; those keep their height
                dock().add(frame, dockConstraint(fillsDock));
            }
        }
        updateDock();
    }

    /** The dock constraint: the filling panels share the height left; the others keep their content's height. */
    static String dockConstraint(boolean fillsDock) {
        return fillsDock ? "grow, pushy, h 160:160" : "growx, hmin pref";
    }

    private boolean fitScheduled;

    // floating at its natural height: the window follows the content's height, once per change burst
    private void scheduleWindowFit() {
        if (fitScheduled || window == null || !state.floating) return;
        fitScheduled = true;
        SwingUtilities.invokeLater(() -> {
            fitScheduled = false;
            fitWindow();
        });
    }

    private void fitWindow() {
        if (window == null || !window.isVisible() || !state.floating || fillsDock) return;
        int height = window.getContentPane().getPreferredSize().height;
        Rectangle screen = window.getGraphicsConfiguration().getBounds();
        height = Math.min(height, screen.y + screen.height - window.getY());
        if (height != window.getHeight()) {
            window.setSize(window.getWidth(), height);
            window.validate();
        }
    }

    private Rectangle defaultBounds() {
        Rectangle f = editor.getBounds();
        int offset = 40 * panels.indexOf(this);
        return new Rectangle(f.x + f.width - DOCK_WIDTH - 40 - offset, f.y + 110 + offset, DOCK_WIDTH, Math.min(520, f.height - 160));
    }

    private static JPanel dock() {
        if (sideDock == null) sideDock = new JPanel(new MigLayout(DOCK_LAYOUT, DOCK_COLUMNS));
        return sideDock;
    }

    // An empty column leaves the window: hidden, MigLayout would still keep its width as a grey strip.
    // The same column comes back when a panel docks, so it keeps its width.
    private static void updateDock() {
        Container host = host();
        if (sideDock != null && host != null) {
            boolean used = sideDock.getComponentCount() > 0;
            if (used && sideDock.getParent() != host) host.add(sideDock, "east");
            else if (!used && sideDock.getParent() == host) host.remove(sideDock);
            sideDock.revalidate();
        }
        if (host != null) {
            host.revalidate();
            host.repaint();
        }
    }

    private static Container host() {
        if (dockHost != null) return dockHost;
        return editor != null ? editor.getContentPane() : null;
    }

    /** Docks the panels into this container instead of the editor window, with a new column; null goes back. */
    static void useDockHostForTests(Container host) {
        dockHost = host;
        sideDock = null;
    }

    private void createWindow() {
        window = new JDialog(editor, false);
        window.setUndecorated(true);
        window.setType(Window.Type.UTILITY);
        // keyboard shortcuts keep going to the editor window
        window.setFocusableWindowState(false);
        JPanel content = new JPanel(new BorderLayout());
        JLabel resizeGrip = new JLabel(new Grip(true));
        resizeGrip.setCursor(Cursor.getPredefinedCursor(Cursor.SE_RESIZE_CURSOR));
        WindowDragger resizer = new WindowDragger(true);
        resizeGrip.addMouseListener(resizer);
        resizeGrip.addMouseMotionListener(resizer);
        JPanel south = new JPanel(new FlowLayout(FlowLayout.RIGHT, 0, 0));
        south.add(resizeGrip);
        content.add(south, BorderLayout.SOUTH);
        window.setContentPane(content);
        window.addComponentListener(new ComponentAdapter() {
            @Override public void componentMoved(ComponentEvent e) { storeBounds(); }
            @Override public void componentResized(ComponentEvent e) { storeBounds(); }
        });
    }

    private void storeBounds() {
        if (!window.isVisible()) return;
        Rectangle r = window.getBounds();
        state.setBounds(r.x, r.y, r.width, r.height);
    }

    /** Moves (or resizes) the floating window while its header or grip is dragged. */
    private class WindowDragger extends MouseAdapter {
        private final boolean resize;
        private Point pressScreen;
        private Rectangle pressBounds;

        WindowDragger(boolean resize) { this.resize = resize; }

        @Override
        public void mousePressed(MouseEvent e) {
            if (!state.floating || window == null || !window.isVisible()) return;
            pressScreen = e.getLocationOnScreen();
            pressBounds = window.getBounds();
        }

        @Override
        public void mouseDragged(MouseEvent e) {
            if (pressScreen == null) return;
            int dx = e.getXOnScreen() - pressScreen.x, dy = e.getYOnScreen() - pressScreen.y;
            if (resize) {
                window.setSize(Math.max(260, pressBounds.width + dx), Math.max(140, pressBounds.height + dy));
                window.validate();
            } else {
                window.setLocation(pressBounds.x + dx, pressBounds.y + dy);
            }
        }

        @Override
        public void mouseReleased(MouseEvent e) { pressScreen = null; }
    }

    /** Dotted grip: a column of dots to move, a corner of dots to resize. */
    public static class Grip implements Icon {
        private final boolean corner;

        public Grip(boolean corner) { this.corner = corner; }

        @Override public int getIconWidth() { return corner ? 12 : 8; }
        @Override public int getIconHeight() { return corner ? 12 : 14; }

        @Override
        public void paintIcon(Component c, Graphics g, int x, int y) {
            Color dot = UIManager.getColor("Label.disabledForeground");
            g.setColor(dot != null ? dot : Color.GRAY);
            if (corner) {
                for (int i = 0; i < 3; i++) for (int j = 0; j <= i; j++) g.fillRect(x + 9 - j * 4, y + 1 + i * 4, 2, 2);
            } else {
                for (int i = 0; i < 3; i++) { g.fillRect(x + 1, y + 2 + i * 4, 2, 2); g.fillRect(x + 5, y + 2 + i * 4, 2, 2); }
            }
        }
    }
}
