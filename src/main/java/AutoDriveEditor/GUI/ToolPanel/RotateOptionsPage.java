package AutoDriveEditor.GUI.ToolPanel;

import AutoDriveEditor.GUI.ActionBar;
import AutoDriveEditor.XMLConfig.EditorXML;
import net.miginfocom.swing.MigLayout;

import javax.swing.*;

import static AutoDriveEditor.Locale.LocaleManager.getLocaleString;

/** The Rotate tool's page: snap to angle (RotationSnapEnabled) and its step in degrees (RotationStep), shared with the action bar. */
public class RotateOptionsPage extends JPanel {

    public RotateOptionsPage() {
        super(new MigLayout("insets 0, gap 8 0"));
        setOpaque(false);
        JCheckBox snap = new JCheckBox(getLocaleString("toolpanel_rotate_snap"), EditorXML.bRotationSnapEnabled);
        snap.setOpaque(false);
        snap.setFocusable(false);
        JSpinner step = new JSpinner(new SpinnerNumberModel(Math.max(1, Math.min(90, EditorXML.rotationStep)), 1, 90, 1));
        snap.addActionListener(e -> {
            EditorXML.bRotationSnapEnabled = snap.isSelected();
            ActionBar.refreshAllStates();
            MapRefresh.request();
        });
        step.addChangeListener(e -> {
            EditorXML.rotationStep = (Integer) step.getValue();
            ActionBar.refreshAllStates();
            MapRefresh.request();
        });
        add(snap);
        add(step, "w 60!");
        add(new JLabel("°"));
    }
}
