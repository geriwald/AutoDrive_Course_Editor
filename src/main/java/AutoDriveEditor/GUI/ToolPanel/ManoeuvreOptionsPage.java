package AutoDriveEditor.GUI.ToolPanel;

import AutoDriveEditor.Classes.Links.LinkEnd;
import AutoDriveEditor.Classes.Manoeuvres.ManoeuvreVehicle;
import AutoDriveEditor.Classes.Manoeuvres.ReverseParkingPlan;
import AutoDriveEditor.GUI.Buttons.ToolToolTip;
import AutoDriveEditor.GUI.Buttons.Toolbar.Nodes.ManoeuvreButton;
import AutoDriveEditor.RoadNetwork.MapNode;
import AutoDriveEditor.XMLConfig.ToolSettings;
import net.miginfocom.swing.MigLayout;

import javax.swing.*;
import javax.swing.event.DocumentEvent;
import javax.swing.event.DocumentListener;
import java.awt.*;
import java.util.Locale;

import static AutoDriveEditor.Locale.LocaleManager.getLocaleString;

/**
 * The Manoeuvre tool's page (spec 16.3): the Manoeuvre row first (one card, Reverse parking, with
 * "More manoeuvres coming soon"), Node type, the Vehicle cards with what the chosen one assumes;
 * with a manoeuvre pending, the destination, the merged points, the warnings and the rules that
 * block Apply, then Cancel and Apply with the pending line at their left.
 */
public class ManoeuvreOptionsPage extends JPanel {

    private static final String[] VEHICLE_ICONS = {"vehicle_car", "vehicle_tractor", "vehicle_tractor_trailer", "vehicle_truck_trailer"};

    private final OptionRow manoeuvreRow, vehicleRow;
    private final NodeTypeChooser nodeType;
    private final JLabel vehicleAssumes = dim();
    private final JPanel pendingSection = new JPanel(new MigLayout("wrap 1, insets 0, gap 0 4, hidemode 3", "[grow, fill]"));
    private final JLabel destinationLine = text();
    private final JPanel destinationRow;
    private final JTextField destinationField = new JTextField();
    private final JPanel garageMerged, turnaroundMerged;
    private final JLabel garageMergedLabel = text(), turnaroundMergedLabel = text();
    private final JLabel tightestLine = text(), measureLine = text(), problemsLine = text();
    private final ApplyCancel applyCancel;
    private boolean syncingField;

    public ManoeuvreOptionsPage() {
        super(new MigLayout("wrap 1, insets 0, gap 0 6, hidemode 3", "[grow, fill]"));
        setOpaque(false);

        OptionCard reverseParking = new OptionCard(getLocaleString("toolpanel_manoeuvre_reverse_parking"),
                CardGlyphs.svg("editor/toolpanel/manoeuvre_reverse_parking.svg"), () -> {}).describe("help_option_manoeuvre_reverse_parking_what");
        JPanel strip = new JPanel(new MigLayout("insets 0, gap 6 0", "[][grow]", "[center]"));
        strip.setOpaque(false);
        strip.add(reverseParking);
        // dim text that wraps to a second line rather than ending in "…"
        AutoDriveEditor.GUI.Help.WrappedText soon = new AutoDriveEditor.GUI.Help.WrappedText(getLocaleString("toolpanel_manoeuvre_more_soon"));
        soon.setForeground(UIManager.getColor("Label.disabledForeground"));
        soon.setFont(ToolPanel.textFont());
        strip.add(soon, "wmin 0, growx");
        putClientProperty("moreSoon", soon);
        manoeuvreRow = new OptionRow("toolpanel_manoeuvre_label", () -> 1, strip, reverseParking);
        add(manoeuvreRow);

        nodeType = new NodeTypeChooser(ToolSettings::getManoeuvreNodeType, ToolSettings::setManoeuvreNodeType);
        add(nodeType);

        ManoeuvreVehicle[] vehicles = ManoeuvreVehicle.values();
        OptionCard[] cards = new OptionCard[vehicles.length];
        for (int i = 0; i < vehicles.length; i++) {
            ManoeuvreVehicle v = vehicles[i];
            String key = v.name().toLowerCase(Locale.ROOT);
            cards[i] = new OptionCard(getLocaleString("toolpanel_vehicle_" + key),
                    CardGlyphs.svg("editor/toolpanel/" + VEHICLE_ICONS[i] + ".svg"),
                    () -> ToolSettings.setManoeuvreVehicle(v)).describe("help_option_vehicle_what");
        }
        vehicleRow = new OptionRow("toolpanel_vehicle_label", () -> ToolSettings.getManoeuvreVehicle().ordinal(), cards);
        add(vehicleRow);
        JPanel assumes = new JPanel(new MigLayout("insets 0, gap 6 0", "[" + OptionRow.labelWidth() + "!][grow]"));
        assumes.setOpaque(false);
        assumes.add(new JLabel());
        assumes.add(vehicleAssumes, "wmin 0");
        add(assumes, "gaptop 0");

        pendingSection.setOpaque(false);
        destinationRow = new JPanel(new MigLayout("insets 0, gap 6 0", "[" + OptionRow.labelWidth() + "!][grow, fill]"));
        destinationRow.setOpaque(false);
        JLabel nameLabel = text();
        nameLabel.setText(getLocaleString("toolpanel_manoeuvre_destination_name"));
        destinationRow.add(nameLabel);
        destinationField.setFont(ToolPanel.textFont());
        destinationField.getDocument().addDocumentListener(new DocumentListener() {
            @Override public void insertUpdate(DocumentEvent e) { typed(); }
            @Override public void removeUpdate(DocumentEvent e) { typed(); }
            @Override public void changedUpdate(DocumentEvent e) { typed(); }
        });
        destinationRow.add(destinationField, "wmin 60");
        pendingSection.add(destinationRow);
        pendingSection.add(destinationLine);
        garageMerged = mergedRow(garageMergedLabel, ManoeuvreButton.Handle.GARAGE);
        turnaroundMerged = mergedRow(turnaroundMergedLabel, ManoeuvreButton.Handle.TURNAROUND);
        pendingSection.add(garageMerged);
        pendingSection.add(turnaroundMerged);
        pendingSection.add(tightestLine);
        pendingSection.add(measureLine);
        pendingSection.add(problemsLine);
        JLabel pendingLabel = text();
        pendingLabel.setText(getLocaleString("toolpanel_manoeuvre_pending"));
        applyCancel = new ApplyCancel(pendingLabel, "help_action_ManoeuvreCancel_what", ManoeuvreButton::cancelPending,
                "controls_manoeuvre_enter", ManoeuvreButton::applyPending);
        pendingSection.add(applyCancel.row, "gaptop 2");
        putClientProperty("applyButton", applyCancel.apply);
        putClientProperty("cancelButton", applyCancel.cancel);
        putClientProperty("destinationField", destinationField);
        add(pendingSection);

        Runnable follow = this::showState;
        ToolPanelListeners.followToolSettings(this, follow);
        Runnable flash = this::flash;
        ManoeuvreButton.addListener(follow);
        ManoeuvreButton.addFlashListener(flash);
        addHierarchyListener(e -> {
            ManoeuvreButton.removeListener(follow);
            ManoeuvreButton.removeFlashListener(flash);
            if (getParent() != null) {
                ManoeuvreButton.addListener(follow);
                ManoeuvreButton.addFlashListener(flash);
            }
        });
        showState();
    }

    private static JLabel text() {
        JLabel l = new JLabel();
        l.setFont(ToolPanel.textFont());
        return l;
    }

    private static JLabel dim() {
        JLabel l = text();
        l.setForeground(UIManager.getColor("Label.disabledForeground"));
        return l;
    }

    private JPanel mergedRow(JLabel label, ManoeuvreButton.Handle which) {
        JPanel row = new JPanel(new MigLayout("insets 0, gap 6 0", "[][]push", "[center]"));
        row.setOpaque(false);
        row.add(label);
        JButton detach = new ToolToolTip.Button(getLocaleString("toolpanel_manoeuvre_detach"), null);
        ToolToolTip.install(detach, getLocaleString("toolpanel_manoeuvre_detach"), getLocaleString("help_action_ManoeuvreDetach_what"), "", null);
        detach.setFont(ToolPanel.textFont());
        detach.setRequestFocusEnabled(false);
        detach.addActionListener(e -> ManoeuvreButton.detach(which));
        row.add(detach);
        return row;
    }

    private void typed() {
        if (!syncingField) ManoeuvreButton.setDestinationName(destinationField.getText());
    }

    private void showState() {
        manoeuvreRow.sync();
        nodeType.sync();
        vehicleRow.sync();
        ManoeuvreVehicle v = ToolSettings.getManoeuvreVehicle();
        vehicleAssumes.setText(getLocaleString("toolpanel_vehicle_assumes")
                .replace("{radius}", metres(v.radius)).replace("{length}", metres(v.length)));
        ReverseParkingPlan plan = ManoeuvreButton.plan();
        pendingSection.setVisible(plan != null);
        if (plan != null) showPending(plan, v);
        revalidate();
        repaint();
    }

    private void showPending(ReverseParkingPlan plan, ManoeuvreVehicle v) {
        LinkEnd garage = ManoeuvreButton.getGarage();
        MapNode g = garage.getNode();
        boolean hasDestination = g != null && g.hasMapMarker();
        destinationRow.setVisible(!hasDestination);
        destinationLine.setVisible(hasDestination);
        if (hasDestination) {
            int parked = g.isParkDestination() ? g.getParkedVehiclesList().size() : 0;
            destinationLine.setText(getLocaleString("toolpanel_manoeuvre_destination").replace("{name}", g.getMarkerName())
                    .replace("{n}", String.valueOf(parked)));
        } else {
            String name = ManoeuvreButton.getDestinationName();
            if (!destinationField.isFocusOwner()) {
                syncingField = true;
                destinationField.setText(name != null ? name : ManoeuvreButton.defaultDestinationName());
                syncingField = false;
            }
        }
        merged(garageMerged, garageMergedLabel, g, "toolpanel_manoeuvre_garage_node");
        merged(turnaroundMerged, turnaroundMergedLabel, ManoeuvreButton.getTurnaround().getNode(), "toolpanel_manoeuvre_turnaround_node");

        Color warn = new Color(0xd9, 0x9a, 0x1e), bad = new Color(0xd2, 0x48, 0x3e);
        boolean tight = !plan.curves.isEmpty() && plan.tightest < v.radius * 0.99;
        tightestLine.setVisible(tight);
        tightestLine.setForeground(warn);
        if (tight) tightestLine.setText(getLocaleString("toolpanel_manoeuvre_tightest")
                .replace("{r}", metres(plan.tightest)).replace("{radius}", metres(v.radius)));
        ReverseParkingPlan.Measure m = plan.measure();
        measureLine.setVisible(m != ReverseParkingPlan.Measure.LONG_ENOUGH);
        measureLine.setForeground(m == ReverseParkingPlan.Measure.SHORT ? warn : bad);
        measureLine.setText(getLocaleString("toolpanel_manoeuvre_measure")
                .replace("{span}", metres(plan.alignSpan())).replace("{length}", metres(v.length)));
        StringBuilder problems = new StringBuilder();
        for (ReverseParkingPlan.Problem p : plan.problems) {
            if (problems.length() > 0) problems.append("<br>");
            problems.append(getLocaleString("toolpanel_manoeuvre_problem_" + p.name().toLowerCase(Locale.ROOT)));
        }
        problemsLine.setVisible(problems.length() > 0);
        problemsLine.setForeground(bad);
        problemsLine.setText("<html>" + problems + "</html>");
        applyCancel.apply.setEnabled(plan.isValid());
    }

    private static void merged(JPanel row, JLabel label, MapNode node, String key) {
        row.setVisible(node != null);
        if (node != null) label.setText(getLocaleString(key).replace("{id}", String.valueOf(node.id)));
    }

    private static String metres(double m) { return String.format(Locale.ROOT, "%.1f", m).replace(".0", ""); }

    // a right click that keeps the pending manoeuvre lights the Pending section for a moment
    private void flash() {
        Color accent = UIManager.getColor("Component.accentColor");
        Color bg = UIManager.getColor("Panel.background");
        if (accent == null || bg == null) return;
        pendingSection.setOpaque(true);
        pendingSection.setBackground(new Color((accent.getRed() + 2 * bg.getRed()) / 3, (accent.getGreen() + 2 * bg.getGreen()) / 3,
                (accent.getBlue() + 2 * bg.getBlue()) / 3));
        pendingSection.repaint();
        Timer off = new Timer(700, e -> {
            pendingSection.setOpaque(false);
            pendingSection.repaint();
        });
        off.setRepeats(false);
        off.start();
    }
}
