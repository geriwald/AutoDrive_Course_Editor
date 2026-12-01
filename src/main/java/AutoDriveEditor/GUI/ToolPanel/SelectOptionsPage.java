package AutoDriveEditor.GUI.ToolPanel;

import AutoDriveEditor.Managers.MultiSelectManager;
import AutoDriveEditor.XMLConfig.EditorXML;
import net.miginfocom.swing.MigLayout;

import javax.swing.*;

import static AutoDriveEditor.Locale.LocaleManager.getLocaleString;

/** The Select tool's page: the selection shape cards (key UseRectangularSelection) and the number of selected nodes. */
public class SelectOptionsPage extends JPanel {

    private final JLabel count = new JLabel();

    public SelectOptionsPage(Runnable shapeChanged) {
        super(new MigLayout("wrap 1, insets 0, gap 0 6", "[grow, fill]"));
        setOpaque(false);
        add(new OptionRow("toolpanel_selection_shape", () -> MultiSelectManager.useRectangularSelection ? 0 : 1,
                new OptionCard(getLocaleString("toolbar_nodes_select_rectangular"), CardGlyphs.RECTANGLE,
                        () -> setRectangle(true, shapeChanged)).describe("help_option_selection_rectangular_what"),
                new OptionCard(getLocaleString("toolbar_nodes_select_freeform"), CardGlyphs.FREEFORM,
                        () -> setRectangle(false, shapeChanged)).describe("help_option_selection_freeform_what")));
        count.setForeground(UIManager.getColor("Label.disabledForeground"));
        count.setFont(ToolPanel.textFont());
        add(count, "gapleft " + (OptionRow.labelWidth() + 6));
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
