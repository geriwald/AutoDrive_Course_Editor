package AutoDriveEditor.Managers;

import AutoDriveEditor.Classes.Session.FileView;
import AutoDriveEditor.Classes.Session.SessionStore;
import AutoDriveEditor.Classes.Session.StartupDecision;
import AutoDriveEditor.Classes.Session.ViewClamp;
import AutoDriveEditor.GUI.MapPanel;

import java.io.File;

import static AutoDriveEditor.AutoDriveEditor.getMapPanel;
import static AutoDriveEditor.Classes.Util_Classes.LoggerUtils.LOG;
import static AutoDriveEditor.GUI.MapImage.pdaImage;
import static AutoDriveEditor.GUI.MapPanel.*;
import static AutoDriveEditor.XMLConfig.EditorXML.maxZoomLevel;
import static AutoDriveEditor.XMLConfig.GameXML.loadGameConfig;
import static AutoDriveEditor.XMLConfig.GameXML.xmlConfigFile;
import static AutoDriveEditor.XMLConfig.RoutesXML.loadRouteManagerXML;

/**
 * Connects the Swing editor to the SessionStore: remembers the map view of each
 * config file, restores it when that file is opened again, and reopens the last
 * file at startup.
 */
public final class SessionManager {

    public static final SessionStore session = new SessionStore();

    private SessionManager() {}

    /** Store the view of the currently open config, if any. Call before closing or switching files. */
    public static void captureCurrentView() {
        if (xmlConfigFile == null || pdaImage == null || roadMap == null) return;
        String path = xmlConfigFile.getAbsolutePath();
        session.recordView(path, new FileView(zoomLevel, relativeCentreX, relativeCentreY));
        session.setLastFile(path, configType);
    }

    /**
     * Apply the saved view of the config that was just loaded, through the normal
     * redraw path. Without a usable saved view the current framing is kept.
     */
    public static void restoreViewFor(File configFile) {
        if (configFile == null) return;
        String path = configFile.getAbsolutePath();
        session.setLastFile(path, configType);
        if (pdaImage == null) return;
        MapPanel panel = getMapPanel();
        FileView view = ViewClamp.clamp(session.getView(path), panel.getWidth(), panel.getHeight(),
                pdaImage.getWidth(), pdaImage.getHeight(), maxZoomLevel);
        if (view == null) return;
        LOG.info("Restoring saved view for {} (zoom {}, centre {} , {})", path, view.zoom, view.centreX, view.centreY);
        zoomLevel = view.zoom;
        relativeCentreX = view.centreX;
        relativeCentreY = view.centreY;
        forceMapImageRedraw();
    }

    /** Reopen the last config at startup when the option is on and the file still exists. */
    public static void reopenLastFileIfWanted() {
        String path = StartupDecision.fileToReopen(session, p -> new File(p).isFile());
        if (path == null) return;
        LOG.info("Reopening last file {}", path);
        File file = new File(path);
        if (session.getLastFileType() == CONFIG_SAVEGAME) {
            loadGameConfig(file);
        } else if (session.getLastFileType() == CONFIG_ROUTEMANAGER) {
            loadRouteManagerXML(file, false, null);
        }
    }
}
