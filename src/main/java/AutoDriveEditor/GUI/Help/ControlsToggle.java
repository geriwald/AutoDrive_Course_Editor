package AutoDriveEditor.GUI.Help;

import AutoDriveEditor.GUI.TextPanel;

import javax.swing.*;
import java.awt.*;

import static AutoDriveEditor.Locale.LocaleManager.getLocaleString;

/**
 * The small "?" toggle that shows the text panel (tool help, controls and legend).
 * Self-contained, so it can be added to any bar with one line.
 */
public final class ControlsToggle {

    private ControlsToggle() {}

    public static JToggleButton create() {
        JToggleButton button = new JToggleButton("?");
        button.setToolTipText(getLocaleString("help_panel_tooltip"));
        button.putClientProperty("JButton.buttonType", "toolBarButton");
        button.putClientProperty("FlatLaf.style", "font: bold");
        // FlatLaf ignores a margin set in the style property
        button.setMargin(new Insets(1, 7, 1, 7));
        button.setFocusable(false);
        button.setSelected(TextPanel.isPanelVisible());
        button.addActionListener(e -> TextPanel.setPanelVisible(button.isSelected()));
        TextPanel.addStateListener(() -> button.setSelected(TextPanel.isPanelVisible()));
        return button;
    }
}
