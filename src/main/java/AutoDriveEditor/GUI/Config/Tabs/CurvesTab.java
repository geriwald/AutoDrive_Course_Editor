package AutoDriveEditor.GUI.Config.Tabs;

import AutoDriveEditor.Classes.UI_Components.SliderTicks;
import com.formdev.flatlaf.extras.FlatSVGIcon;
import net.miginfocom.swing.MigLayout;

import javax.swing.*;

import static AutoDriveEditor.Locale.LocaleManager.getLocaleString;
import static AutoDriveEditor.Managers.IconManager.*;
import static AutoDriveEditor.XMLConfig.EditorXML.*;

/** Settings › Curves: only the control point movement scaler is left; node type, link type and spacing live in the Tool panel. */
public class CurvesTab extends JPanel {

    public CurvesTab() {

        setLayout(new MigLayout("center, insets 10 30 30 30", "[]", "[]15[]"));

        // control point movement scaler

        JLabel scalerLabel = new JLabel(getLocaleString("panel_config_tab_curves_movement"));
        add(scalerLabel, "center, wrap");

        JPanel scalerPanel = new JPanel(new MigLayout("center, gap 0 0 0 0"));
        scalerPanel.putClientProperty("FlatLaf.style", "border: 0,0,0,0,@disabledForeground,1,16; background: darken($Panel.background,5%)");
        FlatSVGIcon scalerIcon = getSVGIcon(MOVEMENT_ICON);
        JLabel scalerIconLabel = new JLabel(scalerIcon);

        JLabel curveControlPointScalerLabel = new JLabel(getLocaleString("panel_config_tab_curves_controlpointscaler"), JLabel.TRAILING);
        JSlider curveControlPointScalerSlider = new JSlider(SwingConstants.HORIZONTAL);
        curveControlPointScalerSlider.setBorder(BorderFactory.createEmptyBorder(0,0,0,0));
        curveControlPointScalerSlider.setSnapToTicks(true);
        curveControlPointScalerSlider.setMajorTickSpacing(1);
        curveControlPointScalerSlider.setMinimum(1);
        curveControlPointScalerSlider.setMaximum(10);
        curveControlPointScalerSlider.setValue(controlPointMoveScaler);
        SliderTicks.apply(curveControlPointScalerSlider, 3, 1);

        JTextField curveControlPointScalerTextField = new JTextField();
        curveControlPointScalerTextField.setText("x " + controlPointMoveScaler);
        curveControlPointScalerTextField.setEditable(false);
        curveControlPointScalerTextField.setHorizontalAlignment(SwingConstants.CENTER);

        curveControlPointScalerSlider.addChangeListener(e -> {
            JSlider source = (JSlider) e.getSource();
            if (source.getValueIsAdjusting()) {
                int newValue = curveControlPointScalerSlider.getValue();
                controlPointMoveScaler = Math.max(newValue, 1);
                curveControlPointScalerTextField.setText("x " + controlPointMoveScaler);
            }
        });



        scalerPanel.add(scalerIconLabel, "gap 0 10 0 0, span 1 2");
        scalerPanel.add(curveControlPointScalerLabel, "span 2 1, wrap, gap bottom 5, gap left 30");
        scalerPanel.add(curveControlPointScalerSlider);
        scalerPanel.add(curveControlPointScalerTextField, "center, wrap");

        add(scalerPanel, "center, grow");
    }
}
