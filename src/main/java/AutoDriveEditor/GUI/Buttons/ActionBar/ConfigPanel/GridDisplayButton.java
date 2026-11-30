package AutoDriveEditor.GUI.Buttons.ActionBar.ConfigPanel;

import AutoDriveEditor.Classes.KeyBinds.Shortcut;
import AutoDriveEditor.Classes.UI_Components.DropdownToggleButton;
import AutoDriveEditor.Classes.UI_Components.PopoutJPanel;
import AutoDriveEditor.Classes.UI_Components.ScaleAnimIcon;
import AutoDriveEditor.GUI.Buttons.OptionsBaseButton;
import AutoDriveEditor.Managers.PopupManager;

import javax.swing.*;
import java.awt.*;
import java.awt.event.ActionEvent;

import static AutoDriveEditor.AutoDriveEditor.getMapPanel;
import static AutoDriveEditor.GUI.MapPanel.*;
import static AutoDriveEditor.Locale.LocaleManager.getLocaleString;
import static AutoDriveEditor.Managers.IconManager.*;
import static AutoDriveEditor.Managers.ShortcutManager.ShortcutID.TOGGLE_SHOW_GRID_SHORTCUT;
import static AutoDriveEditor.Managers.ShortcutManager.getUserShortcutByID;
import static AutoDriveEditor.Managers.ShortcutManager.registerShortcut;
import static AutoDriveEditor.XMLConfig.EditorXML.*;

public class GridDisplayButton extends OptionsBaseButton {

    private PopoutJPanel popoutJPanel;

    @Override
    public String getButtonID() { return "DisplayGridButton"; }

    @Override
    public String getButtonAction() { return "ActionBarButton"; }

    @Override
    public String getButtonPanel() { return "ActionBar"; }

    @Override
    public void actionPerformed(ActionEvent e) {
        super.actionPerformed(e);
        bShowGrid = !bShowGrid;
        setCurrentTooltip();
        getMapPanel().repaint();
        forceShowToolTip(button);
    }

    public GridDisplayButton(JPanel panel) {
        ScaleAnimIcon animConConnectIcon = createToggleScalingAnimatedIcon(GRID_OFF_ICON, GRID_ON_ICON, bShowGrid, 20, 20, 1.0f, .25f, 200);
        button = createAnimDropdownToggleButton(animConConnectIcon, panel, null, null, bShowGrid, false, this);
        setCurrentTooltip();
        createPopoutPanel();

        Shortcut showGridShortcut = getUserShortcutByID(TOGGLE_SHOW_GRID_SHORTCUT);
        if (showGridShortcut != null) {
            Action showGridAction = new AbstractAction() {
                @Override
                public void actionPerformed(ActionEvent e) {
                    if (button.isEnabled()) {
                        bShowGrid = !bShowGrid;
                        button.setSelected(bShowGrid);
                        if (button.getIcon() instanceof ScaleAnimIcon) {
                            ((ScaleAnimIcon)button.getIcon()).setSelected(bShowGrid);
                            ((ScaleAnimIcon) button.getIcon()).startAnimation(button);
                        }
                        getMapPanel().repaint();
                        updateTooltip();
                    }
                }
            };
            registerShortcut(this, showGridShortcut, showGridAction, getMapPanel());
        }

        ((DropdownToggleButton) button).addDropdownButtonListener(event -> {
                if (popoutJPanel.isVisible()) {
                    PopupManager.hidePopupPanel(button);
                } else {
                    PopupManager.showPopupPanel(button);
                }

        });
    }

    private void createPopoutPanel() {
        popoutJPanel = PopupManager.makePopupPanel(button, "actionbar_options_grid_popup_tooltip");
        popoutJPanel.add(new GridSizePanel(popoutJPanel.getBackgroundColor()), "span, center");
        getMapPanel().add(popoutJPanel, POPUP_LAYER);
    }

    /** Called when a map's grid settings are loaded: the grid dropdowns show them. */
    public static void updateGridPanelSettings(GRID_TYPE type, float x, float y, int s) {
        GridSize.fireChanged();
    }

    private void setCurrentTooltip() {
        String initTooltip = buildToolTip();
        button.setToolTipText(initTooltip);
        button.getAccessibleContext().setAccessibleDescription(initTooltip);
    }

    @Override
    public String buildToolTip() {
        String connectCurrent = bShowGrid ? getLocaleString("actionbar_tooltip_common_on") : getLocaleString("actionbar_tooltip_common_off");
        return getLocaleString("actionbar_options_grid_status_tooltip").replace("{current}", connectCurrent);
    }
}