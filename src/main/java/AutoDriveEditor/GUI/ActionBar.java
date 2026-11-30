package AutoDriveEditor.GUI;

import AutoDriveEditor.GUI.Buttons.ActionBar.ChangePanel.*;
import AutoDriveEditor.GUI.Buttons.ActionBar.ConfigPanel.*;
import AutoDriveEditor.GUI.Buttons.BaseButton;
import AutoDriveEditor.GUI.Help.ControlsToggle;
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
    private JToggleButton helpToggle;
    private JToggleButton labelsToggle;
    private JLabel snapCaption;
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
        addBarButton(new GridDisplayButton(configPanel));
        addBarButton(new NodeSizeUpButton(configPanel));
        addBarButton(new NodeSizeDownButton(configPanel));
        addBarButton(new ContinuousConnectButton(configPanel));
        // the three snapping toggles side by side, under a "Snap" caption when labelled,
        // so their short labels (Grid, Rotate, Nodes) read unambiguously
        configPanel.add(new JLabel(IconManager.getSVGIcon(IconManager.VERTICAL_SEPERATOR_ICON)));
        snapCaption = new JLabel(getLocaleString("actionbar_group_snap"));
        snapCaption.putClientProperty("FlatLaf.style", "font: -2");
        snapCaption.setForeground(UIManager.getColor("Label.disabledForeground"));
        configPanel.add(snapCaption, "gapright 2, hidemode 3");
        addBarButton(new GridSnapButton(configPanel));
        addBarButton(new RotationSnapButton(configPanel));
        addBarButton(new NodeSnapButton(configPanel));
        configPanel.add(new JLabel(IconManager.getSVGIcon(IconManager.VERTICAL_SEPERATOR_ICON)));
        addBarButton(new ConfigButton(configPanel));
        // Aa: labels on the action bar and on the toolbar rows
        labelsToggle = new JToggleButton("Aa", bToolbarLabels);
        labelsToggle.setToolTipText(getLocaleString("toolbar_labels_tooltip"));
        labelsToggle.setFocusable(false);
        labelsToggle.addActionListener(e -> Toolbar.setLabels(labelsToggle.isSelected()));
        configPanel.add(labelsToggle);
        helpToggle = ControlsToggle.create();
        configPanel.add(helpToggle);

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
        instance = this;
        setLabelsShown(bToolbarLabels);

        add(configPanel, BorderLayout.EAST);
    }

    private void addBarButton(BaseButton button) {
        buttonManager.addButton(button);
        barButtons.add(button);
    }

    /** Shows or hides the short labels under the action bar icons; the toolbar's "Aa" toggle drives it. */
    public static void setLabelsShown(boolean shown) {
        if (instance == null) return;
        for (BaseButton button : instance.barButtons) button.showBarLabel(shown);
        // the help and Aa toggles show text instead of an icon
        BaseButton.showBarLabel(instance.helpToggle, shown ? "? " + getLocaleString("actionbar_label_HelpToggle") : "?");
        BaseButton.showBarLabel(instance.labelsToggle, "Aa");
        instance.snapCaption.setVisible(shown);
        instance.labelsToggle.setSelected(shown);
        instance.revalidate();
        instance.repaint();
    }
}
