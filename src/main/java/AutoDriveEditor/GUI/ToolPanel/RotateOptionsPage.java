package AutoDriveEditor.GUI.ToolPanel;

import AutoDriveEditor.GUI.ActionBar;
import AutoDriveEditor.XMLConfig.EditorXML;
import net.miginfocom.swing.MigLayout;

import javax.swing.*;

import static AutoDriveEditor.Locale.LocaleManager.getLocaleString;

/**
 * The Rotate tool's page, row Rotation: a Snap to angle toggle card (RotationSnapEnabled) next to
 * its step in degrees (RotationStep), both shared with the action bar.
 */
public class RotateOptionsPage extends JPanel {

    public RotateOptionsPage() {
        super(new MigLayout("wrap 1, insets 0", "[grow, fill]"));
        setOpaque(false);
        OptionCard[] card = new OptionCard[1];
        OptionCard snap = card[0] = new OptionCard(getLocaleString("toolpanel_rotate_snap"), CardGlyphs.SNAP, () -> {
            EditorXML.bRotationSnapEnabled = card[0].isSelected();
            ActionBar.refreshAllStates();
        }).describe("help_action_RotationSnapButton_what");
        JSpinner step = new JSpinner(new SpinnerNumberModel(Math.max(1, Math.min(90, EditorXML.rotationStep)), 1, 90, 1));
        ((JSpinner.DefaultEditor) step.getEditor()).getTextField().setColumns(3);
        ((JSpinner.DefaultEditor) step.getEditor()).getTextField().setFont(ToolPanel.textFont());
        step.addChangeListener(e -> {
            EditorXML.rotationStep = (Integer) step.getValue();
            ActionBar.refreshAllStates();
            MapRefresh.request();
        });
        JPanel content = new JPanel(new MigLayout("insets 0, gap 6 0", "[grow, fill]12[][]", "[center]"));
        content.setOpaque(false);
        content.add(snap);
        content.add(step);
        JLabel degrees = new JLabel("°");
        degrees.setFont(ToolPanel.textFont());
        content.add(degrees);
        add(new OptionRow("toolpanel_rotate_label", () -> EditorXML.bRotationSnapEnabled ? 1 : 0, content, snap));
    }
}
