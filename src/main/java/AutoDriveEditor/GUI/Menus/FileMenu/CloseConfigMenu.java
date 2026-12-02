package AutoDriveEditor.GUI.Menus.FileMenu;

import AutoDriveEditor.GUI.Buttons.ConnectionSelectBaseButton;
import AutoDriveEditor.GUI.Buttons.Toolbar.Nodes.DeformPathButton;
import AutoDriveEditor.GUI.Buttons.Toolbar.Nodes.LinkButton;
import AutoDriveEditor.GUI.Buttons.Toolbar.Nodes.ManoeuvreButton;
import AutoDriveEditor.GUI.Buttons.Toolbar.Nodes.SelectionTools;
import AutoDriveEditor.GUI.MapImage;
import AutoDriveEditor.GUI.Menus.JMenuItemBase;
import AutoDriveEditor.RoadNetwork.RoadMap;

import javax.swing.*;
import java.awt.event.ActionEvent;
import java.awt.event.InputEvent;
import java.awt.event.KeyEvent;
import java.util.function.IntSupplier;

import static AutoDriveEditor.AutoDriveEditor.*;
import static AutoDriveEditor.GUI.MapPanel.*;
import static AutoDriveEditor.GUI.Menus.EditorMenu.*;
import static AutoDriveEditor.GUI.Menus.ImportMenu.ExportHeightMapMenu.menu_ExportHeightMap;
import static AutoDriveEditor.Locale.LocaleManager.getLocaleString;
import static AutoDriveEditor.Managers.MultiSelectManager.clearMultiSelection;
import static AutoDriveEditor.Managers.SessionManager.captureCurrentView;
import static AutoDriveEditor.XMLConfig.GameXML.saveGameConfig;
import static AutoDriveEditor.XMLConfig.GameXML.xmlConfigFile;
import static AutoDriveEditor.XMLConfig.RoutesXML.saveRouteManagerXML;

/** File > Close: closes the config and shows the start page, as when the editor starts with nothing loaded. */
public class CloseConfigMenu extends JMenuItemBase {

    public static JMenuItem menu_CloseConfig;

    /** Save / Don't save / Cancel, answered with a JOptionPane option; replaced in the tests. */
    public static IntSupplier askToSave = () -> JOptionPane.showConfirmDialog(editor, getLocaleString("dialog_exit_unsaved"),
            "AutoDrive", JOptionPane.YES_NO_CANCEL_OPTION, JOptionPane.QUESTION_MESSAGE);

    /** Saves the loaded config; it stays stale when the save failed. Replaced in the tests. */
    public static Runnable save = CloseConfigMenu::saveLoadedConfig;

    public CloseConfigMenu() {
        menu_CloseConfig = makeMenuItem("menu_file_close", KeyEvent.VK_W, InputEvent.CTRL_DOWN_MASK, false);
    }

    @Override
    public void actionPerformed(ActionEvent e) {
        super.actionPerformed(e);
        closeConfig();
    }

    /** Follows the loaded config: nothing to close on the start page. */
    public static void setConfigLoaded(boolean loaded) {
        if (menu_CloseConfig != null) menu_CloseConfig.setEnabled(loaded);
    }

    /**
     * Asks about unsaved changes, then closes the config.
     * @return true when the config was closed, false when the user cancelled or the save failed
     */
    public static boolean closeConfig() {
        if (roadMap == null) return false;
        if (isStale()) {
            int answer = askToSave.getAsInt();
            if (answer == JOptionPane.YES_OPTION) {
                save.run();
                if (isStale()) return false;
            } else if (answer != JOptionPane.NO_OPTION) {
                return false;
            }
        }
        unloadConfig();
        return true;
    }

    private static void saveLoadedConfig() {
        if (configType == CONFIG_ROUTEMANAGER) {
            saveRouteManagerXML(null, false, false);
        } else {
            saveGameConfig(null, false, false);
        }
    }

    /** Drops everything that belongs to the loaded config; the next load starts from the start-up state. */
    private static void unloadConfig() {
        // the view is remembered for the next time this config is opened, as a load does
        captureCurrentView();
        // tool work in progress is dropped, never written
        LinkButton.cancelPending();
        ManoeuvreButton.cancelPending();
        DeformPathButton.cancelDrag();
        SelectionTools.cancelReference();
        curveManager.cancelAllCurves();
        ConnectionSelectBaseButton.connectionsList.clear();
        clearMultiSelection();
        changeManager.clear();
        getMapPanel().setHoveredNode(null);

        MapImage.unloadImages();
        xmlConfigFile = null;
        configType = 0;
        // a new RoadMap resets the static network, map name and session id
        new RoadMap();
        getMapPanel().setRoadMap(null);
        setStale(false);
        if (editor != null) updateWindowTitle();

        gameXMLSaveEnabled(false);
        routesXMLSaveEnabled(false);
        mapImageMenuEnabled(false);
        heightmapMenuEnabled(false);
        menu_ExportHeightMap.setEnabled(false);
        updateEditMenu();

        // back to the start-up tool; on the start page this leaves the Tool panel closed
        buttonManager.deSelectAll();
        buttonManager.onConfigChange();
        getMapPanel().repaint();
    }
}
