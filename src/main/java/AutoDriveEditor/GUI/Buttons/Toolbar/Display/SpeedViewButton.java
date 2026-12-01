package AutoDriveEditor.GUI.Buttons.Toolbar.Display;

import AutoDriveEditor.Classes.UI_Components.ScaleAnimIcon;
import AutoDriveEditor.GUI.Buttons.OptionsBaseButton;
import AutoDriveEditor.GUI.View.ViewItem;
import AutoDriveEditor.GUI.View.ViewState;
import AutoDriveEditor.Managers.ShortcutManager;

import javax.swing.*;
import java.awt.event.ActionEvent;

import static AutoDriveEditor.Managers.IconManager.*;
import static AutoDriveEditor.XMLConfig.EditorXML.bSpeedView;

/** The Display group's on/off switch for the speed view, the same switch as View › Speed View; not a tool. */
public class SpeedViewButton extends OptionsBaseButton {

    public SpeedViewButton(JPanel panel) {
        ScaleAnimIcon icon = createScaleAnimIcon(BUTTON_SPEED_VIEW_ICON, bSpeedView);
        button = createAnimToggleButton(icon, panel, null, null, bSpeedView, false, this);
        // the menu and the keybind change it too: the button follows
        ViewState.addListener(this::refreshState);
    }

    @Override
    public String getButtonID() { return "SpeedViewButton"; }

    @Override
    public String getButtonPanel() { return "Display"; }

    @Override
    public void actionPerformed(ActionEvent e) {
        ViewState.setShown(ViewItem.SPEED_VIEW, button.isSelected());
    }

    @Override
    public Boolean modelState() { return bSpeedView; }

    @Override
    public void setModelState(boolean on) { ViewState.setShown(ViewItem.SPEED_VIEW, on); }

    @Override
    protected ShortcutManager.ShortcutID toolTipShortcut() { return ShortcutManager.ShortcutID.SPEED_VIEW_SHORTCUT; }
}
