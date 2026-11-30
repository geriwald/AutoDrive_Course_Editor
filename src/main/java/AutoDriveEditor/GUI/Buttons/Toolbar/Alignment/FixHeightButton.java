package AutoDriveEditor.GUI.Buttons.Toolbar.Alignment;

import AutoDriveEditor.Classes.KeyBinds.Shortcut;
import AutoDriveEditor.Classes.UI_Components.ScaleAnimIcon;
import AutoDriveEditor.GUI.Buttons.BaseButton;
import AutoDriveEditor.GUI.MapPanel;
import AutoDriveEditor.Managers.MultiSelectManager;

import javax.swing.*;
import java.awt.event.ActionEvent;
import java.util.ArrayList;
import java.util.List;

import static AutoDriveEditor.AutoDriveEditor.changeManager;
import static AutoDriveEditor.AutoDriveEditor.getMapPanel;
import static AutoDriveEditor.GUI.MapImage.heightMapImage;
import static AutoDriveEditor.GUI.MapPanel.isStale;
import static AutoDriveEditor.GUI.MapPanel.setStale;
import static AutoDriveEditor.Locale.LocaleManager.getLocaleString;
import static AutoDriveEditor.Managers.IconManager.*;
import static AutoDriveEditor.Managers.MultiSelectManager.multiSelectList;
import static AutoDriveEditor.Managers.ShortcutManager.ShortcutID.FIX_HEIGHT_SHORTCUT;
import static AutoDriveEditor.Managers.ShortcutManager.getUserShortcutByID;
import static AutoDriveEditor.Managers.ShortcutManager.registerShortcut;
import static AutoDriveEditor.XMLConfig.AutoSave.resumeAutoSaving;
import static AutoDriveEditor.XMLConfig.AutoSave.suspendAutoSaving;

/**
 * One-shot action: puts the selected nodes on the terrain, each at the heightmap's
 * height under it, as one undo step. Greyed without a selection or without a heightmap.
 */
public class FixHeightButton extends BaseButton {

    private boolean allowed = false;

    public FixHeightButton(JPanel panel) {
        ScaleAnimIcon animIcon = createScaleAnimIcon(BUTTON_FIX_HEIGHT_ICON, false);
        button = createAnimButton(animIcon, panel, null, null, false, false, this);

        Shortcut shortcut = getUserShortcutByID(FIX_HEIGHT_SHORTCUT);
        if (shortcut != null) {
            Action action = new AbstractAction() {
                @Override
                public void actionPerformed(ActionEvent e) {
                    if (button.isEnabled()) fixHeight();
                }
            };
            registerShortcut(this, shortcut, action, getMapPanel());
        }
        MultiSelectManager.onSelectionChanged(this::refreshEnabled);
    }

    @Override
    public String getButtonID() { return "FixHeightButton"; }

    @Override
    public String getButtonAction() { return "OneShotButton"; }

    @Override
    public String getButtonPanel() { return "Alignment"; }

    @Override
    public Boolean ignoreButtonDeselect() { return true; }

    @Override
    public String getInfoText() { return getLocaleString("toolbar_align_fix_height_infotext"); }

    /** Enabled only with a selection and a heightmap, whatever the toolbar asks. */
    @Override
    public void setEnabled(boolean enabled) {
        allowed = enabled;
        refreshEnabled();
    }

    private void refreshEnabled() {
        if (button != null) button.setEnabled(allowed && !multiSelectList.isEmpty() && heightMapImage != null);
    }

    @Override
    public void actionPerformed(ActionEvent e) {
        fixHeight();
    }

    private void fixHeight() {
        if (multiSelectList.isEmpty() || heightMapImage == null) return;
        boolean wasStale = isStale();
        suspendAutoSaving();
        List<GroundHeight.Change> changes = GroundHeight.apply(new ArrayList<>(multiSelectList), MapPanel::getYValueFromHeightMap);
        if (!changes.isEmpty()) {
            changeManager.addChangeable(new GroundHeight.Changer(changes, wasStale));
            setStale(true);
        }
        resumeAutoSaving();
        getMapPanel().repaint();
    }

    @Override
    public String buildToolTip() {
        Shortcut s = getUserShortcutByID(FIX_HEIGHT_SHORTCUT);
        String tooltip = getLocaleString("toolbar_align_fix_height_tooltip");
        return s != null ? tooltip + "\n\n( Shortcut: " + s.getShortcutString() + " )" : tooltip;
    }
}
