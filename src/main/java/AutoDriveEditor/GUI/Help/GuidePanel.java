package AutoDriveEditor.GUI.Help;

import AutoDriveEditor.Classes.KeyBinds.Shortcut;
import AutoDriveEditor.GUI.Buttons.BaseButton;
import AutoDriveEditor.Managers.ButtonManager;
import AutoDriveEditor.Managers.ShortcutManager;
import net.miginfocom.swing.MigLayout;

import javax.swing.*;
import java.awt.*;
import java.util.Collections;
import java.util.List;

import static AutoDriveEditor.Locale.LocaleManager.getLocaleString;
import static AutoDriveEditor.XMLConfig.EditorXML.bMiddleMouseMove;

/**
 * Content of the Help panel. With a tool selected: what the tool does, its steps (Tool mode) and
 * the matching in-game gestures (Game controls). With no tool: the mouse rules. The Shortcuts
 * toggle swaps in the keyboard shortcuts and the game gestures.
 */
public class GuidePanel extends JPanel implements Scrollable {

    private boolean showShortcuts;
    private String shownSignature = "";

    public GuidePanel() {
        super(new MigLayout("wrap 1, insets 6 8 8 8, gap 0 3"));
        // follows tool changes, setting changes and rebinds
        new Timer(300, e -> { if (isShowing()) refresh(false); }).start();
    }

    /** The toggle that switches the panel to the keyboard shortcuts, for the panel header. */
    public JToggleButton createShortcutsToggle() {
        JToggleButton toggle = new JToggleButton(getLocaleString("help_textpanel_shortcuts"));
        toggle.setToolTipText(getLocaleString("help_textpanel_shortcuts_tooltip"));
        toggle.putClientProperty("JButton.buttonType", "toolBarButton");
        // FlatLaf ignores a margin set in the style property
        toggle.setMargin(new Insets(0, 5, 0, 5));
        toggle.setFocusable(false);
        toggle.addActionListener(e -> setShowShortcuts(toggle.isSelected()));
        return toggle;
    }

    public void setShowShortcuts(boolean show) {
        showShortcuts = show;
        refresh(true);
    }

    String signature(ButtonManager.ButtonInterface tool) {
        StringBuilder sb = new StringBuilder();
        sb.append(showShortcuts).append(tool == null ? "-" : tool.getButtonID()).append(getWidth() / 40)
                .append(bMiddleMouseMove).append(GameControlRows.isOn());
        List<Shortcut> shortcuts = ShortcutManager.getAllShortcuts();
        if (showShortcuts && shortcuts != null) for (Shortcut s : shortcuts) sb.append(s.getKeyCode()).append(':').append(s.getModifier()).append(';');
        return sb.toString();
    }

    /** Rebuilds when the tool, a setting or a keybind changed since the last build. */
    public void refresh(boolean force) {
        ButtonManager.ButtonInterface tool = currentTool();
        String now = signature(tool);
        if (!force && now.equals(shownSignature)) return;
        shownSignature = now;
        removeAll();
        int width = Math.max(220, (getWidth() > 0 ? getWidth() : 360) - 24);
        if (showShortcuts) {
            buildShortcuts(width);
        } else if (tool != null) {
            buildTool(tool, width);
        } else {
            buildNoTool(width);
        }
        revalidate();
        repaint();
    }

    private static ButtonManager.ButtonInterface currentTool() {
        return AutoDriveEditor.AutoDriveEditor.buttonManager == null ? null : AutoDriveEditor.AutoDriveEditor.buttonManager.getCurrentButton();
    }

    private void buildTool(ButtonManager.ButtonInterface tool, int width) {
        String select = getLocaleString(MouseControls.areaSelectPhraseKey(bMiddleMouseMove));
        ToolGuides.Guide guide = ToolGuides.forButton(tool.getButtonID());
        // the tooltip gives the tool name and its shortcut
        List<String> tooltip = ToolGuides.tooltipLines(tool instanceof BaseButton ? ((BaseButton) tool).getToolTip() : "");
        String name = tooltip.isEmpty() ? tool.getButtonID() : tooltip.remove(0);
        List<String> what, steps;
        if (guide != null) {
            what = ToolGuides.lines(getLocaleString(guide.whatKey), select);
            steps = ToolGuides.lines(getLocaleString(guide.stepsKey), select);
        } else {
            what = tooltip;
            tooltip = Collections.emptyList();
            steps = ToolGuides.lines(tool.getInfoText(), select);
        }

        add(title(name));
        for (String s : what) add(wrapped(s, width));
        // of the rest of the tooltip, only the shortcut line is worth repeating
        for (String s : tooltip) if (s.contains("Shortcut")) add(dim(wrapped(s, width)));

        add(title(getLocaleString("help_textpanel_tool_mode")), "gaptop 8");
        for (String s : steps) add(wrapped(s, width));

        if (GameControlRows.isSupported()) {
            add(title(getLocaleString("help_textpanel_game_mode")), "gaptop 8");
            if (!GameControlRows.isOn()) {
                add(nudge(width));
            } else {
                List<GestureRow> rows = ToolGuides.gameRows(tool.getButtonID());
                if (rows.isEmpty()) add(dim(wrapped(getLocaleString("help_textpanel_game_none"), width)));
                for (GestureRow r : rows) {
                    add(gesture(r), "gaptop 2");
                    add(wrapped(getLocaleString(r.meaningKey), width - 16), "gapleft 16");
                }
            }
        }
    }

    private void buildNoTool(int width) {
        add(dim(wrapped(getLocaleString("help_textpanel_no_tool_hint"), width)));
        add(title(getLocaleString("help_section_mouse")), "gaptop 6");
        JPanel rows = new JPanel(new MigLayout("wrap 2, insets 0, gap 8 3", "[][grow,fill]"));
        rows.setOpaque(false);
        for (GestureRow r : MouseControls.rows(bMiddleMouseMove)) {
            rows.add(gesture(r), "aligny top");
            rows.add(wrapped(getLocaleString(r.meaningKey), width - 130));
        }
        add(rows);
        if (GameControlRows.isSupported()) {
            add(GameControlRows.isOn() ? wrapped(getLocaleString("help_textpanel_game_active"), width) : nudge(width), "gaptop 8");
        }
    }

    private void buildShortcuts(int width) {
        List<Shortcut> shortcuts = ShortcutManager.getAllShortcuts();
        if (shortcuts != null) {
            boolean first = true;
            for (KeyBindingRows.Group group : KeyBindingRows.fromShortcuts(shortcuts)) {
                JPanel col = new JPanel(new MigLayout("wrap 2, insets 0, gap 8 2", "[][grow,fill]"));
                col.setOpaque(false);
                col.add(title(getLocaleString(group.titleKey)), "span 2");
                for (KeyBindingRows.Binding b : group.rows) {
                    col.add(b.keys.isEmpty() ? dim(new JLabel(getLocaleString("help_keys_unassigned"))) : new LegendSymbols.KeyCaps(b.keys));
                    col.add(new JLabel(b.label));
                }
                add(col, first ? "" : "gaptop 6");
                first = false;
            }
        }
        List<GestureRow> game = GameControlRows.rows(GameControlRows.isOn());
        if (!game.isEmpty()) {
            add(title(getLocaleString("help_textpanel_game_list")), "gaptop 8");
            for (GestureRow r : game) {
                add(gesture(r), "gaptop 2");
                add(wrapped(getLocaleString(r.meaningKey), width - 16), "gapleft 16");
            }
        }
    }

    static JLabel title(String text) {
        JLabel title = new JLabel(text);
        title.setFont(title.getFont().deriveFont(Font.BOLD));
        return title;
    }

    static JComponent gesture(GestureRow r) {
        JPanel gesture = new JPanel(new MigLayout("insets 0, gap 4"));
        gesture.setOpaque(false);
        if (!r.keys.isEmpty()) {
            gesture.add(new LegendSymbols.KeyCaps(r.keys));
            gesture.add(new JLabel("+"));
        }
        JLabel mouse = new JLabel(getLocaleString("help_gesture_" + r.mouse.name().toLowerCase()), LegendSymbols.mouse(r.mouse), SwingConstants.LEFT);
        mouse.setIconTextGap(4);
        gesture.add(mouse);
        return gesture;
    }

    private static JLabel nudge(int width) {
        JLabel nudge = wrapped(getLocaleString("help_textpanel_game_nudge"), width);
        Color accent = UIManager.getColor("Component.accentColor");
        if (accent != null) nudge.setForeground(accent);
        return nudge;
    }

    private static JLabel dim(JLabel label) {
        label.setForeground(UIManager.getColor("Label.disabledForeground"));
        return label;
    }

    /** A label that wraps at the given width in pixels; Swing scales CSS px by about 4/3. */
    static JLabel wrapped(String s, int widthPx) {
        String html = s.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;");
        return new JLabel("<html><div style='width:" + (int) (widthPx * 0.75) + "px'>" + html + "</div></html>");
    }

    // Scrollable: follow the viewport width so the text wraps to the panel
    @Override public Dimension getPreferredScrollableViewportSize() { return getPreferredSize(); }
    @Override public int getScrollableUnitIncrement(Rectangle r, int o, int d) { return 16; }
    @Override public int getScrollableBlockIncrement(Rectangle r, int o, int d) { return Math.max(16, r.height - 32); }
    @Override public boolean getScrollableTracksViewportWidth() { return true; }
    @Override public boolean getScrollableTracksViewportHeight() { return false; }
}
