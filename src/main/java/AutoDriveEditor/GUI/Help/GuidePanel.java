package AutoDriveEditor.GUI.Help;

import AutoDriveEditor.Classes.KeyBinds.Shortcut;
import AutoDriveEditor.GUI.Buttons.BaseButton;
import AutoDriveEditor.Managers.ButtonManager;
import AutoDriveEditor.Managers.ShortcutManager;
import net.miginfocom.swing.MigLayout;

import javax.swing.*;
import java.awt.*;
import java.util.List;

import static AutoDriveEditor.Locale.LocaleManager.getLocaleString;
import static AutoDriveEditor.XMLConfig.EditorXML.bFilledArrows;
import static AutoDriveEditor.XMLConfig.EditorXML.bMiddleMouseMove;

/**
 * The guide shown in the text panel under the message line. With a tool selected: what the tool
 * does, its steps (Tool mode) and the matching in-game gestures (Game controls). With no tool: the
 * mouse rules and the legend of the map symbols. The Shortcuts toggle swaps in the keyboard list.
 */
public class GuidePanel extends JPanel implements Scrollable {

    private boolean showShortcuts;
    private String shownSignature = "";

    public GuidePanel() {
        super(new MigLayout("insets 4 10 6 10, gap 24 2, hidemode 3"));
    }

    public void setShowShortcuts(boolean show) {
        showShortcuts = show;
        refresh(true);
    }

    public boolean isShowingShortcuts() { return showShortcuts; }

    /** @return a value that changes whenever something the guide shows changes */
    String signature(ButtonManager.ButtonInterface tool) {
        StringBuilder sb = new StringBuilder();
        sb.append(showShortcuts).append(tool == null ? "-" : tool.getButtonID()).append(getWidth() / 60)
                .append(LegendColours.fromEditorSettings().hashCode()).append(bFilledArrows).append(bMiddleMouseMove)
                .append(GameControlRows.isOn());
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
        rebuild(tool);
    }

    private static ButtonManager.ButtonInterface currentTool() {
        return AutoDriveEditor.AutoDriveEditor.buttonManager == null ? null : AutoDriveEditor.AutoDriveEditor.buttonManager.getCurrentButton();
    }

    private int columnWidth(int columns) {
        int w = getWidth() > 0 ? getWidth() : 1200;
        return Math.max(180, (w - 20 - 24 * (columns - 1)) / columns);
    }

    /** Shows the guide of a given tool, or the no-tool view for null; used by previews. */
    public void rebuild(ButtonManager.ButtonInterface tool) {
        removeAll();
        if (showShortcuts) {
            buildShortcuts();
        } else if (tool != null) {
            buildTool(tool);
        } else {
            buildNoTool();
        }
        revalidate();
        repaint();
        firePropertyChange("guideRebuilt", false, true);
    }

    private void buildTool(ButtonManager.ButtonInterface tool) {
        int width = columnWidth(3);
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
            tooltip = java.util.Collections.emptyList();
            steps = ToolGuides.lines(tool.getInfoText(), select);
        }

        JPanel about = column(name, width);
        for (String s : what) about.add(wrapped(s, width));
        // of the rest of the tooltip, only the shortcut line is worth repeating
        for (String s : tooltip) if (s.contains("Shortcut")) about.add(dim(wrapped(s, width)));
        add(about, "aligny top");

        JPanel toolMode = column(getLocaleString("help_textpanel_tool_mode"), width);
        for (String s : steps) toolMode.add(wrapped(s, width));
        add(toolMode, "aligny top");

        if (GameControlRows.isSupported()) {
            JPanel game = column(getLocaleString("help_textpanel_game_mode"), width);
            if (!GameControlRows.isOn()) {
                game.add(nudge(width));
            } else {
                List<GestureRow> rows = ToolGuides.gameRows(tool.getButtonID());
                if (rows.isEmpty()) game.add(dim(wrapped(getLocaleString("help_textpanel_game_none"), width)));
                for (GestureRow r : rows) {
                    game.add(gesture(r));
                    game.add(wrapped(getLocaleString(r.meaningKey), width - 20), "gapleft 20");
                }
            }
            add(game, "aligny top");
        }
    }

    private void buildNoTool() {
        int width = columnWidth(3);
        JPanel mouse = column(getLocaleString("help_section_mouse"), width);
        JPanel rows = new JPanel(new MigLayout("wrap 2, insets 0, gap 10 2", "[][grow,fill]"));
        rows.setOpaque(false);
        for (GestureRow r : MouseControls.rows(bMiddleMouseMove, GameControlRows.isOn())) {
            rows.add(gesture(r));
            String meaning = getLocaleString(r.meaningKey);
            rows.add(width >= 380 ? new JLabel(meaning) : wrapped(meaning, width - 130));
        }
        mouse.add(rows);
        if (GameControlRows.isSupported()) {
            mouse.add(GameControlRows.isOn() ? wrapped(getLocaleString("help_textpanel_game_active"), width) : nudge(width), "gaptop 4");
        }
        add(mouse, "aligny top");

        LegendColours colours = LegendColours.fromEditorSettings();
        JPanel nodes = column(getLocaleString("help_section_nodes"), width);
        JPanel nodeGrid = new JPanel(new MigLayout(gridLayout(width), "[][]14[][]"));
        nodeGrid.setOpaque(false);
        for (LegendModel.NodeEntry e : LegendModel.nodeEntries(colours)) {
            nodeGrid.add(new JLabel(LegendSymbols.node(e)));
            nodeGrid.add(new JLabel(getLocaleString(e.labelKey)));
        }
        nodes.add(nodeGrid);
        add(nodes, "aligny top");

        JPanel connections = column(getLocaleString("help_section_connections"), width);
        JPanel connectionGrid = new JPanel(new MigLayout(gridLayout(width), "[][]14[][]"));
        connectionGrid.setOpaque(false);
        // left column: regular kinds, right column: their subprio twins
        List<LegendModel.ConnectionEntry> entries = LegendModel.connectionEntries(colours);
        int half = (entries.size() + 1) / 2;
        for (int i = 0; i < entries.size(); i++) {
            LegendModel.ConnectionEntry e = entries.get(i % 2 == 0 ? i / 2 : half + i / 2);
            connectionGrid.add(new JLabel(LegendSymbols.connection(e)));
            connectionGrid.add(new JLabel(getLocaleString(e.labelKey)));
        }
        connections.add(connectionGrid);
        add(connections, "aligny top");
    }

    private void buildShortcuts() {
        List<Shortcut> shortcuts = ShortcutManager.getAllShortcuts();
        if (shortcuts == null) return;
        List<KeyBindingRows.Group> groups = KeyBindingRows.fromShortcuts(shortcuts);
        int columns = Math.max(1, Math.min(groups.size(), (getWidth() > 0 ? getWidth() : 1200) / 260));
        setLayout(new MigLayout("insets 4 10 6 10, gap 24 8, wrap " + columns));
        for (KeyBindingRows.Group group : groups) {
            JPanel col = new JPanel(new MigLayout("wrap 2, insets 0, gap 8 2", "[][grow,fill]"));
            col.setOpaque(false);
            col.add(title(getLocaleString(group.titleKey)), "span 2");
            for (KeyBindingRows.Binding b : group.rows) {
                col.add(b.keys.isEmpty() ? dim(new JLabel(getLocaleString("help_keys_unassigned"))) : new LegendSymbols.KeyCaps(b.keys));
                col.add(new JLabel(b.label));
            }
            add(col, "aligny top");
        }
        List<GestureRow> game = GameControlRows.rows(GameControlRows.isOn());
        if (!game.isEmpty()) {
            int width = 420;
            JPanel col = new JPanel(new MigLayout("wrap 1, insets 0, gap 0 2", "[" + width + "!]"));
            col.setOpaque(false);
            col.add(title(getLocaleString("help_textpanel_game_list")));
            for (GestureRow r : game) {
                col.add(gesture(r), "gaptop 2");
                col.add(wrapped(getLocaleString(r.meaningKey), width - 20), "gapleft 20");
            }
            add(col, "aligny top, newline, span");
        }
    }

    @Override
    public void removeAll() {
        super.removeAll();
        setLayout(new MigLayout("insets 4 10 6 10, gap 24 2, hidemode 3"));
    }

    /** Two symbol/label pairs per row when the column has room, one otherwise. */
    private static String gridLayout(int width) {
        return (width >= 380 ? "wrap 4" : "wrap 2") + ", insets 0, gap 6 2";
    }

    private JPanel column(String heading, int width) {
        JPanel col = new JPanel(new MigLayout("wrap 1, insets 0, gap 0 3", "[" + width + "!]"));
        col.setOpaque(false);
        col.add(title(heading));
        return col;
    }

    private static JLabel title(String text) {
        JLabel title = new JLabel(text);
        title.setFont(title.getFont().deriveFont(Font.BOLD));
        return title;
    }

    private static JComponent gesture(GestureRow r) {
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

    // Scrollable: follow the viewport width so the columns fit the panel
    @Override public Dimension getPreferredScrollableViewportSize() { return getPreferredSize(); }
    @Override public int getScrollableUnitIncrement(Rectangle r, int o, int d) { return 16; }
    @Override public int getScrollableBlockIncrement(Rectangle r, int o, int d) { return Math.max(16, r.height - 32); }
    @Override public boolean getScrollableTracksViewportWidth() { return true; }
    @Override public boolean getScrollableTracksViewportHeight() { return false; }
}
