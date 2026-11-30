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
 * The Checks panel: one row per check with its status icon, a one-line verdict, a short
 * explanation, a count that selects the nodes concerned and the action that fixes them.
 * The rows follow the reports of its {@link ChecksRunner}.
 */
public class ChecksPanel extends JPanel implements Scrollable {

    private final EnumMap<ChecksRunner.Check, Row> rows = new EnumMap<>(ChecksRunner.Check.class);
    private final WrappedText footer = dimText("");
    private final ChecksRunner runner = new ChecksRunner(this::show);
    private final JButton fix, centre, delete, scan, merge;
    private final JSpinner distance;

    public ChecksPanel() {
        super(new MigLayout("wrap 1, insets 6 8 8 8, gap 0 10, fillx", "[grow, fill]"));

        fix = actionButton("checks_fix", "checks_fix_tooltip", NodeHeightFix::confirmAndFix);
        centre = actionButton("checks_centre", "checks_centre_tooltip", OutOfBoundsFix::confirmAndCentre);
        delete = actionButton("checks_delete", "checks_delete_tooltip", OutOfBoundsFix::confirmAndDelete);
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

        addRow(ChecksRunner.Check.HEIGHTMAP, "checks_title_heightmap", "checks_explain_heightmap");
        addRow(ChecksRunner.Check.SCALE, "checks_title_scale", "checks_explain_scale");
        addRow(ChecksRunner.Check.HEIGHTS, "checks_title_heights", "checks_explain_heights", fix);
        addRow(ChecksRunner.Check.OVERLAPS, "checks_title_overlaps", "checks_explain_overlaps", distanceBox, scan, merge);
        addRow(ChecksRunner.Check.BOUNDS, "checks_title_bounds", "checks_explain_bounds", centre, delete);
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

    private void addRow(ChecksRunner.Check check, String titleKey, String explainKey, JComponent... actions) {
        Row row = new Row(titleKey, explainKey, actions);
        rows.put(check, row);
        add(row);
    }

    /** Before the first report of a config. */
    public final void showWaiting() {
        for (Row row : rows.values()) row.show(null, getLocaleString("checks_waiting"));
        footer.setText("");
        for (JButton b : new JButton[]{fix, centre, delete, merge}) b.setEnabled(false);
        rows.get(ChecksRunner.Check.BOUNDS).explain(1024, 1024);
        revalidate();
        repaint();
    }

    public void show(ChecksRunner.Report report) {
        for (ChecksRunner.Check check : ChecksRunner.Check.values()) {
            CheckResult r = report.get(check);
            rows.get(check).show(r, String.format(getLocaleString(r.verdictKey), r.args));
        }
        CheckResult bounds = report.get(ChecksRunner.Check.BOUNDS);
        rows.get(ChecksRunner.Check.BOUNDS).explain(bounds.args[bounds.args.length - 2], bounds.args[bounds.args.length - 1]);
        fix.setEnabled(!report.get(ChecksRunner.Check.HEIGHTS).nodes.isEmpty());
        centre.setEnabled(!bounds.nodes.isEmpty());
        delete.setEnabled(!bounds.nodes.isEmpty());
        merge.setEnabled(!report.get(ChecksRunner.Check.OVERLAPS).nodes.isEmpty());
        if (((Number) distance.getValue()).doubleValue() != overlapScanDistance) distance.setValue(overlapScanDistance);
        footer.setText(String.format(Locale.ROOT, getLocaleString("checks_footer"), report.nodeCount,
                String.format(Locale.ROOT, "%.0f", report.totalMillis + report.snapshotMillis)));
        revalidate();
        repaint();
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

    private static void selectAndCentre(List<MapNode> nodes) {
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

    /** One check: icon, title and count, verdict, explanation, actions. */
    private static final class Row extends JPanel {
        private final StatusIcon icon = new StatusIcon();
        private final JLabel iconLabel = new JLabel(icon);
        private final WrappedText verdict = new WrappedText("");
        private final WrappedText explanation;
        private final String explainKey;
        private final JButton count = new JButton();
        private List<MapNode> nodes = Collections.emptyList();

        Row(String titleKey, String explainKey, JComponent... actions) {
            super(new MigLayout("insets 0, gap 6 3, fillx, hidemode 3", "[]" + "[grow, fill]"));
            setOpaque(false);
            this.explainKey = explainKey;
            explanation = dimText(getLocaleString(explainKey));
            JLabel title = new JLabel(getLocaleString(titleKey));
            title.setFont(title.getFont().deriveFont(Font.BOLD));
            count.putClientProperty("JButton.buttonType", "toolBarButton");
            count.setMargin(new Insets(0, 4, 0, 4));
            count.setFocusable(false);
            count.setForeground(UIManager.getColor("Component.linkColor") != null ? UIManager.getColor("Component.linkColor") : new Color(0x2f6fd6));
            count.setToolTipText(getLocaleString("checks_select_tooltip"));
            count.addActionListener(e -> selectAndCentre(nodes));

            JPanel head = new JPanel(new MigLayout("insets 0, gap 4, fillx, hidemode 3", "[grow][]"));
            head.setOpaque(false);
            head.add(title);
            head.add(count);
            add(iconLabel, "top, gaptop 2, spany 3");
            add(head, "wrap");
            add(verdict, "wrap");
            add(explanation, "wrap");
            if (actions.length > 0) {
                JPanel bar = new JPanel(new MigLayout("insets 0, gap 6, hidemode 3"));
                bar.setOpaque(false);
                for (JComponent a : actions) bar.add(a);
                add(bar, "skip 1, gaptop 2");
            }
        }

        void show(CheckResult r, String text) {
            icon.status = r == null ? null : r.status;
            iconLabel.repaint();
            verdict.setText(text);
            nodes = r == null ? Collections.emptyList() : r.nodes;
            count.setVisible(!nodes.isEmpty());
            count.setText(String.format(getLocaleString(nodes.size() == 1 ? "checks_select_one" : "checks_select"), nodes.size()));
        }

        void explain(Object halfX, Object halfZ) {
            explanation.setText(String.format(getLocaleString(explainKey), halfX, halfZ));
        }
    }

    /** A disc in the status colour with its sign: tick, exclamation mark, cross or dash. */
    static final class StatusIcon implements Icon {
        static final Color OK = new Color(0x3a9d5d), WARNING = new Color(0xd99a1e), ERROR = new Color(0xd2483e), NONE = new Color(0x9a9a9a);
        private static final int SIZE = 16;
        CheckStatus status;

        @Override public int getIconWidth() { return SIZE; }
        @Override public int getIconHeight() { return SIZE; }

        @Override
        public void paintIcon(Component c, Graphics g, int x, int y) {
            Graphics2D g2 = (Graphics2D) g.create();
            g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            g2.translate(x, y);
            if (status == null) {
                g2.setColor(NONE);
                g2.setStroke(new BasicStroke(1.5f));
                g2.drawOval(1, 1, SIZE - 3, SIZE - 3);
                g2.dispose();
                return;
            }
            g2.setColor(status == CheckStatus.OK ? OK : status == CheckStatus.WARNING ? WARNING : status == CheckStatus.ERROR ? ERROR : NONE);
            g2.fillOval(0, 0, SIZE - 1, SIZE - 1);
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
