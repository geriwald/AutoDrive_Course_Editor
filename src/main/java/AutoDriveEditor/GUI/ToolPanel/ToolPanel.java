package AutoDriveEditor.GUI.ToolPanel;

import AutoDriveEditor.GUI.Buttons.BaseButton;
import AutoDriveEditor.GUI.Help.GestureGlyph;
import AutoDriveEditor.GUI.Help.GestureRow;
import AutoDriveEditor.GUI.Help.GuidePanel;
import AutoDriveEditor.GUI.Help.HelpPanels;
import AutoDriveEditor.GUI.Help.LegendSymbols;
import AutoDriveEditor.GUI.Help.ToolGuides;
import AutoDriveEditor.GUI.Help.WrappedText;
import AutoDriveEditor.GUI.TextPanel;
import AutoDriveEditor.Managers.ButtonManager;
import net.miginfocom.swing.MigLayout;

import javax.swing.*;
import java.awt.*;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.util.Arrays;
import java.util.List;
import java.util.function.Consumer;

import static AutoDriveEditor.Locale.LocaleManager.getLocaleString;

/**
 * The Tool panel, docked on top of the right column: the current tool's icon, name and shortcut,
 * the Node type and Link type rows (on the tools that use them), its options page ({@link BaseButton#createToolOptions()}), its live state line, and under a line
 * the gestures available in the tool's current state ({@link AutoDriveEditor.GUI.Help.ToolControls}), as icons only. A click
 * on a gesture shows its row in the Help panel's Controls table.
 */
public class ToolPanel extends JPanel implements Scrollable {

    private final JLabel iconLabel = new JLabel();
    private final JLabel nameLabel = new JLabel();
    private final WrappedText stateLine = new WrappedText("");
    private JComponent optionsPage;
    private String shownToolID = "";
    private final JPanel gesturesBar = new JPanel(new MigLayout("wrap 1, insets 0, gap 0 6", "[grow, fill]"));
    private String shownGestures = "";
    private JLabel commandsTitle;
    private Consumer<String> controlHandler = HelpPanels::showControl;

    public ToolPanel() {
        super(new MigLayout("wrap 1, insets " + AutoDriveEditor.GUI.View.DockablePanel.CONTENT_INSETS + ", gap 0 6, hidemode 3", "[grow, fill]"));
        stateLine.setVisible(false);
        gesturesBar.setOpaque(false);
        // the tool name is 1.2 times the text, as the Help panel's title
        nameLabel.setFont(textFont().deriveFont(Font.BOLD, textFont().getSize2D() * 1.2f));
        stateLine.setFont(textFont());
        stateLine.setForeground(UIManager.getColor("Label.disabledForeground"));
        TextPanel.addMessageListener(this::setStateText);
        // follows tool changes
        new Timer(300, e -> { if (isShowing()) refresh(false); }).start();
    }

    /** The tool's name: the first sentence of the first line of its tooltip. */
    public static String toolName(ButtonManager.ButtonInterface tool) {
        // a short name of its own; the tooltip can stay long
        String own = AutoDriveEditor.Locale.LocaleManager.getLocaleStringOrEnglish("toolpanel_name_" + tool.getButtonID());
        if (own != null) return own;
        List<String> tooltip = ToolGuides.tooltipLines(tool instanceof BaseButton ? ((BaseButton) tool).getToolTip() : "");
        String name = tooltip.isEmpty() ? tool.getButtonID() : tooltip.get(0);
        int stop = name.indexOf(". ");
        return stop > 0 ? name.substring(0, stop) : name;
    }


    private static ButtonManager.ButtonInterface currentTool() {
        return AutoDriveEditor.AutoDriveEditor.buttonManager == null ? null : AutoDriveEditor.AutoDriveEditor.buttonManager.getCurrentButton();
    }

    /** Rebuilds when the current tool changed since the last build. */
    public void refresh(boolean force) {
        ButtonManager.ButtonInterface tool = currentTool();
        String id = tool == null ? "" : tool.getButtonID();
        if (!force && id.equals(shownToolID)) {
            refreshGestures(tool, false);
            syncRows(this);
            return;
        }
        shownToolID = id;
        removeAll();
        optionsPage = null;
        if (tool != null) build(tool);
        revalidate();
        repaint();
    }

    // settings changed elsewhere (the action bar, a shortcut) show on the cards
    private static void syncRows(Container c) {
        for (Component ch : c.getComponents()) {
            if (ch instanceof OptionRow) ((OptionRow) ch).sync();
            else if (ch instanceof Container) syncRows((Container) ch);
        }
    }

    /** What a click on a gesture of the bar does; the Help panel by default. */
    public void setControlHandler(Consumer<String> handler) { controlHandler = handler; }

    /** The gestures of the tool's current state, under their separator line. */
    public JComponent getGesturesBar() { return gesturesBar; }

    private void refreshGestures(ButtonManager.ButtonInterface tool, boolean force) {
        List<GestureRow> rows = new java.util.ArrayList<>();
        // Enter and Esc stay in the Help table and in the Cancel/Apply tooltips, not in the strip
        if (tool instanceof BaseButton)
            for (GestureRow r : ((BaseButton) tool).controls().available()) if (!isEnterOrEsc(r)) rows.add(r);
        StringBuilder sig = new StringBuilder();
        for (GestureRow r : rows) sig.append(r.meaningKey).append(';');
        if (!force && sig.toString().equals(shownGestures)) return;
        shownGestures = sig.toString();
        gesturesBar.removeAll();
        gesturesBar.setVisible(!rows.isEmpty());
        JSeparator rule = new JSeparator();
        gesturesBar.add(rule);
        // the title, then a dim hint on how to see more about a command
        JPanel heading = new JPanel(new MigLayout("insets 0, gap 4 0", "", "[baseline]"));
        heading.setOpaque(false);
        JLabel title = new JLabel(getLocaleString("toolpanel_commands_title"));
        title.setFont(textFont().deriveFont(Font.BOLD, textFont().getSize2D() * 0.9f));
        commandsTitle = title;
        heading.add(title);
        JLabel hint = new JLabel(getLocaleString("toolpanel_commands_hint"));
        hint.setFont(textFont().deriveFont(textFont().getSize2D() * 0.9f));
        hint.setForeground(UIManager.getColor("Label.disabledForeground"));
        heading.add(hint);
        gesturesBar.add(heading, "gaptop 2");
        JPanel icons = new JPanel(new MigLayout("insets 0, gap 0 4", "", "[center]"));
        icons.setOpaque(false);
        // a glyph shows once: the first row with it (e.g. Rotate's handle drag before Select's area drag)
        java.util.Set<String> shown = new java.util.HashSet<>();
        Color divider = dividerColour();
        for (GestureRow r : rows) {
            if (!shown.add(r.mouse + " " + r.keys)) continue;
            if (icons.getComponentCount() > 0) {
                CommandDivider line = new CommandDivider();
                line.setForeground(divider);
                icons.add(line, "growy");
            }
            icons.add(clickable(new GestureGlyph(r)));
        }
        gesturesBar.add(icons);
        revalidate();
        repaint();
    }

    private static boolean isEnterOrEsc(GestureRow r) {
        return r.isKeysOnly() && (r.keys.contains("Enter") || r.keys.contains("Esc"));
    }

    // a gesture of the bar: a hand cursor, a soft background under the pointer, a click shows its Help row
    private JComponent clickable(GestureGlyph glyph) {
        clearTooltips(glyph);
        CommandCell cell = new CommandCell(glyph.getRow());
        cell.setOpaque(false);
        cell.add(glyph);
        cell.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        Color hover = UIManager.getColor("Button.hoverBackground");
        cell.addMouseListener(new MouseAdapter() {
            @Override public void mouseClicked(MouseEvent e) { controlHandler.accept(glyph.getRow().meaningKey); }
            @Override public void mouseEntered(MouseEvent e) {
                cell.setOpaque(true);
                cell.setBackground(hover != null ? hover : UIManager.getColor("Panel.background").darker());
                cell.repaint();
            }
            @Override public void mouseExited(MouseEvent e) {
                cell.setOpaque(false);
                cell.repaint();
            }
        });
        return cell;
    }

    /** One command of the list: its glyph, clickable, with its Help Controls row as tooltip. */
    public static final class CommandCell extends JPanel {
        private final GestureRow row;

        CommandCell(GestureRow row) {
            super(new MigLayout("insets 2 3 2 3, gap 0", "[]", "[center]"));
            this.row = row;
            setToolTipText(getLocaleString(row.meaningKey));
        }

        public GestureRow getRow() { return row; }

        @Override
        public JToolTip createToolTip() {
            JToolTip tip = new CommandToolTip(row);
            tip.setComponent(this);
            return tip;
        }
    }

    /** The tooltip of a command: its Help row (glyph and meaning, the same data), then how to open the Help. */
    static final class CommandToolTip extends JToolTip {
        private static final int TEXT_WIDTH = 240;

        CommandToolTip(GestureRow row) {
            setLayout(new MigLayout("wrap 1, insets 6 8 6 8, gap 0 5", "[]"));
            Color fg = UIManager.getColor("ToolTip.foreground");
            JPanel line = new JPanel(new MigLayout("insets 0, gap 8 0", "[][" + TEXT_WIDTH + "!]", "[top]"));
            line.setOpaque(false);
            line.add(new GestureGlyph(row));
            WrappedText meaning = new WrappedText(getLocaleString(row.meaningKey));
            if (fg != null) meaning.setForeground(fg);
            // measured at its own width, so the tooltip is as tall as its text
            meaning.setSize(TEXT_WIDTH, 1);
            line.add(meaning, "w " + TEXT_WIDTH + "!");
            add(line);
            JLabel hint = new JLabel(getLocaleString("toolpanel_command_tooltip_hint"));
            hint.setForeground(UIManager.getColor("Label.disabledForeground"));
            hint.setFont(hint.getFont().deriveFont(hint.getFont().getSize2D() * 0.9f));
            add(hint);
        }

        @Override public Dimension getPreferredSize() { return getLayout().preferredLayoutSize(this); }

        // the background and border of a tooltip, and the content above; no tip text of its own
        @Override
        protected void paintComponent(Graphics g) {
            g.setColor(getBackground());
            g.fillRect(0, 0, getWidth(), getHeight());
        }
    }

    /** A thin, very light vertical line between two commands, with a little air on each side. */
    public static final class CommandDivider extends JComponent {
        private static final int PAD = 5;

        @Override public Dimension getPreferredSize() { return new Dimension(PAD * 2 + 1, 18); }

        @Override
        protected void paintComponent(Graphics g) {
            g.setColor(getForeground());
            g.fillRect(PAD, 2, 1, getHeight() - 4);
        }
    }

    // a light grey at about 28 % of the text's contrast: clearly visible, never louder than the commands
    private static Color dividerColour() {
        Color bg = UIManager.getColor("Panel.background"), fg = UIManager.getColor("Label.foreground");
        if (bg == null || fg == null) return new Color(0xC8C8C8);
        float t = 0.28f;
        return new Color(Math.round(bg.getRed() + (fg.getRed() - bg.getRed()) * t),
                Math.round(bg.getGreen() + (fg.getGreen() - bg.getGreen()) * t),
                Math.round(bg.getBlue() + (fg.getBlue() - bg.getBlue()) * t));
    }

    // a tooltip would take the mouse events of its component, and the bar has no text at all
    private static void clearTooltips(Container c) {
        for (Component ch : c.getComponents()) {
            if (ch instanceof JComponent) ((JComponent) ch).setToolTipText(null);
            if (ch instanceof Container) clearTooltips((Container) ch);
        }
    }

    private void build(ButtonManager.ButtonInterface tool) {
        JPanel header = new JPanel(new MigLayout("insets 0 0 4 0, gap 8 0", "[][grow, fill][]"));
        header.setOpaque(false);
        iconLabel.setIcon(GuidePanel.toolIcon(tool, 24));
        header.add(iconLabel, "aligny center");
        nameLabel.setText(toolName(tool));
        header.add(nameLabel, "aligny center");
        String shortcut = tool instanceof BaseButton ? ((BaseButton) tool).getShortcutKey() : "";
        if (!shortcut.isEmpty()) {
            JLabel caption = new JLabel(getLocaleString("toolpanel_shortcut_caption"));
            caption.setForeground(UIManager.getColor("Label.disabledForeground"));
            caption.setFont(textFont());
            header.add(caption, "aligny center, split 2, gapright 4");
            header.add(new LegendSymbols.KeyCaps(Arrays.asList(shortcut.split("\\s+\\+\\s+"))), "aligny center");
        }
        Color accent = UIManager.getColor("Component.accentColor");
        header.setBorder(BorderFactory.createMatteBorder(0, 0, 2, 0, accent != null ? accent : new Color(38, 117, 191)));
        add(header);

        // a tool with a page places Node type and Link type on it (Link: after Shape); a tool without
        // one shows the rows it uses here, Node type then Link type
        BaseButton button = tool instanceof BaseButton ? (BaseButton) tool : null;
        if (button != null) optionsPage = button.createToolOptions();
        if (optionsPage != null) {
            add(optionsPage, "gaptop 4");
        } else if (button != null) {
            if (button.usesNodeType()) add(new NodeTypeChooser(), "gaptop 4");
            if (button.usesLinkType()) add(new LinkTypeChooser(), button.usesNodeType() ? "" : "gaptop 4");
        }
        add(stateLine, "gaptop 4, wmin 0");
        add(gesturesBar, "gaptop 6");
        refreshGestures(tool, true);
    }

    private void setStateText(String text) {
        stateLine.setText(text);
        stateLine.setVisible(text != null && !text.isEmpty());
        revalidate();
    }

    public String getStateText() { return stateLine.getText(); }

    public JComponent getStateLine() { return stateLine; }

    public JLabel getCommandsTitle() { return commandsTitle; }

    /** The Tool panel's text: one step under the editor's, the same as the Help panel's. */
    public static Font textFont() { return GuidePanel.bodyFont(); }

    public JLabel getNameLabel() { return nameLabel; }

    public JLabel getIconLabel() { return iconLabel; }

    public JComponent getOptionsPage() { return optionsPage; }

    @Override public Dimension getPreferredScrollableViewportSize() { return getPreferredSize(); }
    @Override public int getScrollableUnitIncrement(Rectangle r, int o, int d) { return 16; }
    @Override public int getScrollableBlockIncrement(Rectangle r, int o, int d) { return Math.max(16, r.height - 32); }
    @Override public boolean getScrollableTracksViewportWidth() { return true; }
    @Override public boolean getScrollableTracksViewportHeight() { return false; }
}
