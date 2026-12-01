package AutoDriveEditor.GUI.ToolPanel;

import AutoDriveEditor.Managers.MultiSelectManager;
import AutoDriveEditor.XMLConfig.EditorXML;
import net.miginfocom.swing.MigLayout;

import javax.swing.*;

import static AutoDriveEditor.Locale.LocaleManager.getLocaleString;

/** The Select tool's page: the selection shape (key UseRectangularSelection) and the number of selected nodes. */
public class SelectOptionsPage extends JPanel {

    private final JRadioButton rectangle = new JRadioButton(getLocaleString("toolbar_nodes_select_rectangular"));
    private final JRadioButton freeform = new JRadioButton(getLocaleString("toolbar_nodes_select_freeform"));
    private final JLabel count = new JLabel();

    public SelectOptionsPage(Runnable shapeChanged) {
        super(new MigLayout("wrap 1, insets 0, gap 0 6"));
        setOpaque(false);
        JPanel shape = new JPanel(new MigLayout("insets 0, gap 8 0"));
        shape.setOpaque(false);
        shape.add(new JLabel(getLocaleString("toolpanel_selection_shape")));
        ButtonGroup group = new ButtonGroup();
        for (JRadioButton b : new JRadioButton[]{rectangle, freeform}) {
            b.setOpaque(false);
            b.setFocusable(false);
            group.add(b);
            shape.add(b);
        }
        rectangle.addActionListener(e -> setRectangle(true, shapeChanged));
        freeform.addActionListener(e -> setRectangle(false, shapeChanged));
        (MultiSelectManager.useRectangularSelection ? rectangle : freeform).setSelected(true);
        add(shape);
        add(count);
        putClientProperty("selectionCount", count);
        MultiSelectManager.onSelectionChanged(this::showCount);
        showCount();
    }

    private static void setRectangle(boolean on, Runnable shapeChanged) {
        MultiSelectManager.setUseRectangularSelection(on);
        EditorXML.bUseRectangularSelection = on;
        MapRefresh.request();
        shapeChanged.run();
    }

    private void showCount() {
        int n = MultiSelectManager.multiSelectList.size();
        count.setText(getLocaleString(n == 1 ? "toolpanel_selected_one" : "toolpanel_selected_many").replace("{n}", String.valueOf(n)));
    }
}
