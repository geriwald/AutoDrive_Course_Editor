package AutoDriveEditor.GUI.Help;

import AutoDriveEditor.GUI.Buttons.Toolbar.Nodes.MultiSelectButton;

import AutoDriveEditor.Classes.KeyBinds.Shortcut;
import AutoDriveEditor.Classes.UI_Components.ScaledIcon;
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
 * the matching in-game gestures (Game controls). With no tool (classic mode): the mouse rules. The Shortcuts
 * toggle swaps in the keyboard shortcuts and the game gestures.
 */
public class GuidePanel extends JPanel implements Scrollable {

    private boolean showShortcuts;
    private String shownSignature = "";

    public GuidePanel() {
        super(new MigLayout("wrap 1, insets 6 8 8 8, gap 0 5", "[grow, fill]"));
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
        sb.append(showShortcuts).append(tool == null ? "-" : tool.getButtonID())
                .append(bMiddleMouseMove).append(GameControlRows.isOn()).append(isChainActive());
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
        if (showShortcuts) {
            buildShortcuts();
        } else if (isChainActive()) {
            buildChain();
        } else if (tool != null) {
            buildTool(tool);
        } else {
            buildNoTool();
        }
        revalidate();
        repaint();
    }

    private static boolean isChainActive() {
        return AutoDriveEditor.AutoDriveEditor.gameControlsManager != null && AutoDriveEditor.AutoDriveEditor.gameControlsManager.isChainActive();
    }

    /** While a chain is under way: how to grow it, connect it and end it. */
    private void buildChain() {
        JLabel chainTitle = new JLabel(getLocaleString("help_chain_title"), AutoDriveEditor.Managers.IconManager.getSVGIcon(AutoDriveEditor.Managers.IconManager.CHAIN_GUIDE_ICON, 24, 24), SwingConstants.LEFT);
        chainTitle.setIconTextGap(8);
        chainTitle.setFont(chainTitle.getFont().deriveFont(Font.BOLD, chainTitle.getFont().getSize2D() * 1.2f));
        add(chainTitle);
        add(wrapped(getLocaleString("help_chain_what")), "gaptop 2");
        add(gestureRows(GameControlRows.chainRows()), "gaptop 12");
    }

    private static ButtonManager.ButtonInterface currentTool() {
        return AutoDriveEditor.AutoDriveEditor.buttonManager == null ? null : AutoDriveEditor.AutoDriveEditor.buttonManager.getCurrentButton();
    }

    private void buildTool(ButtonManager.ButtonInterface tool) {
        String select = getLocaleString(MouseControls.areaSelectPhraseKey(bMiddleMouseMove));
        ToolGuides.Guide guide = ToolGuides.forButton(tool.getButtonID());
        // the tooltip gives the tool name and its shortcut
        List<String> tooltip = ToolGuides.tooltipLines(tool instanceof BaseButton ? ((BaseButton) tool).getToolTip() : "");
        if (!tooltip.isEmpty()) tooltip.remove(0);
        String name = AutoDriveEditor.GUI.ToolPanel.ToolPanel.toolName(tool);
        List<String> what, steps;
        if (guide != null) {
            what = ToolGuides.lines(getLocaleString(guide.whatKey), select);
            steps = ToolGuides.lines(getLocaleString(guide.stepsKey), select);
        } else {
            what = new java.util.ArrayList<>(tooltip);
            what.removeIf(line -> line.contains("Shortcut"));
            steps = ToolGuides.lines(tool.getInfoText(), select);
        }

        add(header(tool, name));
        boolean game = GameControlRows.isSupported() && GameControlRows.isOn();
        // the mode decides which steps are true, so it comes first
        // then the tool's shortcut as key caps, on the same line
        JPanel modeLine = new JPanel(new java.awt.FlowLayout(java.awt.FlowLayout.LEFT, 0, 0));
        modeLine.setOpaque(false);
        if (GameControlRows.isSupported()) modeLine.add(new ModeChip(getLocaleString(game ? "help_mode_game" : "help_mode_legacy")));
        String shortcut = tool instanceof BaseButton ? ((BaseButton) tool).getShortcutKey() : "";
        if (!shortcut.isEmpty()) {
            if (modeLine.getComponentCount() > 0) modeLine.add(javax.swing.Box.createHorizontalStrut(10));
            modeLine.add(new LegendSymbols.KeyCaps(java.util.Arrays.asList(shortcut.split("\\s+\\+\\s+"))));
        }
        if (modeLine.getComponentCount() > 0) add(modeLine);
        // the modes the button switches between, always in the same place
        if (tool instanceof BaseButton && ((BaseButton) tool).modeNames() != null) {
            BaseButton b = (BaseButton) tool;
            add(new ModeSwitchLine(b.modeNames(), b.currentMode(), b.modeNoun()), "gaptop 2");
        }
        for (String s : what) add(wrapped(s), "gaptop 2");

        // only the steps of the active mode: in Game Controls mode, the in-game gestures (they work
        // in the Select tool), then what this tool adds
        List<GestureRow> gameRows = game ? ToolGuides.gameRows(tool.getButtonID()) : Collections.emptyList();
        if (!gameRows.isEmpty()) {
            add(title(getLocaleString(tool instanceof MultiSelectButton ? "help_steps_game" : "help_steps_game_in_select")), "gaptop 14");
            add(gestureRows(gameRows));
            // what the tool adds to the gestures; a tool may say "nothing more" to avoid repeating them
            String gameStepsKey = guide == null ? null : "help_tool_" + tool.getButtonID() + "_game_steps";
            List<String> toolSteps = gameStepsKey != null && AutoDriveEditor.Locale.LocaleManager.localeString.containsKey(gameStepsKey)
                    ? ToolGuides.lines(getLocaleString(gameStepsKey), select) : steps;
            if (!toolSteps.isEmpty()) {
                String label = tool instanceof BaseButton ? ((BaseButton) tool).getToolbarLabel() : name;
                add(title(getLocaleString("help_steps_with_tool").replace("{tool}", label)), "gaptop 14");
                addSteps(toolSteps);
            }
        } else {
            add(title(getLocaleString("help_steps")), "gaptop 14");
            addSteps(steps);
        }
        if (GameControlRows.isSupported() && !game) add(nudge(), "gaptop 14");
    }

    /** The step lines; a line that is only {figure:name} shows that illustration. */
    private void addSteps(List<String> steps) {
        for (String s : steps) {
            java.util.regex.Matcher m = FIGURE.matcher(s.trim());
            JComponent figure = m.matches() ? Figures.create(m.group(1)) : null;
            if (figure != null) add(left(figure), "gaptop 2, gapleft 12");
            else add(wrapped(s));
        }
    }

    private static final java.util.regex.Pattern FIGURE = java.util.regex.Pattern.compile("\\{figure:([a-z_]+)\\}");

    private static JPanel left(JComponent c) {
        JPanel p = new JPanel(new java.awt.FlowLayout(java.awt.FlowLayout.LEFT, 0, 0));
        p.setOpaque(false);
        p.add(c);
        return p;
    }

    private void buildNoTool() {
        add(dim(wrapped(getLocaleString("help_textpanel_no_tool_hint"))));
        add(title(getLocaleString("help_section_mouse")), "gaptop 12");
        add(gestureRows(MouseControls.currentRows()));
        if (GameControlRows.isSupported()) {
            add(GameControlRows.isOn() ? wrapped(getLocaleString("help_textpanel_game_active")) : nudge(), "gaptop 14");
        }
    }

    private void buildShortcuts() {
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
                add(col, first ? "" : "gaptop 12");
                first = false;
            }
        }
        List<GestureRow> game = GameControlRows.rows(GameControlRows.isOn());
        if (!game.isEmpty()) {
            add(title(getLocaleString("help_textpanel_game_list")), "gaptop 14");
            add(gestureRows(game));
        }
    }

    /** The tool's icon at 24 px and its name, a bit larger than the text, wrapped like it. */
    private static JComponent header(ButtonManager.ButtonInterface tool, String name) {
        JPanel header = new JPanel(new MigLayout("insets 0 0 4 0, gap 8 0", "[][grow, fill]"));
        header.setOpaque(false);
        Icon icon = toolIcon(tool, 24);
        if (icon != null) header.add(new JLabel(icon), "aligny top");
        WrappedText title = new WrappedText(name);
        Font font = title.getFont();
        title.setFont(font.deriveFont(Font.BOLD, font.getSize2D() * 1.2f));
        header.add(title, "aligny center");
        return header;
    }

    /** The tool's toolbar icon at the given size, or null when it has none. */
    public static Icon toolIcon(ButtonManager.ButtonInterface tool, int size) {
        AbstractButton button = tool instanceof BaseButton ? ((BaseButton) tool).getButton() : null;
        Icon icon = button != null ? button.getIcon() : null;
        if (icon instanceof ScaledIcon) icon = ((ScaledIcon) icon).getIcon();
        return icon == null ? null : new ButtonIcon(button, icon, size);
    }

    /** The tool's icon at a given size. Animated tool icons only paint on their own button, so it paints through it. */
    private static final class ButtonIcon implements Icon {
        private final AbstractButton button;
        private final Icon icon;
        private final int size;

        ButtonIcon(AbstractButton button, Icon icon, int size) {
            this.button = button;
            this.icon = icon;
            this.size = size;
        }

        @Override public int getIconWidth() { return size; }
        @Override public int getIconHeight() { return size; }

        @Override
        public void paintIcon(Component c, Graphics g, int x, int y) {
            Graphics2D g2 = (Graphics2D) g.create();
            g2.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BILINEAR);
            g2.translate(x, y);
            g2.scale(size / (double) icon.getIconWidth(), size / (double) icon.getIconHeight());
            icon.paintIcon(button, g2, 0, 0);
            g2.dispose();
        }
    }

    static JLabel title(String text) {
        JLabel title = new JLabel(text);
        title.setFont(title.getFont().deriveFont(Font.BOLD));
        return title;
    }

    // a gesture wider than this goes on its own line, above its text
    static final int GLYPH_COLUMN_MAX = 90;

    /** Gestures as compact rows: the glyphs in one column as wide as they need, what they do beside them. */
    public static JComponent gestureRows(java.util.List<GestureRow> rows) {
        java.util.List<GestureGlyph> glyphs = new java.util.ArrayList<>();
        int column = 22;
        for (GestureRow r : rows) glyphs.add(new GestureGlyph(r));
        GestureGlyph.alignMice(glyphs);
        for (GestureGlyph glyph : glyphs) {
            int w = glyph.getPreferredSize().width;
            if (w <= GLYPH_COLUMN_MAX) column = Math.max(column, w);
        }
        JPanel grid = new JPanel(new MigLayout("wrap 2, insets 0, gap 6 7", "[" + column + "!][grow, fill]"));
        grid.setOpaque(false);
        for (int i = 0; i < rows.size(); i++) {
            GestureRow r = rows.get(i);
            GestureGlyph glyph = glyphs.get(i);
            if (glyph.getPreferredSize().width > column) {
                grid.add(glyph, "span 2, gaptop 2");
                grid.add(wrapped(getLocaleString(r.meaningKey)), "skip 1");
            } else {
                // the glyphs share one width, so the mice line up
                grid.add(glyph, "aligny top, " + glyph.columnAlignment());
                grid.add(wrapped(getLocaleString(r.meaningKey)));
            }
        }
        return grid;
    }

    private static JComponent nudge() {
        JComponent nudge = wrapped(getLocaleString("help_textpanel_game_nudge"));
        Color accent = UIManager.getColor("Component.accentColor");
        if (accent != null) nudge.setForeground(accent);
        return nudge;
    }

    private static <T extends JComponent> T dim(T label) {
        label.setForeground(UIManager.getColor("Label.disabledForeground"));
        return label;
    }

    /** Text that wraps to the panel width, left-aligned. */
    static WrappedText wrapped(String s) {
        return new WrappedText(s);
    }

    // Scrollable: follow the viewport width so the text wraps to the panel
    @Override public Dimension getPreferredScrollableViewportSize() { return getPreferredSize(); }
    @Override public int getScrollableUnitIncrement(Rectangle r, int o, int d) { return 16; }
    @Override public int getScrollableBlockIncrement(Rectangle r, int o, int d) { return Math.max(16, r.height - 32); }
    @Override public boolean getScrollableTracksViewportWidth() { return true; }
    @Override public boolean getScrollableTracksViewportHeight() { return false; }
}
