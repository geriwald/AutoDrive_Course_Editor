package AutoDriveEditor.GUI.ToolPanel;

import AutoDriveEditor.GUI.Buttons.BaseButton;
import AutoDriveEditor.GUI.Help.GuidePanel;
import AutoDriveEditor.GUI.Help.LegendSymbols;
import AutoDriveEditor.GUI.Help.ToolGuides;
import AutoDriveEditor.GUI.Help.WrappedText;
import AutoDriveEditor.GUI.TextPanel;
import AutoDriveEditor.Managers.ButtonManager;
import net.miginfocom.swing.MigLayout;

import javax.swing.*;
import java.awt.*;
import java.util.Arrays;
import java.util.List;

import static AutoDriveEditor.Locale.LocaleManager.getLocaleString;

/**
 * The Tool panel, docked on top of the right column: the current tool's icon, name and shortcut,
 * its options page ({@link BaseButton#createToolOptions()}), its live state line, and the one
 * place that states the cancel rule.
 */
public class ToolPanel extends JPanel implements Scrollable {

    private final JLabel iconLabel = new JLabel();
    private final JLabel nameLabel = new JLabel();
    private final WrappedText stateLine = new WrappedText("");
    private JComponent optionsPage;
    private String shownToolID = "";

    public ToolPanel() {
        super(new MigLayout("wrap 1, insets 6 8 8 8, gap 0 6, hidemode 3", "[grow, fill]"));
        stateLine.setVisible(false);
        Font font = nameLabel.getFont();
        nameLabel.setFont(font.deriveFont(Font.BOLD, font.getSize2D() * 1.2f));
        stateLine.setForeground(UIManager.getColor("Label.disabledForeground"));
        TextPanel.addMessageListener(this::setStateText);
        // follows tool changes
        new Timer(300, e -> { if (isShowing()) refresh(false); }).start();
    }

    /** The tool's name: the first sentence of the first line of its tooltip. */
    public static String toolName(ButtonManager.ButtonInterface tool) {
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
        if (!force && id.equals(shownToolID)) return;
        shownToolID = id;
        removeAll();
        optionsPage = null;
        if (tool != null) build(tool);
        revalidate();
        repaint();
    }

    private void build(ButtonManager.ButtonInterface tool) {
        JPanel header = new JPanel(new MigLayout("insets 0 0 4 0, gap 8 0", "[][grow, fill][]"));
        header.setOpaque(false);
        iconLabel.setIcon(GuidePanel.toolIcon(tool, 24));
        header.add(iconLabel, "aligny center");
        nameLabel.setText(toolName(tool));
        header.add(nameLabel, "aligny center");
        String shortcut = tool instanceof BaseButton ? ((BaseButton) tool).getShortcutKey() : "";
        if (!shortcut.isEmpty()) header.add(new LegendSymbols.KeyCaps(Arrays.asList(shortcut.split("\\s+\\+\\s+"))), "aligny center");
        Color accent = UIManager.getColor("Component.accentColor");
        header.setBorder(BorderFactory.createMatteBorder(0, 0, 2, 0, accent != null ? accent : new Color(38, 117, 191)));
        add(header);

        if (tool instanceof BaseButton) optionsPage = ((BaseButton) tool).createToolOptions();
        if (optionsPage != null) add(optionsPage, "gaptop 4");
        add(stateLine, "gaptop 4, wmin 0");

        WrappedText footer = new WrappedText(getFooterText());
        footer.setForeground(UIManager.getColor("Label.disabledForeground"));
        footer.setFont(footer.getFont().deriveFont(footer.getFont().getSize2D() * 0.9f));
        add(footer, "gaptop 6, wmin 0");
    }

    private void setStateText(String text) {
        stateLine.setText(text);
        stateLine.setVisible(text != null && !text.isEmpty());
        revalidate();
    }

    public String getStateText() { return stateLine.getText(); }

    public String getFooterText() { return getLocaleString("toolpanel_footer_cancel_rule"); }

    public JLabel getNameLabel() { return nameLabel; }

    public JLabel getIconLabel() { return iconLabel; }

    public JComponent getOptionsPage() { return optionsPage; }

    @Override public Dimension getPreferredScrollableViewportSize() { return getPreferredSize(); }
    @Override public int getScrollableUnitIncrement(Rectangle r, int o, int d) { return 16; }
    @Override public int getScrollableBlockIncrement(Rectangle r, int o, int d) { return Math.max(16, r.height - 32); }
    @Override public boolean getScrollableTracksViewportWidth() { return true; }
    @Override public boolean getScrollableTracksViewportHeight() { return false; }
}
