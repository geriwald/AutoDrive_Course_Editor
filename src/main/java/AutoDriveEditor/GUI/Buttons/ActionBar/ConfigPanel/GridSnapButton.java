package AutoDriveEditor.GUI.Buttons.ActionBar.ConfigPanel;

import AutoDriveEditor.Classes.KeyBinds.Shortcut;
import AutoDriveEditor.Classes.UI_Components.ScaleAnimIcon;
import AutoDriveEditor.Classes.UI_Components.DropdownToggleButton;
import AutoDriveEditor.Classes.UI_Components.PopoutJPanel;
import AutoDriveEditor.Managers.PopupManager;
import AutoDriveEditor.GUI.Buttons.OptionsBaseButton;

import javax.swing.*;
import java.awt.event.ActionEvent;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;

import static AutoDriveEditor.AutoDriveEditor.getMapPanel;
import static AutoDriveEditor.Locale.LocaleManager.getLocaleString;
import static AutoDriveEditor.Managers.IconManager.*;
import static AutoDriveEditor.Managers.ShortcutManager.ShortcutID.TOGGLE_GRID_SNAPPING_SHORTCUT;
import static AutoDriveEditor.Managers.ShortcutManager.ShortcutID.TOGGLE_SHOW_GRID_SHORTCUT;
import static AutoDriveEditor.XMLConfig.EditorXML.bShowGrid;
import static AutoDriveEditor.Managers.ShortcutManager.ShortcutID.TOGGLE_SUBDIVISION_SNAPPING_SHORTCUT;
import static AutoDriveEditor.Managers.ShortcutManager.getUserShortcutByID;
import static AutoDriveEditor.Managers.ShortcutManager.registerShortcut;
import static AutoDriveEditor.XMLConfig.EditorXML.bGridSnapEnabled;
import static AutoDriveEditor.XMLConfig.EditorXML.bGridSnapSubs;
import static javax.swing.JLayeredPane.POPUP_LAYER;

public class GridSnapButton extends OptionsBaseButton {

    @Override
    public String getButtonID() { return "GridSnapSelectButton"; }

    @Override
    public String getButtonAction() { return "ActionBarButton"; }

    @Override
    public String getButtonPanel() { return "ActionBar"; }

    private ScaleAnimIcon gridIcon, subIcon;
    private PopoutJPanel snapPopoutJPanel;

    public GridSnapButton(JPanel panel) {

        gridIcon = createToggleScalingAnimatedIcon(GRID_SNAP_OFF_ICON, GRID_SNAP_ON_ICON, bGridSnapEnabled, 20, 20, 1.0f, 0.25f, 100);
        subIcon = createToggleScalingAnimatedIcon(SUB_SNAP_OFF_ICON, SUB_SNAP_ON_ICON, bGridSnapEnabled, 20, 20, 1.0f, 0.25f, 100);

        // a dropdown like Rotate's: the arrow opens the grid settings (show grid, size)
        button = createAnimDropdownToggleButton(bGridSnapSubs ? subIcon : gridIcon, panel, null, null, bGridSnapEnabled, false, null);
        snapPopoutJPanel = PopupManager.makePopupPanel(button, ""); // no title: the first line says what it switches
        snapPopoutJPanel.add(createToggleMirror("actionbar_options_grid_snap_toggle"), "span, wrap");
        snapPopoutJPanel.add(new GridPanel(), "span, growx");
        getMapPanel().add(snapPopoutJPanel, POPUP_LAYER);
        ((DropdownToggleButton) button).addDropdownButtonListener(event -> {
            if (snapPopoutJPanel.isVisible()) {
                PopupManager.hidePopupPanel(button);
            } else {
                PopupManager.showPopupPanel(button);
            }
        });

        // whatever switched the button (click, key, mirror), the setting follows its state
        button.addItemListener(e -> {
            bGridSnapEnabled = button.isSelected();
            updateTooltip();
        });
        button.addMouseListener(new MouseAdapter() {
            @Override
            public void mouseReleased(MouseEvent e) {
                if (button.isEnabled()) {
                    if (SwingUtilities.isRightMouseButton(e)) {
                        bGridSnapSubs = !bGridSnapSubs;
                        swapIcon();
                    }
                }
                forceShowToolTip(button);
                updateTooltip();
            }
        });

        Shortcut gridSnapShortcut = getUserShortcutByID(TOGGLE_GRID_SNAPPING_SHORTCUT);
        if (gridSnapShortcut != null) {
            Action gridSnapAction = new AbstractAction() {
                @Override
                public void actionPerformed(ActionEvent e) {
                    if (button.isEnabled()) {
                        bGridSnapEnabled = !button.isSelected();
                        button.setSelected(bGridSnapEnabled);
                        if (button.getIcon() instanceof ScaleAnimIcon) {
                            ((ScaleAnimIcon)button.getIcon()).setSelected(bGridSnapEnabled);
                            ((ScaleAnimIcon) button.getIcon()).startAnimation(button);
                        }
                        updateTooltip();
                    }
                }
            };
            registerShortcut(this, gridSnapShortcut, gridSnapAction, getMapPanel());
        }

        // the show grid shortcut, once owned by the removed Show grid button
        Shortcut showGridShortcut = getUserShortcutByID(TOGGLE_SHOW_GRID_SHORTCUT);
        if (showGridShortcut != null) {
            Action showGridAction = new AbstractAction() {
                @Override
                public void actionPerformed(ActionEvent e) {
                    if (button.isEnabled()) {
                        GridSize.setShowGrid(!bShowGrid);
                        getMapPanel().repaint();
                    }
                }
            };
            registerShortcut(this, showGridShortcut, showGridAction, getMapPanel());
        }

        Shortcut subSnapShortcut = getUserShortcutByID(TOGGLE_SUBDIVISION_SNAPPING_SHORTCUT);
        if (subSnapShortcut != null) {
            Action subSnapAction = new AbstractAction() {
                @Override
                public void actionPerformed(ActionEvent e) {
                    if (button.isEnabled()) {
                        bGridSnapSubs = !bGridSnapSubs;
                        swapIcon();
                        updateTooltip();
                    }
                }
            };
            registerShortcut(this, subSnapShortcut, subSnapAction, getMapPanel());
        }

    }

    // the grid or the subdivision icon, in the button's on/off state
    private void swapIcon() {
        ScaleAnimIcon icon = bGridSnapSubs ? subIcon : gridIcon;
        icon.setSelected(button.isSelected());
        button.setIcon(icon);
        button.repaint();
    }

    @Override
    public Boolean modelState() { return bGridSnapEnabled; }

    @Override
    public void setModelState(boolean on) { bGridSnapEnabled = on; }

    @Override
    public String buildToolTip() {
        String snapCurrent = bGridSnapEnabled ? getLocaleString("actionbar_tooltip_common_on") : getLocaleString("actionbar_tooltip_common_off");
        String snapNext = bGridSnapEnabled ? getLocaleString("actionbar_tooltip_common_off").toLowerCase() : getLocaleString("actionbar_tooltip_common_on").toLowerCase();
        String modeCurrent = bGridSnapSubs ? getLocaleString("snapping_tooltip_status_snap_sub") : getLocaleString("snapping_tooltip_status_snap_grid");
        String nodeNext = bGridSnapSubs ? getLocaleString("snapping_tooltip_status_snap_grid") : getLocaleString("snapping_tooltip_status_snap_sub");

        String statusLine = getLocaleString("actionbar_options_grid_snap_status_tooltip").replace("{current}", snapCurrent).replace("{next}", snapNext);
        String changeLine = getLocaleString("actionbar_options_sub_snap_status_tooltip").replace("{current}", modeCurrent).replace("{next}", nodeNext);

        return String.format("<html>%s<hr>%s</html>", statusLine, changeLine);
    }
}
