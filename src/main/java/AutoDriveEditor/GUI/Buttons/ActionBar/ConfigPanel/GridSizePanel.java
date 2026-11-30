package AutoDriveEditor.GUI.Buttons.ActionBar.ConfigPanel;

import AutoDriveEditor.Classes.UI_Components.PropertyChangeNumberFilter;
import AutoDriveEditor.XMLConfig.EditorXML.GRID_TYPE;
import com.formdev.flatlaf.extras.components.FlatRadioButton;
import com.formdev.flatlaf.ui.FlatLineBorder;
import net.miginfocom.swing.MigLayout;

import javax.swing.*;
import javax.swing.border.TitledBorder;
import javax.swing.text.PlainDocument;
import java.awt.*;
import java.util.EnumMap;
import java.util.Map;

import static AutoDriveEditor.Classes.Util_Classes.LoggerUtils.LOG;
import static AutoDriveEditor.AutoDriveEditor.getMapPanel;
import static AutoDriveEditor.GUI.MapPanel.mapScale;
import static AutoDriveEditor.Locale.LocaleManager.getLocaleString;
import static AutoDriveEditor.Managers.IconManager.*;
import static AutoDriveEditor.XMLConfig.EditorXML.GRID_TYPE.GRID_CUSTOM;

/**
 * The grid size chooser: presets, or custom X, Y and subdivisions. Each grid dropdown (Show grid,
 * Grid snap) has one; they all edit the same {@link GridSize} and stay in step.
 */
public class GridSizePanel extends JPanel {

    private final Map<GRID_TYPE, JRadioButton> presets = new EnumMap<>(GRID_TYPE.class);
    private final JTextField cordX, cordY, cordS;
    private final JButton applyCustomButton;
    private boolean syncing;

    public GridSizePanel(Color background) {
        super(new MigLayout("insets 0, gap 0, wrap 1", "[center]"));
        setOpaque(false);
        JPanel defaultPanel = new JPanel(new MigLayout("insets 5, gap 0"));
        defaultPanel.setOpaque(false);
        ButtonGroup group = new ButtonGroup();
        addRadioButton(defaultPanel, group, "actionbar_options_grid_default_1x1_button_tooltip", GRID_TYPE.GRID_1x1);
        addRadioButton(defaultPanel, group, "actionbar_options_grid_default_2x2_button_tooltip", GRID_TYPE.GRID_2x2);
        addRadioButton(defaultPanel, group, "actionbar_options_grid_default_4x4_button_tooltip", GRID_TYPE.GRID_4x4);
        addRadioButton(defaultPanel, group, "actionbar_options_grid_default_custom_button_tooltip", GRID_CUSTOM);
        add(defaultPanel);

        JPanel customPanel = new JPanel(new MigLayout("insets 5, gap 5"));
        customPanel.setBorder(new TitledBorder(new FlatLineBorder(new Insets(0, 0, 0, 0), UIManager.getColor("Component.borderColor"), 2, 12), "Custom", TitledBorder.CENTER, TitledBorder.TOP));
        customPanel.setBackground(background);
        cordX = createTextField(TEXT_X_ICON, 1, 2048 * Math.max(1, mapScale), "actionbar_options_grid_panel_text_x_tooltip");
        customPanel.add(cordX, "wrap");
        cordY = createTextField(TEXT_Y_ICON, 1, 2048 * Math.max(1, mapScale), "actionbar_options_grid_panel_text_y_tooltip");
        customPanel.add(cordY, "wrap");
        cordS = createTextField(TEXT_S_ICON, 1, 32, "actionbar_options_grid_panel_text_s_tooltip");
        customPanel.add(cordS, "wrap");
        applyCustomButton = new JButton(getLocaleString("actionbar_options_grid_default_custom_apply"));
        applyCustomButton.addActionListener(e -> {
            LOG.info("Applying Custom Grid Values ( X: {} , Y: {} , S: {} )", cordX.getText(), cordY.getText(), cordS.getText());
            GridSize.apply(GridSize.custom(cordX.getText(), cordY.getText(), cordS.getText()));
            if (getMapPanel() != null) getMapPanel().repaint();
        });
        customPanel.add(applyCustomButton, "center");
        add(customPanel);

        GridSize.addListener(this::sync);
        sync();
    }

    private void addRadioButton(JPanel panel, ButtonGroup group, String key, GRID_TYPE type) {
        FlatRadioButton radioButton = new FlatRadioButton();
        radioButton.setText(getLocaleString(key));
        radioButton.setToolTipText(getLocaleString(key));
        radioButton.addItemListener(e -> {
            if (syncing || !radioButton.isSelected()) return;
            if (type != GRID_CUSTOM) {
                GridSize.apply(GridSize.preset(type));
            } else {
                setCustomEnabled(true);
            }
            if (getMapPanel() != null) getMapPanel().repaint();
        });
        group.add(radioButton);
        presets.put(type, radioButton);
        panel.add(radioButton, "wrap");
    }

    /** Shows the current grid size. */
    private void sync() {
        syncing = true;
        GridSize.Value v = GridSize.current();
        JRadioButton selected = presets.get(v.type);
        if (selected != null) selected.setSelected(true);
        cordX.setText(String.valueOf(v.x));
        cordY.setText(String.valueOf(v.y));
        cordS.setText(String.valueOf(v.subdivisions));
        setCustomEnabled(v.type == GRID_CUSTOM);
        syncing = false;
    }

    private void setCustomEnabled(boolean enabled) {
        cordX.setEnabled(enabled);
        cordY.setEnabled(enabled);
        cordS.setEnabled(enabled);
        applyCustomButton.setEnabled(enabled);
    }

    private JTextField createTextField(String iconKey, int min, int max, String tooltip) {
        JTextField textField = new JTextField();
        textField.putClientProperty("JTextField.leadingIcon", getSVGIcon(iconKey));
        PropertyChangeNumberFilter filter = new PropertyChangeNumberFilter(min, max, true, 2, false);
        filter.addPropertyChangeListener(evt -> handleTextFieldError(evt, textField));
        ((PlainDocument) textField.getDocument()).setDocumentFilter(filter);
        textField.setToolTipText(getLocaleString(tooltip));
        return textField;
    }

    private void handleTextFieldError(java.beans.PropertyChangeEvent evt, JTextField textField) {
        String errorText = (String) evt.getNewValue();
        if (!errorText.isEmpty()) {
            textField.putClientProperty("JComponent.outline", "error");
            Timer timer = new Timer(1000, e -> {
                textField.putClientProperty("JComponent.outline", "none");
                ((Timer) e.getSource()).stop();
            });
            timer.setRepeats(false);
            timer.start();
        } else {
            textField.putClientProperty("JComponent.outline", "none");
        }
    }
}
