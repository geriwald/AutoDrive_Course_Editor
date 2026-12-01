package AutoDriveEditor.GUI;

import AutoDriveEditor.GUI.Buttons.ActionBar.ChangePanel.*;
import AutoDriveEditor.GUI.Buttons.ActionBar.ConfigPanel.*;
import AutoDriveEditor.GUI.Buttons.BaseButton;
import AutoDriveEditor.GUI.Config.NodeSizeControls;
import AutoDriveEditor.GUI.View.ViewItem;
import AutoDriveEditor.GUI.View.ViewState;
import AutoDriveEditor.Managers.IconManager;
import com.formdev.flatlaf.extras.FlatSVGIcon;
import net.miginfocom.swing.MigLayout;

import javax.swing.*;
import java.awt.*;
import java.util.ArrayList;
import java.util.List;
import java.awt.event.ActionEvent;
import java.awt.event.ActionListener;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;

import static AutoDriveEditor.AutoDriveEditor.*;
import static AutoDriveEditor.GUI.TextPanel.textPanel;
import static AutoDriveEditor.Locale.LocaleManager.getLocaleString;
import static AutoDriveEditor.XMLConfig.EditorXML.*;

public class ActionBar extends JPanel {

    private final JPanel historyPanel;
    private final JPanel clipPanel;
    private final List<BaseButton> barButtons = new ArrayList<>();
    private JToggleButton labelsToggle;
    private static ActionBar instance;

    public ActionBar() {
        setLayout(new BorderLayout());
        setBorder(BorderFactory.createEmptyBorder());

        // create the action panel to hold the menu popup, undo/redo, copy/paste buttons
        JPanel actionPanel = new JPanel(new MigLayout("gap 0, hidemode 3"));
        actionPanel.setBorder(BorderFactory.createEmptyBorder());
        add(actionPanel, BorderLayout.WEST);

        //
        // Undo/Redo Panel
        //

        // create the undo/redo JPanel
        historyPanel = new JPanel(new MigLayout("insets 0 6 0 0, gap 1"));
        historyPanel.setBorder(BorderFactory.createEmptyBorder());
        // add the undo/redo buttons
        addBarButton(new UndoButton(historyPanel));
        addBarButton(new RedoButton(historyPanel));
        historyPanel.add(new JLabel(IconManager.getSVGIcon(IconManager.VERTICAL_SEPERATOR_ICON)), "gap 5");

        actionPanel.add(historyPanel);
        if (!bUndoRedoVisible) historyPanel.setVisible(false);

        //
        // Cut/Copy/Paste Panel
        //

        // create the cut/copy/paste JPanel
        clipPanel = new JPanel(new MigLayout("insets 0 6 0 0, gap 1"));
        clipPanel.setBorder(BorderFactory.createEmptyBorder());
        // add the cut/copy/paste buttons
        addBarButton(new CutButton(clipPanel));
        addBarButton(new CopyButton(clipPanel));
        addBarButton(new PasteButton(clipPanel));
        clipPanel.add(new JLabel(IconManager.getSVGIcon(IconManager.VERTICAL_SEPERATOR_ICON)), "gap 5");

        actionPanel.add(clipPanel);
        if (!bCopyPasteVisible) clipPanel.setVisible(false);

        //
        // Config Panel
        //

        // create the config JPanel
        JPanel configPanel = new JPanel(new MigLayout("insets 4 4 4 4, gap 1"));
        configPanel.setBorder(BorderFactory.createEmptyBorder());

        // add buttons to the config panel
        addBarButton(new MapInfoButton(configPanel));
        configPanel.add(new JLabel(IconManager.getSVGIcon(IconManager.VERTICAL_SEPERATOR_ICON)));
        addBarButton(new AutosaveButton(configPanel));
        configPanel.add(new JLabel(IconManager.getSVGIcon(IconManager.VERTICAL_SEPERATOR_ICON)));
        addBarButton(new SelectHiddenButton(configPanel));
        // the three snapping toggles side by side: Grid, Rotate, Nodes
        configPanel.add(new JLabel(IconManager.getSVGIcon(IconManager.VERTICAL_SEPERATOR_ICON)));
        addBarButton(new GridSnapButton(configPanel));
        addBarButton(new RotationSnapButton(configPanel));
        addBarButton(new NodeSnapButton(configPanel));
        // what the map colours: nodes by type or speed, links by direction, priority or speed
        configPanel.add(new JLabel(IconManager.getSVGIcon(IconManager.VERTICAL_SEPERATOR_ICON)));
        addBarButton(new MapColoursButton(configPanel));
        // Aa: labels on the action bar and on the toolbar rows, in its own group before Settings
        configPanel.add(new JLabel(IconManager.getSVGIcon(IconManager.VERTICAL_SEPERATOR_ICON)));
        labelsToggle = new JToggleButton("Aa", bToolbarLabels);
        labelsToggle.setToolTipText(getLocaleString("toolbar_labels_tooltip"));
        labelsToggle.setFocusable(false);
        labelsToggle.addActionListener(e -> Toolbar.setLabels(labelsToggle.isSelected()));
        configPanel.add(labelsToggle);
        configPanel.add(new JLabel(IconManager.getSVGIcon(IconManager.VERTICAL_SEPERATOR_ICON)));
        addBarButton(new ConfigButton(configPanel));

        // the View menu shows and hides the bars and the text panel
        ViewState.setApplier(ViewItem.TEXT_PANEL, shown -> {
            textPanel.setVisible(shown);
            editorSplitPane.resetToPreferredSizes();
            getMapPanel().repaint();
        });
        ViewState.setApplier(ViewItem.UNDO_REDO, shown -> {
            historyPanel.setVisible(shown);
            revalidate();
            repaint();
        });
        ViewState.setApplier(ViewItem.COPY_PASTE, shown -> {
            clipPanel.setVisible(shown);
            revalidate();
            repaint();
        });

        // hiding the Action Bar keeps its shortcuts: they are registered on the map panel
        ViewState.setApplier(ViewItem.ACTION_BAR, shown -> {
            setVisible(shown);
            if (getParent() != null) getParent().revalidate();
        });
        setVisible(bActionBarVisible);
        // the node size lives in Settings now; its shortcuts stay
        NodeSizeControls.registerShortcuts();
        instance = this;
        setLabelsShown(bToolbarLabels);

        add(configPanel, BorderLayout.EAST);
    }

    private void addBarButton(BaseButton button) {
        buttonManager.addButton(button);
        barButtons.add(button);
    }

    /** Shows or hides the short labels under the action bar icons; the toolbar's "Aa" toggle drives it. */
    /** The Action Bar buttons, for the tests. */
    static List<BaseButton> barButtons() { return instance.barButtons; }

    /** Every bar button shows its setting again, after a setting changed elsewhere (the Tool panel). */
    public static void refreshAllStates() {
        if (instance != null) for (BaseButton b : instance.barButtons) b.refreshState();
    }

    static JToggleButton labelsToggle() { return instance.labelsToggle; }

    public static void setLabelsShown(boolean shown) {
        if (instance == null) return;
        for (BaseButton button : instance.barButtons) button.showBarLabel(shown);
        // the Aa toggle shows text instead of an icon
        BaseButton.showBarLabel(instance.labelsToggle, "Aa");
        instance.labelsToggle.setSelected(shown);
        String current = getLocaleString(shown ? "actionbar_tooltip_common_on" : "actionbar_tooltip_common_off");
        String next = getLocaleString(shown ? "actionbar_tooltip_common_off" : "actionbar_tooltip_common_on").toLowerCase();
        instance.labelsToggle.setToolTipText(getLocaleString("actionbar_labels_status_tooltip").replace("{current}", current).replace("{next}", next));
        instance.revalidate();
        instance.repaint();
    }
}
