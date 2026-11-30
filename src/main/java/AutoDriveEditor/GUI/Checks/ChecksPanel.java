package AutoDriveEditor.GUI.Checks;

import AutoDriveEditor.GUI.Help.WrappedText;
import AutoDriveEditor.Managers.ScanManager;
import AutoDriveEditor.RoadNetwork.MapNode;
import AutoDriveEditor.RoadNetwork.RoadMap;
import net.miginfocom.swing.MigLayout;

import javax.swing.*;
import java.awt.*;
import java.util.*;
import java.util.List;

import static AutoDriveEditor.AutoDriveEditor.getMapPanel;
import static AutoDriveEditor.Locale.LocaleManager.getLocaleString;
import static AutoDriveEditor.Managers.MultiSelectManager.selectOnly;
import static AutoDriveEditor.XMLConfig.EditorXML.overlapScanDistance;

/**
 * The Checks panel: one block per {@link CheckGroup} with the worst status of its checks, one
 * verdict line per check, a short explanation, a count that selects the nodes concerned and the
 * action that fixes them. The blocks follow the reports of its {@link ChecksRunner}.
 */
public class ChecksPanel extends JPanel implements Scrollable {

    private final EnumMap<CheckGroup, Row> rows = new EnumMap<>(CheckGroup.class);
    private final WrappedText footer = dimText("");
    private final ChecksRunner runner = new ChecksRunner(this::show, this::setStale);
    private final JButton fix, deleteIsolated, fixLinks, delete, scan, merge;
    private ChecksRunner.Report last;
    private String reportFooter = "";
    private final JSpinner distance;

    public ChecksPanel() {
        super(new MigLayout("wrap 1, insets 6 8 8 8, gap 0 10, fillx", "[grow, fill]"));

        fix = actionButton("checks_fix", "checks_fix_tooltip", NodeHeightFix::confirmAndFix);
        delete = actionButton("checks_delete", "checks_delete_tooltip", OutOfBoundsFix::confirmAndDelete);
        deleteIsolated = actionButton("checks_delete_isolated", "checks_delete_isolated_tooltip", this::deleteIsolated);
        fixLinks = actionButton("checks_fix_links", "checks_fix_links_tooltip", this::fixLinks);
        scan = actionButton("checks_scan", "checks_scan_tooltip", this::scan);
        merge = actionButton("checks_merge", "checks_merge_tooltip", this::merge);

        distance = distanceSpinner(overlapScanDistance);
        distance.setToolTipText(getLocaleString("checks_distance_tooltip"));
        distance.addChangeListener(e -> overlapScanDistance = ScanManager.clampOverlapDistance(((Number) distance.getValue()).doubleValue()));
        JPanel distanceBox = new JPanel(new MigLayout("insets 0, gap 4"));
        distanceBox.setOpaque(false);
        distanceBox.add(new JLabel(getLocaleString("checks_distance")));
        distanceBox.add(distance);
        distanceBox.add(new JLabel("m"));

        addRow(CheckGroup.NODE_HEIGHTS, "checks_title_heights", "checks_explain_heights", fix);
        addRow(CheckGroup.CONNECTIVITY, "checks_title_connectivity", "checks_explain_connectivity", deleteIsolated, fixLinks);
        addRow(CheckGroup.GEOMETRY, "checks_title_geometry", "checks_explain_geometry", distanceBox, scan, merge);
        addRow(CheckGroup.SPEED, "checks_title_speed", "checks_explain_speed");
        addRow(CheckGroup.OUTSIDE_MAP, "checks_title_outside", "checks_explain_outside", delete);
        add(footer, "gaptop 2");
        showWaiting();
    }

    /** Starts checking on its own; call once the editor window is up. */
    public void start() {
        runner.start();
    }

    /** The overlap distance field, always with a decimal point like the rest of the English interface. */
    static JSpinner distanceSpinner(double value) {
        JSpinner spinner = new JSpinner(new SpinnerNumberModel(value, ScanManager.MIN_OVERLAP_DISTANCE, ScanManager.MAX_OVERLAP_DISTANCE, 0.05));
        JSpinner.NumberEditor editor = new JSpinner.NumberEditor(spinner, "0.00");
        editor.getFormat().setDecimalFormatSymbols(java.text.DecimalFormatSymbols.getInstance(Locale.ROOT));
        spinner.setEditor(editor);
        JFormattedTextField field = editor.getTextField();
        field.setColumns(4);
        field.setValue(spinner.getValue());
        return spinner;
    }

    private void addRow(CheckGroup group, String titleKey, String explainKey, JComponent... actions) {
        Row row = new Row(group, titleKey, explainKey, actions);
        rows.put(group, row);
        add(row);
    }

    /** Before the first report of a config. */
    public final void showWaiting() {
        for (Row row : rows.values()) row.showWaiting();
        footer.setText("");
        for (JButton b : new JButton[]{fix, deleteIsolated, fixLinks, delete, merge}) b.setEnabled(false);
        rows.get(CheckGroup.OUTSIDE_MAP).explain(1024, 1024);
        revalidate();
        repaint();
    }

    public void show(ChecksRunner.Report report) {
        last = report;
        for (Row row : rows.values()) row.show(report);
        CheckResult bounds = report.get(ChecksRunner.Check.BOUNDS);
        rows.get(CheckGroup.OUTSIDE_MAP).explain(bounds.args[bounds.args.length - 2], bounds.args[bounds.args.length - 1]);
        fix.setEnabled(!report.get(ChecksRunner.Check.HEIGHTS).nodes.isEmpty());
        delete.setEnabled(!bounds.nodes.isEmpty());
        deleteIsolated.setEnabled(!report.get(ChecksRunner.Check.ISOLATED).nodes.isEmpty());
        fixLinks.setEnabled(!report.get(ChecksRunner.Check.LINKS).nodes.isEmpty());
        merge.setEnabled(!report.get(ChecksRunner.Check.OVERLAPS).nodes.isEmpty());
        if (((Number) distance.getValue()).doubleValue() != overlapScanDistance) distance.setValue(overlapScanDistance);
        reportFooter = String.format(Locale.ROOT, getLocaleString("checks_footer"), report.nodeCount,
                String.format(Locale.ROOT, "%.0f", report.totalMillis + report.snapshotMillis));
        footer.setText(reportFooter);
        revalidate();
        repaint();
    }

    /** Dims the verdicts while the checks run again after a change, and the map badges with them. */
    void setStale(boolean stale) {
        for (Row row : rows.values()) row.setStale(stale);
        footer.setText(stale ? getLocaleString("checks_rechecking") : reportFooter);
        getMapPanel().repaint();
    }

    private void deleteIsolated() {
        if (last != null) OutOfBoundsFix.confirmAndDelete(last.get(ChecksRunner.Check.ISOLATED).nodes, "dialog_delete_isolated_nodes");
    }

    private void fixLinks() {
        LinkFix fix = new LinkFix(RoadMap.networkNodesList);
        if (fix.isEmpty()) return;
        fix.applyAsAction();
        AutoDriveEditor.AutoDriveEditor.changeManager.addChangeable(fix);
        getMapPanel().repaint();
        runner.recheck();
    }

    private void scan() {
        ScanManager.scanNetworkForOverlapNodes(overlapScanDistance);
        getMapPanel().repaint();
    }

    private void merge() {
        // the merge folds the nodes the scan marked, so mark them with the current distance first
        ScanManager.scanNetworkForOverlapNodes(overlapScanDistance);
        ScanManager.mergeOverlappingNodes();
        getMapPanel().repaint();
        runner.recheck();
    }

    private static void selectAndShow(List<MapNode> nodes) {
        Set<MapNode> alive = new HashSet<>(RoadMap.networkNodesList);
        List<MapNode> present = new ArrayList<>();
        for (MapNode n : nodes) if (alive.contains(n)) present.add(n);
        if (present.isEmpty()) return;
        selectOnly(present);
        getMapPanel().showNodes(present);
    }

    private static JButton actionButton(String textKey, String tooltipKey, Runnable action) {
        JButton b = new JButton(getLocaleString(textKey));
        b.setToolTipText(getLocaleString(tooltipKey));
        b.setFocusable(false);
        b.addActionListener(e -> action.run());
        return b;
    }

    private static WrappedText dimText(String text) {
        WrappedText t = new WrappedText(text);
        t.setForeground(UIManager.getColor("Label.disabledForeground"));
        return t;
    }

    /** One group: icon and title, one line per check with its icon, verdict and Select link, explanation, actions. */
    private static final class Row extends JPanel {
        private final CheckGroup group;
        private final StatusIcon icon = new StatusIcon(16);
        private final List<StatusIcon> lineIcons = new ArrayList<>();
        private final List<WrappedText> lines = new ArrayList<>();
        private final List<JButton> selects = new ArrayList<>();
        private final List<List<MapNode>> lineNodes = new ArrayList<>();
        private final WrappedText explanation;
        private final String explainKey;

        Row(CheckGroup group, String titleKey, String explainKey, JComponent... actions) {
            super(new MigLayout("insets 0, gap 6 3, fillx, hidemode 3", "[]" + "[grow, fill]"));
            setOpaque(false);
            this.group = group;
            this.explainKey = explainKey;
            explanation = dimText(getLocaleString(explainKey));
            JLabel title = new JLabel(getLocaleString(titleKey));
            title.setFont(title.getFont().deriveFont(Font.BOLD));
            add(new JLabel(icon), "top, gaptop 2");
            add(title, "wrap");
            for (int i = 0; i < group.checks.size(); i++) {
                StatusIcon small = new StatusIcon(11);
                WrappedText line = new WrappedText("");
                JButton select = selectLink();
                int index = i;
                lineNodes.add(Collections.emptyList());
                select.addActionListener(e -> selectAndShow(lineNodes.get(index)));
                lineIcons.add(small);
                lines.add(line);
                selects.add(select);
                JPanel sub = new JPanel(new MigLayout("insets 0, gap 5 0, fillx, hidemode 3", "[][grow, fill][]"));
                sub.setOpaque(false);
                sub.add(new JLabel(small), "top, gaptop 4");
                sub.add(line);
                sub.add(select, "top");
                add(sub, "skip 1, wrap");
            }
            add(explanation, "skip 1, wrap");
            if (actions.length > 0) {
                JPanel bar = new JPanel(new MigLayout("insets 0, gap 6, hidemode 3"));
                bar.setOpaque(false);
                for (JComponent a : actions) bar.add(a);
                add(bar, "skip 1, gaptop 2");
            }
        }

        private static JButton selectLink() {
            JButton b = new JButton();
            b.putClientProperty("JButton.buttonType", "toolBarButton");
            b.setMargin(new Insets(0, 4, 0, 4));
            b.setFocusable(false);
            Color link = UIManager.getColor("Component.linkColor");
            b.setForeground(link != null ? link : new Color(0x2f6fd6));
            b.setVisible(false);
            return b;
        }

        void setStale(boolean stale) {
            Color fg = UIManager.getColor(stale ? "Label.disabledForeground" : "Label.foreground");
            for (WrappedText line : lines) line.setForeground(fg);
            icon.faded = stale;
            for (StatusIcon i : lineIcons) i.faded = stale;
            repaint();
        }

        void showWaiting() {
            icon.status = null;
            for (int i = 0; i < lines.size(); i++) {
                lineIcons.get(i).status = null;
                lines.get(i).setText(i == 0 ? getLocaleString("checks_waiting") : "");
                setNodes(i, Collections.emptyList());
            }
            repaint();
        }

        void show(ChecksRunner.Report report) {
            icon.status = group.status(report);
            for (int i = 0; i < group.checks.size(); i++) {
                CheckResult r = report.get(group.checks.get(i));
                lines.get(i).setText(String.format(getLocaleString(r.verdictKey), r.args));
                lineIcons.get(i).status = r.status;
                setNodes(i, r.nodes);
            }
            repaint();
        }

        private void setNodes(int i, List<MapNode> nodes) {
            lineNodes.set(i, nodes);
            JButton b = selects.get(i);
            b.setVisible(!nodes.isEmpty());
            b.setText(String.format(getLocaleString(nodes.size() == 1 ? "checks_select_one" : "checks_select"), nodes.size()));
            b.setToolTipText(String.format(getLocaleString("checks_select_tooltip"), nodes.size()));
        }

        void explain(Object halfX, Object halfZ) {
            explanation.setText(String.format(getLocaleString(explainKey), halfX, halfZ));
        }
    }

    /** A disc in the status colour with its sign: tick, exclamation mark, cross or dash. */
    static final class StatusIcon implements Icon {
        static final Color OK = new Color(0x3a9d5d), INFO = new Color(0x3d7fc4), WARNING = new Color(0xd99a1e), ERROR = new Color(0xd2483e), NONE = new Color(0x9a9a9a);
        private final int size;
        CheckStatus status;
        // drawn translucent while the checks are out of date
        boolean faded;

        StatusIcon(int size) { this.size = size; }

        @Override public int getIconWidth() { return size; }
        @Override public int getIconHeight() { return size; }

        @Override
        public void paintIcon(Component c, Graphics g, int x, int y) {
            Graphics2D g2 = (Graphics2D) g.create();
            g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            g2.translate(x, y);
            if (faded) g2.setComposite(AlphaComposite.getInstance(AlphaComposite.SRC_OVER, CheckBadges.STALE_ALPHA));
            // drawn on a 16 px grid, scaled to the icon size
            g2.scale(size / 16.0, size / 16.0);
            if (status == null) {
                g2.setColor(NONE);
                g2.setStroke(new BasicStroke(1.5f));
                g2.drawOval(1, 1, 16 - 3, 16 - 3);
                g2.dispose();
                return;
            }
            g2.setColor(status == CheckStatus.OK ? OK : status == CheckStatus.INFO ? INFO : status == CheckStatus.WARNING ? WARNING : status == CheckStatus.ERROR ? ERROR : NONE);
            g2.fillOval(0, 0, 16 - 1, 16 - 1);
            g2.setColor(Color.WHITE);
            g2.setStroke(new BasicStroke(2f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
            switch (status) {
                case OK:
                    g2.drawPolyline(new int[]{4, 7, 11}, new int[]{8, 11, 5}, 3);
                    break;
                case WARNING:
                    g2.drawLine(7, 4, 7, 8);
                    g2.fillOval(6, 10, 3, 3);
                    break;
                case INFO:
                    g2.fillOval(6, 3, 3, 3);
                    g2.drawLine(7, 8, 7, 11);
                    break;
                case ERROR:
                    g2.drawLine(5, 5, 10, 10);
                    g2.drawLine(10, 5, 5, 10);
                    break;
                default:
                    g2.drawLine(4, 7, 11, 7);
            }
            g2.dispose();
        }
    }

    @Override public Dimension getPreferredScrollableViewportSize() { return getPreferredSize(); }
    @Override public int getScrollableUnitIncrement(Rectangle r, int o, int d) { return 16; }
    @Override public int getScrollableBlockIncrement(Rectangle r, int o, int d) { return Math.max(16, r.height - 32); }
    @Override public boolean getScrollableTracksViewportWidth() { return true; }
    @Override public boolean getScrollableTracksViewportHeight() { return false; }
}
