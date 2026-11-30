package AutoDriveEditor.GUI.Help;

import AutoDriveEditor.Classes.KeyBinds.Shortcut;
import AutoDriveEditor.Managers.ShortcutManager;
import net.miginfocom.swing.MigLayout;

import javax.swing.*;
import java.awt.*;
import java.util.List;

import static AutoDriveEditor.Locale.LocaleManager.getLocaleString;
import static AutoDriveEditor.XMLConfig.EditorXML.bFilledArrows;
import static AutoDriveEditor.XMLConfig.EditorXML.bMiddleMouseMove;

/**
 * Content of the Controls &amp; Legend panel: the node and connection legend, the mouse,
 * the keyboard shortcuts and the game controls gestures, built from the live settings.
 */
public class ControlsPanel extends JPanel implements Scrollable {

    public ControlsPanel() {
        super(new MigLayout("wrap 1, insets 8 12 12 12, gapy 2", "[grow,fill]"));
        rebuild();
    }

    /** @return a value that changes whenever something the panel shows changes */
    public static String signature() {
        StringBuilder sb = new StringBuilder();
        sb.append(LegendColours.fromEditorSettings().hashCode()).append(bFilledArrows).append(bMiddleMouseMove).append(gameControlsOn());
        List<Shortcut> shortcuts = ShortcutManager.getAllShortcuts();
        if (shortcuts != null) for (Shortcut s : shortcuts) sb.append(s.getKeyCode()).append(':').append(s.getModifier()).append(';');
        return sb.toString();
    }

    /** The game controls setting; false on builds without the game controls mode. */
    static boolean gameControlsOn() {
        return false;
    }

    public final void rebuild() {
        removeAll();
        LegendColours colours = LegendColours.fromEditorSettings();

        JPanel nodes = section("help_section_nodes");
        for (LegendModel.NodeEntry e : LegendModel.nodeEntries(colours)) {
            nodes.add(new JLabel(LegendSymbols.node(e)));
            nodes.add(text(getLocaleString(e.labelKey)));
        }

        JPanel connections = section("help_section_connections");
        for (LegendModel.ConnectionEntry e : LegendModel.connectionEntries(colours)) {
            connections.add(new JLabel(LegendSymbols.connection(e)));
            connections.add(text(getLocaleString(e.labelKey)));
        }

        gestureRows(section("help_section_mouse"), MouseControls.rows(bMiddleMouseMove));

        List<GestureRow> gameRows = GameControlRows.rows(gameControlsOn());
        if (!gameRows.isEmpty()) {
            JPanel game = section("help_section_game");
            game.add(dim(getLocaleString("help_section_game_hint")), "span 2");
            gestureRows(game, gameRows);
        }

        JPanel keyboard = section("help_section_keyboard");
        List<Shortcut> shortcuts = ShortcutManager.getAllShortcuts();
        if (shortcuts != null) {
            for (KeyBindingRows.Group group : KeyBindingRows.fromShortcuts(shortcuts)) {
                keyboard.add(dim(getLocaleString(group.titleKey)), "span 2, gaptop 4");
                for (KeyBindingRows.Binding b : group.rows) {
                    if (b.keys.isEmpty()) {
                        keyboard.add(dim(getLocaleString("help_keys_unassigned")), "gapleft 6");
                    } else {
                        keyboard.add(new LegendSymbols.KeyCaps(b.keys), "gapleft 6");
                    }
                    keyboard.add(text(b.label));
                }
            }
        }
        revalidate();
        repaint();
    }

    private void gestureRows(JPanel section, List<GestureRow> rows) {
        for (GestureRow r : rows) {
            JPanel gesture = new JPanel(new MigLayout("insets 0, gap 4"));
            gesture.setOpaque(false);
            if (!r.keys.isEmpty()) {
                gesture.add(new LegendSymbols.KeyCaps(r.keys));
                gesture.add(new JLabel("+"));
            }
            JLabel mouse = new JLabel(getLocaleString("help_gesture_" + r.mouse.name().toLowerCase()), LegendSymbols.mouse(r.mouse), SwingConstants.LEFT);
            mouse.setIconTextGap(4);
            gesture.add(mouse);
            section.add(gesture);
            section.add(text(getLocaleString(r.meaningKey)));
        }
    }

    /** A titled block; its rows are "symbol | meaning" pairs with their own column widths. */
    private JPanel section(String key) {
        JLabel title = new JLabel(getLocaleString(key));
        title.putClientProperty("FlatLaf.styleClass", "h4");
        boolean first = getComponentCount() == 0;
        add(title, "split 2" + (first ? "" : ", gaptop 12"));
        add(new JSeparator(), "growx, gapleft 6");
        JPanel rows = new JPanel(new MigLayout("wrap 2, insets 2 0 0 0, gapy 3", "[]10[grow,fill]"));
        rows.setOpaque(false);
        add(rows, "growx");
        return rows;
    }

    private static JLabel dim(String s) {
        JLabel label = new JLabel(s);
        label.setForeground(UIManager.getColor("Label.disabledForeground"));
        return label;
    }

    private static JLabel text(String s) {
        return new JLabel(s);
    }

    // Scrollable: follow the viewport width so the text column never forces a horizontal scroll bar
    @Override public Dimension getPreferredScrollableViewportSize() { return getPreferredSize(); }
    @Override public int getScrollableUnitIncrement(Rectangle r, int o, int d) { return 16; }
    @Override public int getScrollableBlockIncrement(Rectangle r, int o, int d) { return r.height - 32; }
    @Override public boolean getScrollableTracksViewportWidth() { return true; }
    @Override public boolean getScrollableTracksViewportHeight() { return false; }
}
