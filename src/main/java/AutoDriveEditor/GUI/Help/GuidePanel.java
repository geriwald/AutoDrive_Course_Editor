package AutoDriveEditor.GUI.Help;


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
 * Content of the Help panel. With a tool selected: what the tool does and its steps (the Tool panel
 * above has its name, shortcut and settings); the Select tool adds the mouse summary. With no tool
 * (start-up only): the mouse summary. The Shortcuts toggle swaps in the keyboard shortcuts.
 */
public class GuidePanel extends JPanel implements Scrollable {

    private boolean showShortcuts;
    private String shownSignature = "";
    private final JLabel headerLabel = new JLabel();
    private JToggleButton shortcutsToggle;
    private ControlsTable controlsTable;

    public GuidePanel() {
        super(new MigLayout("wrap 1, insets " + AutoDriveEditor.GUI.View.DockablePanel.CONTENT_INSETS + ", gap 0 5", "[grow, fill]"));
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
        shortcutsToggle = toggle;
        return toggle;
    }

    public void setShowShortcuts(boolean show) {
        showShortcuts = show;
        if (shortcutsToggle != null && shortcutsToggle.isSelected() != show) shortcutsToggle.setSelected(show);
        refresh(true);
    }

    /** The tool's icon and name, at the top of the tool's help. */
    public JLabel getHeaderLabel() { return headerLabel; }

    /**
     * Shows the Controls row of this gesture: back from the Shortcuts view if needed, the row
     * highlighted and scrolled into view.
     */
    public void showControl(String meaningKey) {
        if (showShortcuts) setShowShortcuts(false);
        else refresh(false);
        if (controlsTable == null) return;
        JComponent row = controlsTable.highlight(meaningKey);
        if (row == null) return;
        revalidate();
        SwingUtilities.invokeLater(() -> {
            // lay the whole panel out first (it may have just left the Shortcuts view), then scroll
            Container root = this;
            while (root.getParent() != null && !(root instanceof JComponent && ((JComponent) root).isValidateRoot())) root = root.getParent();
            root.validate();
            row.scrollRectToVisible(new Rectangle(0, 0, row.getWidth(), row.getHeight()));
        });
    }

    String signature(ButtonManager.ButtonInterface tool) {
        StringBuilder sb = new StringBuilder();
        sb.append(showShortcuts).append(tool == null ? "-" : tool.getButtonID())
                .append(bMiddleMouseMove);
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
        controlsTable = null;
        if (showShortcuts) {
            buildShortcuts();
        } else if (tool != null) {
            buildTool(tool);
        } else {
            buildNoTool();
        }
        revalidate();
        repaint();
    }

    private static ButtonManager.ButtonInterface currentTool() {
        return AutoDriveEditor.AutoDriveEditor.buttonManager == null ? null : AutoDriveEditor.AutoDriveEditor.buttonManager.getCurrentButton();
    }

    // what the tool does and its gestures; the Tool panel above shows its name, shortcut and settings
    private void buildTool(ButtonManager.ButtonInterface tool) {
        String select = getLocaleString(MouseControls.areaSelectPhraseKey(bMiddleMouseMove));
        ToolGuides.Guide guide = ToolGuides.forButton(tool.getButtonID());
        List<String> what, steps;
        if (guide != null) {
            what = ToolGuides.lines(getLocaleString(guide.whatKey), select);
            steps = ToolGuides.lines(getLocaleString(guide.stepsKey), select);
        } else {
            // a tool without a guide: its tooltip, without the name line and the shortcut
            what = ToolGuides.tooltipLines(tool instanceof BaseButton ? ((BaseButton) tool).getToolTip() : "");
            if (!what.isEmpty()) what.remove(0);
            what.removeIf(line -> line.contains("Shortcut"));
            steps = ToolGuides.lines(tool.getInfoText(), select);
        }
        headerLabel.setIcon(toolIcon(tool, 24));
        headerLabel.setText(AutoDriveEditor.GUI.ToolPanel.ToolPanel.toolName(tool));
        headerLabel.setIconTextGap(8);
        headerLabel.setFont(bodyFont().deriveFont(Font.BOLD, bodyFont().getSize2D() * 1.2f));
        add(headerLabel);
        boolean first = true;
        for (String s : what) {
            add(wrapped(s), first ? "gaptop 6" : "gaptop 2");
            first = false;
        }
        add(title(getLocaleString("help_steps")), "gaptop 14");
        for (String s : steps) add(wrapped(s));
        add(title(getLocaleString("help_section_controls")), "gaptop 14");
        List<GestureRow> rows = tool instanceof BaseButton ? ((BaseButton) tool).controls().rows() : MouseControls.currentRows();
        controlsTable = new ControlsTable(rows);
        add(controlsTable, "gaptop 2");
    }

    private void buildNoTool() {
        add(dim(wrapped(getLocaleString("help_textpanel_no_tool_hint"))));
        add(title(getLocaleString("help_section_controls")), "gaptop 12");
        controlsTable = new ControlsTable(MouseControls.currentRows());
        add(controlsTable, "gaptop 2");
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
                    col.add(keyCaps(b));
                    JLabel label = new JLabel(b.label);
                    label.setFont(bodyFont());
                    col.add(label);
                }
                add(col, first ? "" : "gaptop 12");
                first = false;
            }
        }
    }

    // "Delete / Backspace": the Key, then the Alternate key
    private static JComponent keyCaps(KeyBindingRows.Binding b) {
        if (b.keys.isEmpty() && b.altKeys.isEmpty()) return dim(new JLabel(getLocaleString("help_keys_unassigned")));
        if (b.altKeys.isEmpty()) return new LegendSymbols.KeyCaps(b.keys);
        if (b.keys.isEmpty()) return new LegendSymbols.KeyCaps(b.altKeys);
        JPanel both = new JPanel(new MigLayout("insets 0, gap 4"));
        both.setOpaque(false);
        both.add(new LegendSymbols.KeyCaps(b.keys));
        both.add(dim(new JLabel("/")));
        both.add(new LegendSymbols.KeyCaps(b.altKeys));
        return both;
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

    /** The Help panel's text font. */
    public static Font bodyFont() {
        Font base = UIManager.getFont("Label.font");
        // one step smaller than the rest of the editor: the Help is read beside the map, not in front
        return base.deriveFont(base.getSize2D() - 1);
    }

    static JLabel title(String text) {
        JLabel title = new JLabel(text);
        title.setFont(bodyFont().deriveFont(Font.BOLD));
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

    private static <T extends JComponent> T dim(T label) {
        label.setForeground(UIManager.getColor("Label.disabledForeground"));
        return label;
    }

    /** Text that wraps to the panel width, left-aligned. */
    static WrappedText wrapped(String s) {
        WrappedText text = new WrappedText(s);
        text.setFont(bodyFont());
        return text;
    }


    // Scrollable: follow the viewport width so the text wraps to the panel
    @Override public Dimension getPreferredScrollableViewportSize() { return getPreferredSize(); }
    @Override public int getScrollableUnitIncrement(Rectangle r, int o, int d) { return 16; }
    @Override public int getScrollableBlockIncrement(Rectangle r, int o, int d) { return Math.max(16, r.height - 32); }
    @Override public boolean getScrollableTracksViewportWidth() { return true; }
    @Override public boolean getScrollableTracksViewportHeight() { return false; }
}
