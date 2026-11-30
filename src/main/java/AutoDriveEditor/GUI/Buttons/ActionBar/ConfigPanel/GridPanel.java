package AutoDriveEditor.GUI.Buttons.ActionBar.ConfigPanel;

import net.miginfocom.swing.MigLayout;

import javax.swing.*;
import java.awt.*;

import static AutoDriveEditor.AutoDriveEditor.getMapPanel;
import static AutoDriveEditor.Locale.LocaleManager.getLocaleString;
import static AutoDriveEditor.XMLConfig.EditorXML.bShowGrid;

/** The Grid dropdown: show the grid or not, and its one size in metres (display and snap). */
public class GridPanel extends JPanel {

    private static final float[] PRESETS = {1f, 2f, 5f, 10f};

    private final JCheckBox showGrid;
    private final JSpinner size;
    private boolean syncing;

    public GridPanel() {
        super(new MigLayout("insets 2 2 2 2, gap 6 6, wrap 2", "[][grow, fill]"));
        setOpaque(false);
        showGrid = new JCheckBox(getLocaleString("actionbar_options_grid_show"));
        showGrid.setOpaque(false);
        showGrid.addActionListener(e -> { if (!syncing) GridSize.setShowGrid(showGrid.isSelected()); repaintMap(); });
        add(showGrid, "span 2");

        add(new JLabel(getLocaleString("actionbar_options_grid_size")));
        size = new JSpinner(new SpinnerNumberModel(1.0, GridSize.MIN, GridSize.MAX, 0.5));
        JSpinner.NumberEditor editor = new JSpinner.NumberEditor(size, "0.0 m");
        // metres with a dot, like the rest of the editor, whatever the system language
        editor.getFormat().setDecimalFormatSymbols(java.text.DecimalFormatSymbols.getInstance(java.util.Locale.ROOT));
        size.setEditor(editor);
        size.addChangeListener(e -> { if (!syncing) GridSize.applySize(((Number) size.getValue()).floatValue()); repaintMap(); });
        add(size, "wmin 80");

        JPanel presets = new JPanel(new MigLayout("insets 0, gap 2"));
        presets.setOpaque(false);
        for (float preset : PRESETS) {
            JButton b = new JButton(String.format("%.0f m", preset));
            b.putClientProperty("JButton.buttonType", "toolBarButton");
            b.setMargin(new Insets(1, 4, 1, 4));
            b.setFocusable(false);
            b.addActionListener(e -> { GridSize.applySize(preset); repaintMap(); });
            presets.add(b);
        }
        add(presets, "span 2");

        GridSize.addListener(this::sync);
        sync();
    }

    private static void repaintMap() {
        if (getMapPanel() != null) getMapPanel().repaint();
    }

    private void sync() {
        syncing = true;
        showGrid.setSelected(bShowGrid);
        size.setValue((double) GridSize.clamp(GridSize.size()));
        syncing = false;
    }
}
