package AutoDriveEditor.GUI.Help;

import AutoDriveEditor.GUI.Speed.MapColours;
import AutoDriveEditor.GUI.View.ViewState;
import net.miginfocom.swing.MigLayout;

import javax.swing.*;
import java.awt.*;

import static AutoDriveEditor.Locale.LocaleManager.getLocaleString;
import static AutoDriveEditor.XMLConfig.EditorXML.bCentredArrows;
import static AutoDriveEditor.XMLConfig.EditorXML.bFilledArrows;

/** The map symbols: nodes and connections, drawn with the map's own icons, arrows and current colours. */
public class LegendPanel extends JPanel implements Scrollable {

    private String shownSignature = "";

    public LegendPanel() {
        super(new MigLayout("wrap 1, insets " + AutoDriveEditor.GUI.View.DockablePanel.CONTENT_INSETS + ", gap 0 4"));
        refresh();
        // follows the Colours settings
        new Timer(500, e -> { if (isShowing()) refresh(); }).start();
        // the speed view section comes and goes with the mode
        ViewState.addListener(this::refresh);
    }

    public void refresh() {
        LegendColours colours = LegendColours.fromEditorSettings();
        String now = colours.hashCode() + ":" + bFilledArrows + ":" + bCentredArrows + ":" + MapColours.nodes() + ":" + MapColours.links();
        if (now.equals(shownSignature)) return;
        shownSignature = now;
        removeAll();
        add(GuidePanel.title(getLocaleString("help_section_nodes")));
        JPanel nodes = new JPanel(new MigLayout("wrap 4, insets 0, gap 6 3", "[][]12[][]"));
        nodes.setOpaque(false);
        for (LegendModel.NodeEntry e : LegendModel.nodeEntries(colours)) {
            nodes.add(new JLabel(LegendSymbols.node(e)));
            nodes.add(new JLabel(getLocaleString(e.labelKey)));
        }
        add(nodes);
        // the direction colours only while the links show them: another Links mode has its own section
        if (MapColours.links() == MapColours.Links.DIRECTION) addConnections(colours);
        if (MapColours.links() == MapColours.Links.PRIORITY) addLinkPriority(colours);
        if (MapColours.showsSpeeds()) addSpeedView();
        revalidate();
        repaint();
    }

    // the links by direction, between main and between secondary nodes, then the secondary rule
    private void addConnections(LegendColours colours) {
        add(GuidePanel.title(getLocaleString("help_section_connections")), "gaptop 8");
        // rows: the direction; columns: between main nodes, between secondary nodes
        JPanel connections = new JPanel(new MigLayout("wrap 3, insets 0, gap 8 3", "[][center][center]"));
        connections.setOpaque(false);
        connections.add(new JLabel());
        connections.add(dim(getLocaleString("help_legend_column_main")));
        connections.add(dim(getLocaleString("help_legend_column_secondary")));
        for (LegendModel.ConnectionRow row : LegendModel.connectionRows(colours)) {
            connections.add(new JLabel(getLocaleString(row.labelKey)));
            connections.add(new JLabel(LegendSymbols.connection(row.main)));
            connections.add(new JLabel(LegendSymbols.connection(row.secondary)));
        }
        LegendModel.ConnectionEntry toSecondary = LegendModel.twoWayToSecondaryEntry(colours);
        connections.add(new JLabel(getLocaleString(toSecondary.labelKey)));
        connections.add(new JLabel(LegendSymbols.connection(toSecondary)), "span 2");
        add(connections);
        addRule("help_legend_secondary_rule");
    }

    // only while nodes or links show the speeds: the colours by km/h, then the rule behind them
    private void addSpeedView() {
        add(GuidePanel.title(getLocaleString("help_section_speed_view")), "gaptop 8");
        add(new JLabel(new SpeedRampIcon()));
        addRule("help_legend_speed_rule");
        if (MapColours.links() == MapColours.Links.SPEED) addRule("help_legend_link_speed_rule");
    }

    // only while Links is on Priority: the two link colours
    private void addLinkPriority(LegendColours colours) {
        add(GuidePanel.title(getLocaleString("help_section_link_priority")), "gaptop 8");
        JPanel rows = new JPanel(new MigLayout("wrap 2, insets 0, gap 8 3"));
        rows.setOpaque(false);
        for (LegendModel.ConnectionEntry e : LegendModel.priorityEntries(colours)) {
            rows.add(new JLabel(LegendSymbols.connection(e)));
            rows.add(new JLabel(getLocaleString(e.labelKey)));
        }
        add(rows);
    }

    // wraps to the panel width instead of being cut off
    private void addRule(String key) {
        WrappedText rule = new WrappedText(getLocaleString(key));
        rule.setForeground(UIManager.getColor("Label.disabledForeground"));
        add(rule, "gaptop 4, growx, wmin 0");
    }

    private static JLabel dim(String text) {
        JLabel label = new JLabel(text);
        label.setForeground(UIManager.getColor("Label.disabledForeground"));
        return label;
    }

    @Override public Dimension getPreferredScrollableViewportSize() { return getPreferredSize(); }
    @Override public int getScrollableUnitIncrement(Rectangle r, int o, int d) { return 16; }
    @Override public int getScrollableBlockIncrement(Rectangle r, int o, int d) { return Math.max(16, r.height - 32); }
    @Override public boolean getScrollableTracksViewportWidth() { return true; }
    @Override public boolean getScrollableTracksViewportHeight() { return false; }
}
