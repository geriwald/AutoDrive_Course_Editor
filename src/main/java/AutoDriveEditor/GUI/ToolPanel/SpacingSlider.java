package AutoDriveEditor.GUI.ToolPanel;

import AutoDriveEditor.Classes.Util_Classes.NodeSpacing;
import AutoDriveEditor.GUI.Help.GestureGlyph;
import AutoDriveEditor.GUI.Help.GestureRow;
import AutoDriveEditor.XMLConfig.ToolSettings;
import net.miginfocom.swing.MigLayout;

import javax.swing.*;
import java.awt.*;

import static AutoDriveEditor.AutoDriveEditor.curveManager;
import static AutoDriveEditor.Locale.LocaleManager.getLocaleString;

/**
 * The node spacing of new links in the Tool panel: 1 to 12 m in half metres. It shares its
 * value with Ctrl + wheel through {@link ToolSettings}, so either one moves the other.
 */
public class SpacingSlider extends JPanel {

    private final JSlider slider = new JSlider(0, NodeSpacing.SLIDER_MAX_INDEX);
    private final JLabel value = new JLabel();
    // the shortcut, as everywhere: "Shortcut:" then the key cap and the wheel glyph
    private final JPanel hint = new JPanel(new MigLayout("insets 0, gap 4 0", "", "[center]"));
    private boolean updating;

    public SpacingSlider() {
        super(new MigLayout("insets 0, gap 6 2", "[" + OptionRow.labelWidth() + ":pref][grow, fill][]"));
        setOpaque(false);
        JLabel label = new JLabel(getLocaleString("toolpanel_spacing_label"));
        label.setFont(ToolPanel.textFont());
        add(label);
        slider.setOpaque(false);
        slider.setFocusable(false);
        // a tick at every whole metre; the half metres between them stay reachable
        slider.setMajorTickSpacing(NodeSpacing.SLIDER_POSITIONS_PER_METRE);
        slider.setPaintTicks(true);
        add(slider);
        value.setFont(ToolPanel.textFont().deriveFont(Font.BOLD));
        add(value, "wmin 48, wrap");
        hint.setOpaque(false);
        JLabel caption = new JLabel(getLocaleString("toolpanel_shortcut_caption"));
        caption.setForeground(UIManager.getColor("Label.disabledForeground"));
        caption.setFont(ToolPanel.textFont());
        hint.add(caption);
        hint.add(new GestureGlyph(new GestureRow(GestureRow.Mouse.WHEEL, "controls_link_ctrl_wheel", "Ctrl")));
        add(hint, "skip 1, span 2");
        slider.addChangeListener(e -> {
            if (updating) return;
            ToolSettings.setSpacing(NodeSpacing.fromSliderIndex(slider.getValue()));
            refreshPreviews();
        });
        Runnable follow = this::showSpacing;
        ToolSettings.addListener(follow);
        // stop listening once the page is thrown away
        addHierarchyListener(e -> {
            ToolSettings.removeListener(follow);
            if (getParent() != null) ToolSettings.addListener(follow);
        });
        showSpacing();
    }

    private void showSpacing() {
        updating = true;
        slider.setValue(NodeSpacing.toSliderIndex(ToolSettings.getSpacing()));
        updating = false;
        value.setText(NodeSpacing.format(ToolSettings.getSpacing()));
    }

    // a line or curve being edited re-spreads its nodes at once
    private static void refreshPreviews() {
        if (curveManager != null && curveManager.getCurrentCurve() != null) curveManager.updateAllCurves();
        if (AutoDriveEditor.AutoDriveEditor.editor != null) AutoDriveEditor.AutoDriveEditor.getMapPanel().repaint();
    }

    public JSlider getSlider() { return slider; }

    public String getValueText() { return value.getText(); }

    public JLabel getValueLabel() { return value; }

    public JComponent getHint() { return hint; }
}
