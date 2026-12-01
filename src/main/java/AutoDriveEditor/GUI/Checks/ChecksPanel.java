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
    private final JButton fix, deleteIsolated, fixLinks, delete, scan, merge, loadHeightmap, loadHeightmapScale, subdivide;
    // the buttons of each action, to show on the line of their check
    private final Map<CheckLineActions.Action, List<JComponent>> actionButtons = new EnumMap<>(CheckLineActions.Action.class);
    private ChecksRunner.Report last;
    private String reportFooter = "";
    private final JSpinner distance;

    public ChecksPanel() {
        super(new MigLayout("wrap 1, insets " + AutoDriveEditor.GUI.View.DockablePanel.CONTENT_INSETS + ", gap 0 10, fillx", "[grow, fill]"));

        fix = actionButton("checks_fix", "checks_fix_tooltip", NodeHeightFix::confirmAndFix);
        delete = actionButton("checks_delete", "checks_delete_tooltip", OutOfBoundsFix::confirmAndDelete);
        deleteIsolated = actionButton("checks_delete_isolated", "checks_delete_isolated_tooltip", this::deleteIsolated);
        fixLinks = actionButton("checks_fix_links", "checks_fix_links_tooltip", this::fixLinks);
        scan = actionButton("checks_scan", "checks_scan_tooltip", this::scan);
        merge = actionButton("checks_merge", "checks_merge_tooltip", this::merge);
        loadHeightmap = actionButton("checks_load_heightmap", "checks_load_heightmap_tooltip", ChecksPanel::loadHeightmap);
        loadHeightmapScale = actionButton("checks_load_heightmap", "checks_load_heightmap_tooltip", ChecksPanel::loadHeightmap);
        subdivide = actionButton("checks_subdivide", "checks_subdivide_tooltip", this::subdivide);

        distance = distanceSpinner(overlapScanDistance);
        distance.setToolTipText(getLocaleString("checks_distance_tooltip"));
        distance.addChangeListener(e -> overlapScanDistance = ScanManager.clampOverlapDistance(((Number) distance.getValue()).doubleValue()));
        JPanel distanceBox = new JPanel(new MigLayout("insets 0, gap 4"));
        distanceBox.setOpaque(false);
        distanceBox.add(new JLabel(getLocaleString("checks_distance")));
        distanceBox.add(distance);
        distanceBox.add(new JLabel("m"));

        Map<ChecksRunner.Check, List<JComponent>> lineActions = new EnumMap<>(ChecksRunner.Check.class);
        lineActions.put(ChecksRunner.Check.HEIGHTMAP, Collections.singletonList(loadHeightmap));
        lineActions.put(ChecksRunner.Check.SCALE, Collections.singletonList(loadHeightmapScale));
        lineActions.put(ChecksRunner.Check.HEIGHTS, Collections.singletonList(fix));
        lineActions.put(ChecksRunner.Check.ISOLATED, Collections.singletonList(deleteIsolated));
        lineActions.put(ChecksRunner.Check.LINKS, Collections.singletonList(fixLinks));
        lineActions.put(ChecksRunner.Check.OVERLAPS, Arrays.asList(distanceBox, scan, merge));
        lineActions.put(ChecksRunner.Check.LONG_SEGMENTS, Collections.singletonList(subdivide));
        lineActions.put(ChecksRunner.Check.BOUNDS, Collections.singletonList(delete));
        actionButtons.put(CheckLineActions.Action.LOAD_HEIGHTMAP, Arrays.asList(loadHeightmap, loadHeightmapScale));
        actionButtons.put(CheckLineActions.Action.FIX_HEIGHTS, Collections.singletonList(fix));
        actionButtons.put(CheckLineActions.Action.DELETE_ISOLATED, Collections.singletonList(deleteIsolated));
        actionButtons.put(CheckLineActions.Action.FIX_LINKS, Collections.singletonList(fixLinks));
        actionButtons.put(CheckLineActions.Action.SCAN, Arrays.asList(distanceBox, scan));
        actionButtons.put(CheckLineActions.Action.MERGE, Collections.singletonList(merge));
        actionButtons.put(CheckLineActions.Action.SUBDIVIDE, Collections.singletonList(subdivide));
        actionButtons.put(CheckLineActions.Action.DELETE_OUTSIDE, Collections.singletonList(delete));

        addRow(CheckGroup.NODE_HEIGHTS, "checks_title_heights", "checks_explain_heights", lineActions);
        addRow(CheckGroup.CONNECTIVITY, "checks_title_connectivity", "checks_explain_connectivity", lineActions);
        addRow(CheckGroup.GEOMETRY, "checks_title_geometry", "checks_explain_geometry", lineActions);
        addRow(CheckGroup.SPEED, "checks_title_speed", "checks_explain_speed", lineActions);
        addRow(CheckGroup.OUTSIDE_MAP, "checks_title_outside", "checks_explain_outside", lineActions);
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

    private void addRow(CheckGroup group, String titleKey, String explainKey, Map<ChecksRunner.Check, List<JComponent>> actions) {
        Row row = new Row(group, titleKey, explainKey, actions);
        rows.put(group, row);
        add(row);
    }

    /** Before the first report of a config. */
    public final void showWaiting() {
        for (Row row : rows.values()) row.showWaiting();
        footer.setText("");
        for (JButton b : new JButton[]{fix, deleteIsolated, fixLinks, delete, merge, subdivide, loadHeightmap, loadHeightmapScale}) b.setVisible(false);
        rows.get(CheckGroup.OUTSIDE_MAP).explain(1024, 1024);
        revalidate();
        repaint();
    }

    public void show(ChecksRunner.Report report) {
        last = report;
        for (Row row : rows.values()) row.show(report);
        CheckResult bounds = report.get(ChecksRunner.Check.BOUNDS);
        rows.get(CheckGroup.OUTSIDE_MAP).explain(bounds.args[bounds.args.length - 2], bounds.args[bounds.args.length - 1]);
        // each action shows on its line when it has something to act on
        for (ChecksRunner.Check check : ChecksRunner.Check.values()) {
            CheckResult r = report.get(check);
            for (CheckLineActions.Action a : CheckLineActions.of(check)) {
                boolean shown = CheckLineActions.shown(a, r.status, r.nodes.size());
                List<JComponent> buttons = actionButtons.get(a);
                if (a == CheckLineActions.Action.LOAD_HEIGHTMAP) buttons = Collections.singletonList(check == ChecksRunner.Check.HEIGHTMAP ? loadHeightmap : loadHeightmapScale);
                for (JComponent b : buttons) b.setVisible(shown);
            }
        }
        if (((Number) distance.getValue()).doubleValue() != overlapScanDistance) distance.setValue(overlapScanDistance);
        reportFooter = String.format(Locale.ROOT, getLocaleString("checks_footer"), report.nodeCount,
                String.format(Locale.ROOT, "%.0f", report.totalMillis + report.snapshotMillis));
        footer.setText(reportFooter);
        revalidate();
        repaint();
    }

    /** Says the checks are running again after a change; the map greys the badges of the changed nodes. */
    void setStale(boolean stale) {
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

    /** The icon of a check's line; for the tests. */
    StatusIcon lineIcon(ChecksRunner.Check check) {
        for (Row row : rows.values()) {
            int i = row.group.checks.indexOf(check);
            if (i >= 0) return row.lineIcons.get(i);
        }
        return null;
    }

    /** The icon of a group; for the tests. */
    StatusIcon groupIcon(CheckGroup group) {
        return rows.get(group).icon;
    }

    /** The line of a check, with its verdict, Select link and actions; for the tests. */
    public JComponent lineOf(ChecksRunner.Check check) {
        for (Row row : rows.values()) {
            int i = row.group.checks.indexOf(check);
            if (i >= 0) return row.subs.get(i);
        }
        return null;
    }

    // the Import › Heightmap menu action
    private static void loadHeightmap() {
        if (AutoDriveEditor.GUI.Menus.ImportMenu.ImportHeightMapMenu.menu_ImportHeightMap != null) {
            AutoDriveEditor.GUI.Menus.ImportMenu.ImportHeightMapMenu.menu_ImportHeightMap.doClick();
        }
    }

    // nodes along every long link, at the Tool panel's spacing, as one undo step
    private void subdivide() {
        AutoDriveEditor.Classes.Links.LinkEdit edit = LongLinkSubdivider.subdivide(RoadMap.networkNodesList,
                ChecksRunner.LONG_SEGMENT_METRES, AutoDriveEditor.XMLConfig.ToolSettings.getSpacing());
        if (edit.isEmpty()) return;
        AutoDriveEditor.AutoDriveEditor.changeManager.addChangeable(edit);
        AutoDriveEditor.GUI.MapPanel.setStale(true);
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
        private final StatusIcon icon;
        private final List<StatusIcon> lineIcons = new ArrayList<>();
        private final List<WrappedText> lines = new ArrayList<>();
        private final List<JButton> selects = new ArrayList<>();
        private final List<List<MapNode>> lineNodes = new ArrayList<>();
        private final WrappedText explanation;
        private final String explainKey;
        private final List<JPanel> subs = new ArrayList<>();

        Row(CheckGroup group, String titleKey, String explainKey, Map<ChecksRunner.Check, List<JComponent>> actions) {
            super(new MigLayout("insets 0, gap 6 3, fillx, hidemode 3", "[]" + "[grow, fill]"));
            setOpaque(false);
            this.group = group;
            this.explainKey = explainKey;
            icon = new StatusIcon(16, CheckBadges.glyphOf(group));
            explanation = dimText(getLocaleString(explainKey));
            JLabel title = new JLabel(getLocaleString(titleKey));
            title.setFont(title.getFont().deriveFont(Font.BOLD));
            add(new JLabel(icon), "top, gaptop 2");
            add(title, "wrap");
            for (int i = 0; i < group.checks.size(); i++) {
                StatusIcon small = new StatusIcon(16, CheckBadges.glyphOf(group.checks.get(i)));
                WrappedText line = new WrappedText("");
                JButton select = selectLink();
                int index = i;
                lineNodes.add(Collections.emptyList());
                select.addActionListener(e -> selectAndShow(lineNodes.get(index)));
                lineIcons.add(small);
                lines.add(line);
                selects.add(select);
                JPanel sub = new JPanel(new MigLayout("insets 0, gap 5 2, fillx, hidemode 3", "[][grow, fill][]"));
                sub.setOpaque(false);
                sub.add(new JLabel(small), "top, gaptop 1");
                sub.add(line);
                sub.add(select, "top, wrap");
                List<JComponent> lineActions = actions.getOrDefault(group.checks.get(i), Collections.emptyList());
                if (!lineActions.isEmpty()) {
                    // the line's own actions, under its verdict
                    JPanel bar = new JPanel(new MigLayout("insets 0, gap 6, hidemode 3"));
                    bar.setOpaque(false);
                    for (JComponent a : lineActions) bar.add(a);
                    sub.add(bar, "skip 1, span 2");
                }
                subs.add(sub);
                add(sub, "skip 1, wrap");
            }
            add(explanation, "skip 1, wrap");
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

    /**
     * The status of a line or group: a finding shows its check's glyph on the severity disc, the
     * map badge's; a check that found nothing a green tick, one that does not apply a grey dash,
     * one not run yet a grey ring.
     */
    static final class StatusIcon implements Icon {
        static final Color OK = new Color(0x3a9d5d), INFO = CheckBadges.INFO, WARNING = CheckBadges.WARNING, ERROR = CheckBadges.ERROR, NONE = new Color(0x9a9a9a);
        private final int size;
        final CheckBadges.Glyph glyph;
        private final Map<CheckStatus, Icon> discs = new EnumMap<>(CheckStatus.class);
        CheckStatus status;

        StatusIcon(int size, CheckBadges.Glyph glyph) {
            this.size = size;
            this.glyph = glyph;
        }

        @Override public int getIconWidth() { return size; }
        @Override public int getIconHeight() { return size; }

        @Override
        public void paintIcon(Component c, Graphics g, int x, int y) {
            if (status == CheckStatus.INFO || status == CheckStatus.WARNING || status == CheckStatus.ERROR) {
                discs.computeIfAbsent(status, s -> CheckBadges.icon(glyph, s, size)).paintIcon(c, g, x, y);
                return;
            }
            Graphics2D g2 = (Graphics2D) g.create();
            g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            g2.translate(x, y);
            // drawn on a 16 px grid, scaled to the icon size
            g2.scale(size / 16.0, size / 16.0);
            if (status == null) {
                g2.setColor(NONE);
                g2.setStroke(new BasicStroke(1.5f));
                g2.drawOval(1, 1, 16 - 3, 16 - 3);
                g2.dispose();
                return;
            }
            g2.setColor(status == CheckStatus.OK ? OK : NONE);
            g2.fillOval(0, 0, 16 - 1, 16 - 1);
            g2.setColor(Color.WHITE);
            g2.setStroke(new BasicStroke(2f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
            if (status == CheckStatus.OK) g2.drawPolyline(new int[]{4, 7, 11}, new int[]{8, 11, 5}, 3);
            else g2.drawLine(4, 7, 11, 7);
            g2.dispose();
        }
    }

    @Override public Dimension getPreferredScrollableViewportSize() { return getPreferredSize(); }
    @Override public int getScrollableUnitIncrement(Rectangle r, int o, int d) { return 16; }
    @Override public int getScrollableBlockIncrement(Rectangle r, int o, int d) { return Math.max(16, r.height - 32); }
    @Override public boolean getScrollableTracksViewportWidth() { return true; }
    @Override public boolean getScrollableTracksViewportHeight() { return false; }
}
