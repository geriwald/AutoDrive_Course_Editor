package AutoDriveEditor.GUI.Help;

import AutoDriveEditor.GUI.View.ViewItem;
import AutoDriveEditor.GUI.View.ViewState;

import javax.swing.*;
import java.awt.*;

import static AutoDriveEditor.Locale.LocaleManager.getLocaleString;

/**
 * The small "?" toggle that shows the Help panel. Self-contained, so it can be added to any bar
 * with one line.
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
        button.setSelected(ViewState.isShown(ViewItem.HELP_PANEL));
        button.addActionListener(e -> ViewState.setShown(ViewItem.HELP_PANEL, button.isSelected()));
        ViewState.addListener(() -> button.setSelected(ViewState.isShown(ViewItem.HELP_PANEL)));
        return button;
    }
}
