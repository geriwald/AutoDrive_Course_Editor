package AutoDriveEditor.GUI.ToolPanel;

import AutoDriveEditor.GUI.Buttons.Toolbar.Nodes.DeformPathButton;
import AutoDriveEditor.RoadNetwork.Falloff;
import AutoDriveEditor.RoadNetwork.PathDeform;
import AutoDriveEditor.XMLConfig.ToolSettings;
import net.miginfocom.swing.MigLayout;

import javax.swing.*;

import static AutoDriveEditor.Locale.LocaleManager.getLocaleString;

/**
 * The Deform tool's page (spec 2026-12-01-path-deform-tool, 4.2): Falloff (Smooth, Linear,
 * Sharp), Radius (a logarithmic slider from 2 to 200 m, also moved by the wheel during a drag),
 * Resample on release, and during a drag the Speed row of what the release will give.
 */
public class DeformOptionsPage extends JPanel {

    /** Slider steps from the smallest to the largest radius. */
    static final int STEPS = 1000;

    private final OptionRow falloffRow, resampleRow;
    private final JSlider radius = new JSlider(0, STEPS);
    private final JLabel radiusValue = new JLabel();
    private final SpeedRow speedRow = new SpeedRow();
    private boolean syncing;

    public DeformOptionsPage() {
        super(new MigLayout("wrap 1, insets 0, gap 0 6, hidemode 3", "[grow, fill]"));
        setOpaque(false);

        Falloff[] shapes = Falloff.values();
        OptionCard[] cards = new OptionCard[shapes.length];
        for (int i = 0; i < shapes.length; i++) {
            Falloff f = shapes[i];
            String key = f.name().toLowerCase();
            cards[i] = new OptionCard(getLocaleString("toolpanel_deform_" + key), CardGlyphs.falloff(f),
                    () -> ToolSettings.setDeformFalloff(f)).describe("help_option_deform_" + key + "_what");
        }
        falloffRow = new OptionRow("toolpanel_deform_falloff_label", () -> ToolSettings.getDeformFalloff().ordinal(), cards);
        add(falloffRow);

        radius.setOpaque(false);
        radius.setRequestFocusEnabled(false);
        radius.addChangeListener(e -> {
            if (syncing) return;
            ToolSettings.setDeformRadius(radiusAt(radius.getValue()));
        });
        radiusValue.setFont(ToolPanel.textFont());
        JPanel content = new JPanel(new MigLayout("insets 0, gap 6 0", "[grow, fill][right, 44!]", "[center]"));
        content.setOpaque(false);
        content.add(radius, "wmin 0");
        content.add(radiusValue);
        add(new OptionRow("toolpanel_deform_radius_label", () -> -1, content));

        OptionCard[] toggle = new OptionCard[1];
        toggle[0] = new OptionCard(getLocaleString("toolpanel_deform_resample"), CardGlyphs.RESAMPLE,
                () -> ToolSettings.setDeformResample(toggle[0].isSelected())).describe("help_option_deform_resample_what");
        JPanel strip = new JPanel(new MigLayout("insets 0", "[]push", "[center]"));
        strip.setOpaque(false);
        strip.add(toggle[0], "wmin pref");
        resampleRow = new OptionRow("toolpanel_deform_resample_label", () -> ToolSettings.isDeformResample() ? 1 : 0, strip, toggle[0]);
        add(resampleRow);

        add(speedRow);
        putClientProperty("radiusSlider", radius);
        putClientProperty("radiusValue", radiusValue);
        putClientProperty("speedRow", speedRow);

        Runnable follow = this::showState;
        ToolPanelListeners.followToolSettings(this, follow);
        DeformPathButton.addListener(follow);
        addHierarchyListener(e -> {
            DeformPathButton.removeListener(follow);
            if (getParent() != null) DeformPathButton.addListener(follow);
        });
        showState();
    }

    /** The radius at a slider position: logarithmic, 2 m at 0, 200 m at the end. */
    static double radiusAt(int value) {
        return PathDeform.MIN_RADIUS * Math.pow(PathDeform.MAX_RADIUS / PathDeform.MIN_RADIUS, value / (double) STEPS);
    }

    /** The slider position of a radius. */
    static int valueOf(double r) {
        double v = Math.log(PathDeform.clampRadius(r) / PathDeform.MIN_RADIUS) / Math.log(PathDeform.MAX_RADIUS / PathDeform.MIN_RADIUS);
        return (int) Math.round(v * STEPS);
    }

    private void showState() {
        falloffRow.sync();
        resampleRow.sync();
        syncing = true;
        try {
            double r = ToolSettings.getDeformRadius();
            if (Math.abs(radiusAt(radius.getValue()) - r) > 1e-6) radius.setValue(valueOf(r));
            radiusValue.setText(getLocaleString("toolpanel_deform_radius_value").replace("{r}", String.valueOf(Math.round(r))));
        } finally {
            syncing = false;
        }
        speedRow.setVisible(DeformPathButton.isDragging());
        if (DeformPathButton.isDragging()) speedRow.setSpeed(DeformPathButton.slowest());
    }
}
