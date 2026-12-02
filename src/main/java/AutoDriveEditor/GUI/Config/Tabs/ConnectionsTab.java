package AutoDriveEditor.GUI.Config.Tabs;

import AutoDriveEditor.Classes.UI_Components.SliderTicks;
import AutoDriveEditor.Classes.Util_Classes.NodeSpacing;
import AutoDriveEditor.Classes.Util_Classes.TargetSpeed;
import AutoDriveEditor.Classes.Util_Classes.TurnLimit;
import AutoDriveEditor.XMLConfig.ToolSettings;
import com.formdev.flatlaf.extras.FlatSVGIcon;
import net.miginfocom.swing.MigLayout;

import javax.swing.*;
import java.awt.*;
import java.awt.event.ItemEvent;
import java.util.Hashtable;


import static AutoDriveEditor.AutoDriveEditor.getMapPanel;
import static AutoDriveEditor.Classes.Util_Classes.GUIUtils.makeCheckBox;
import static AutoDriveEditor.Classes.Util_Classes.LoggerUtils.LOG;
import static AutoDriveEditor.GUI.Menus.DebugMenu.Logging.LogConfigGUIInfoMenu.bDebugLogConfigGUIInfo;
import static AutoDriveEditor.Locale.LocaleManager.getLocaleString;
import static AutoDriveEditor.Managers.IconManager.*;
import static AutoDriveEditor.XMLConfig.EditorXML.*;

public class ConnectionsTab extends JPanel {

    public ConnectionsTab() {

        setLayout(new MigLayout("center, insets 10 30 0 30", "[]", "[]10[]20[]10[]20[]10[]10[]"));

        // Autosave Label

        JLabel connectionsLabel = new JLabel(getLocaleString("panel_config_list_connections"));
        add(connectionsLabel, "center, span, wrap");

        JPanel connectPanel = new JPanel(new MigLayout("center"));
        connectPanel.putClientProperty("FlatLaf.style", "border: 0,0,0,0,@disabledForeground,1,16; background: darken($Panel.background,5%)");
        FlatSVGIcon connectIcon = getSVGIcon(CONNECT_ICON);
        JLabel connectIconLabel = new JLabel(connectIcon);

        connectPanel.add(connectIconLabel, "span 1 2, gap 10 10 0 0");

        // linear line arrows

        JLabel enableFilledArrowsLabel = new JLabel(getLocaleString("panel_config_tab_connections_filled_arrows") + "  ", JLabel.TRAILING);
        JCheckBox cbEnableFilledArrows = makeCheckBox(enableFilledArrowsLabel, "FilledArrows", null, true, bFilledArrows);
        //cbEnableFilledArrows.addItemListener(e -> bFilledArrows = e.getStateChange() == ItemEvent.SELECTED);
        cbEnableFilledArrows.addItemListener(e -> {
            bFilledArrows = e.getStateChange() == ItemEvent.SELECTED;
            getMapPanel().repaint();
        });

        connectPanel.add(enableFilledArrowsLabel, "gap 50 0 0 0");
        connectPanel.add(cbEnableFilledArrows, "wrap");


        add(connectPanel, "center, grow, wrap");

        // Max node spacing: the most a link of a new path may span; curves get closer nodes where they bend

        JLabel spacingTitle = new JLabel(getLocaleString("panel_config_tab_connections_spacing"));
        add(spacingTitle, "center, span, wrap, gapbottom 10");
        add(spacingPanel(), "center, grow, wrap");

        // Hidden Connections Transparency slider

        JLabel hiddenConnectionsLabel = new JLabel(getLocaleString("panel_config_tab_connections_transparency"));
        add(hiddenConnectionsLabel, "center, span, wrap, gapbottom 10");

        JPanel transparencyPanel = new JPanel(new MigLayout());
        transparencyPanel.putClientProperty("FlatLaf.style", "border: 0,0,0,0,@disabledForeground,1,16; background: darken($Panel.background,5%)");
        FlatSVGIcon transparencyIcon = getSVGIcon(HIDDEN_ICON);
        JLabel transparencyIconLabel = new JLabel(transparencyIcon);

        JLabel hiddenNodesTransparencyLabel = new JLabel(getLocaleString("panel_config_tab_connections_transparency_level"), JLabel.TRAILING);
        JSlider hiddenNodesTransparencySlider = new JSlider(SwingConstants.HORIZONTAL);
        JTextField hiddenNodesTransparencyTextField = new JTextField();
        hiddenNodesTransparencyTextField.setEditable(false);
        hiddenNodesTransparencyTextField.setText((int)(hiddenNodesTransparencyLevel*100) + "%");

        hiddenNodesTransparencySlider.addChangeListener(e -> {
            JSlider source = (JSlider) e.getSource();
            if (source.getValueIsAdjusting()) {
                hiddenNodesTransparencyTextField.setText(source.getValue() + "%");
                hiddenNodesTransparencyLevel = (float) source.getValue() / 100;
                if (bDebugLogConfigGUIInfo) LOG.info("Hidden Nodes Transparency Level = {}", hiddenNodesTransparencyLevel);
                getMapPanel().repaint();
            }
        });
        hiddenNodesTransparencySlider.setBorder(BorderFactory.createEmptyBorder(0,0,0,0));
        hiddenNodesTransparencySlider.setSnapToTicks(true);
        hiddenNodesTransparencySlider.setMajorTickSpacing(10);
        hiddenNodesTransparencySlider.setMinimum(0);
        hiddenNodesTransparencySlider.setMaximum(100);
        hiddenNodesTransparencySlider.setValue((int)(hiddenNodesTransparencyLevel*100));
        hiddenNodesTransparencySlider.setOpaque(false);
        // snaps to the major spacing of 10, so ticks are drawn every 10 and labelled every 50
        SliderTicks.apply(hiddenNodesTransparencySlider, 10, 0, SliderTicks.labelsAt("%", 0, 50, 100));

        transparencyPanel.add(transparencyIconLabel, "span 1 2, gap 15 0 0 0");
        transparencyPanel.add(hiddenNodesTransparencyLabel, "center, span, wrap");
        transparencyPanel.add(hiddenNodesTransparencySlider, "center");
        transparencyPanel.add(hiddenNodesTransparencyTextField);

        add(transparencyPanel, "center, grow");

    }

    // 1 to 12 m, half metres up to 5 m then whole metres, shared with the pending paths through ToolSettings
    private static JPanel spacingPanel() {
        JPanel panel = new JPanel(new MigLayout());
        panel.putClientProperty("FlatLaf.style", "border: 0,0,0,0,@disabledForeground,1,16; background: darken($Panel.background,5%)");
        JLabel label = new JLabel(getLocaleString("toolpanel_spacing_label"), JLabel.TRAILING);
        JSlider slider = new JSlider(SwingConstants.HORIZONTAL, 0, NodeSpacing.SLIDER_MAX_INDEX, NodeSpacing.toSliderIndex(ToolSettings.getSpacing()));
        JLabel value = new JLabel(NodeSpacing.format(ToolSettings.getSpacing()));
        value.setFont(value.getFont().deriveFont(Font.BOLD));
        slider.setOpaque(false);
        slider.setSnapToTicks(true);
        Hashtable<Integer, JComponent> labels = new Hashtable<>();
        for (double metres : new double[]{NodeSpacing.MIN, NodeSpacing.FINE_LIMIT, NodeSpacing.MAX}) {
            JLabel tick = new JLabel((int) metres + " m");
            tick.putClientProperty("FlatLaf.styleClass", "small");
            labels.put(NodeSpacing.toSliderIndex(metres), tick);
        }
        SliderTicks.apply(slider, 1, 0, labels);
        slider.addChangeListener(e -> {
            // live: the pending paths respace and the map repaints through the ToolSettings listeners
            ToolSettings.setSpacing(NodeSpacing.fromSliderIndex(slider.getValue()));
            value.setText(NodeSpacing.format(ToolSettings.getSpacing()));
        });
        panel.add(label, "center, span, wrap");
        panel.add(slider, "center, w 260!");
        panel.add(value, "wmin 52, wrap");
        JLabel speedLabel = new JLabel(getLocaleString("panel_config_tab_connections_target_speed"), JLabel.TRAILING);
        JComboBox<SpeedChoice> speed = targetSpeedBox();
        speedLabel.setToolTipText(speed.getToolTipText());
        panel.add(speedLabel, "center, span, split 2, gaptop 10");
        panel.add(speed, "wrap");
        JSpinner lateral = lateralAccelerationSpinner();
        JLabel lateralLabel = new JLabel(getLocaleString("panel_config_tab_connections_lateral_acceleration"), JLabel.TRAILING);
        lateralLabel.setToolTipText(lateral.getToolTipText());
        panel.add(lateralLabel, "center, span, split 3, gaptop 6");
        panel.add(lateral);
        panel.add(new JLabel(getLocaleString("panel_config_tab_connections_lateral_acceleration_unit")));
        return panel;
    }

    // radius-safe spacing (speed view spec, revised 2026-12-02): a curve's safe speed is sqrt(a x R)
    private static JSpinner lateralAccelerationSpinner() {
        JSpinner spinner = new JSpinner(new SpinnerNumberModel(ToolSettings.getLateralAcceleration(),
                TurnLimit.MIN_LATERAL_ACCELERATION, TurnLimit.MAX_LATERAL_ACCELERATION, 0.1));
        spinner.setName("LateralAcceleration");
        spinner.setEditor(new JSpinner.NumberEditor(spinner, "0.0"));
        spinner.setToolTipText(getLocaleString("panel_config_tab_connections_lateral_acceleration_tooltip"));
        // live: the pending paths respace and the map repaints through the ToolSettings listeners
        spinner.addChangeListener(e -> ToolSettings.setLateralAcceleration(((Number) spinner.getValue()).doubleValue()));
        return spinner;
    }

    /** One Target speed choice as the box shows it. */
    private static final class SpeedChoice {
        final int kmh;

        SpeedChoice(int kmh) { this.kmh = kmh; }

        @Override
        public String toString() {
            return kmh == TargetSpeed.NO_LIMIT ? getLocaleString("panel_config_tab_connections_target_speed_none") : kmh + " km/h";
        }
    }

    // the speed AutoDrive should keep through the bends of new and resampled paths; it sets the largest turn at a node
    private static JComboBox<SpeedChoice> targetSpeedBox() {
        JComboBox<SpeedChoice> box = new JComboBox<>();
        box.setName("TargetSpeed");
        for (int kmh : TargetSpeed.CHOICES) {
            SpeedChoice c = new SpeedChoice(kmh);
            box.addItem(c);
            if (kmh == ToolSettings.getTargetSpeed()) box.setSelectedItem(c);
        }
        box.setToolTipText(getLocaleString("panel_config_tab_connections_target_speed_tooltip"));
        // live: the pending paths respace and the map repaints through the ToolSettings listeners
        box.addActionListener(e -> {
            SpeedChoice c = (SpeedChoice) box.getSelectedItem();
            if (c != null) ToolSettings.setTargetSpeed(c.kmh);
        });
        return box;
    }
}
