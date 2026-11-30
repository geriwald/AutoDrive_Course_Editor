package AutoDriveEditor.GUI.Menus.FileMenu;

import AutoDriveEditor.GUI.Menus.JMenuBase;

import javax.swing.*;
import java.awt.event.ActionListener;
import java.io.File;
import java.util.ArrayDeque;
import java.util.Deque;

import static AutoDriveEditor.AutoDriveEditor.curveManager;
import static AutoDriveEditor.AutoDriveEditor.editor;
import static AutoDriveEditor.Classes.Util_Classes.LoggerUtils.LOG;
import static AutoDriveEditor.GUI.MapPanel.*;
import static AutoDriveEditor.Locale.LocaleManager.getLocaleString;
import static AutoDriveEditor.Managers.IconManager.getGameIcon;
import static AutoDriveEditor.Managers.IconManager.getRouteIcon;
import static AutoDriveEditor.XMLConfig.GameXML.loadGameConfig;
import static AutoDriveEditor.XMLConfig.RoutesXML.loadRouteManagerXML;

public class RecentFilesMenu extends JMenuBase {

    public static final int MAX_RECENT_FILES = 10;
    private static final int MAX_DISPLAY_LENGTH = 75;
    public static Deque<RecentEntry> recentFilesList = new ArrayDeque<>();
    private static ActionListener recentMenuItemListener;
    private static ActionListener clearListListener;
    private static JMenu recentSubMenu;
    private static Runnable recentFilesChangedListener;

    public RecentFilesMenu() {
        recentSubMenu = makeSubMenu("menu_file_recent", true);

        // create the shared actionListener used by all the previous file menus
        recentMenuItemListener = e -> {
            RecentJMenuItem menuItem = (RecentJMenuItem) e.getSource();
            openRecentConfig(menuItem.getConfigPath(), menuItem.getConfigType());
        };

        // create an actionListener for the clear list menu item.
        clearListListener = e -> {
            int result = JOptionPane.showConfirmDialog(editor, getLocaleString("dialog_recent_clear"), "AutoDrive Editor", JOptionPane.OK_CANCEL_OPTION, JOptionPane.QUESTION_MESSAGE);
            if (result == JOptionPane.OK_OPTION) {
                recentFilesList.clear();
                recentSubMenu.removeAll();
                notifyRecentFilesChanged();
            }
        };
        if (!recentFilesList.isEmpty()) recreateRecentFilesMenu();
    }

    public static void openRecentConfig(String filePath, int configType) {
        checkIfConfigIsStaleAndConfirmSave();
        curveManager.cancelAllCurves();
        if (configType == CONFIG_SAVEGAME) {
            loadGameConfig(new File(filePath));
        } else if (configType == CONFIG_ROUTEMANAGER) {
            loadRouteManagerXML(new File(filePath), false, null);
        }
    }

    // Called whenever the list changes, so the start page can redraw its cards
    public static void setRecentFilesChangedListener(Runnable listener) {
        recentFilesChangedListener = listener;
    }

    private static void notifyRecentFilesChanged() {
        if (recentFilesChangedListener != null) recentFilesChangedListener.run();
    }

    public static void removeFromRecentFiles(String path) {
        if (recentFilesList.removeIf(entry -> entry.path.equals(path))) {
            LOG.info("Removed {} from recent files", path);
            recreateRecentFilesMenu();
            notifyRecentFilesChanged();
        }
    }

    public static void addToRecentFiles(String newPath, int configType) {

        // A config that is already on the list moves back to the top with a fresh date
        if (recentFilesList.removeIf(entry -> entry.path.equals(newPath))) {
            LOG.info("Config Filename is already in recent files list, moving it to the top");
        }

        String typeString;
        if (configType == CONFIG_SAVEGAME) {
            typeString = "GAME_XML";
        } else if (configType == CONFIG_ROUTEMANAGER) {
            typeString = "ROUTMANAGER_XML";
        } else {
            typeString = "UNKNOWN_TYPE";
        }
        LOG.info("Adding ({}) {} to recent files", typeString, newPath);

        // if we get this far, the newPath was not found in the previous list.
        if (recentFilesList.size() >= MAX_RECENT_FILES) {
            recentFilesList.removeLast();
        }

        // Add the new path to the top of the list
        recentFilesList.addFirst(new RecentEntry(newPath, configType, System.currentTimeMillis()));
        // removeOriginalNodes the old menu items and re-make them to the new list order
        recreateRecentFilesMenu();
        notifyRecentFilesChanged();
    }

    private static void recreateRecentFilesMenu() {
        // the menu does not exist before the menu bar is built
        if (recentSubMenu == null) return;
        recentSubMenu.removeAll();
        if (!recentFilesList.isEmpty()) {
            JMenuItem removeMenuItem = new JMenuItem();
            String text = getLocaleString("menu_file_recent_clear");
            removeMenuItem.setText(text);
            removeMenuItem.getAccessibleContext().setAccessibleDescription(text);
            removeMenuItem.setEnabled(true);
            removeMenuItem.addActionListener(clearListListener);
            recentSubMenu.add(removeMenuItem);
            recentSubMenu.addSeparator();
        }
        int i = 1;
        for (RecentEntry entry : recentFilesList) {
            String displayText = i + ") " + ((entry.path.length() > MAX_DISPLAY_LENGTH) ? "..." + entry.path.substring(entry.path.length() - MAX_DISPLAY_LENGTH) : entry.path);
            RecentJMenuItem newItem = new RecentJMenuItem(displayText);
            if (entry.configType == CONFIG_SAVEGAME) {
                newItem.setIcon(getGameIcon());
            } else if (entry.configType == CONFIG_ROUTEMANAGER) {
                newItem.setIcon(getRouteIcon());
            }
            newItem.setConfigPath(entry.path);
            newItem.setConfigType(entry.configType);
            newItem.addActionListener(recentMenuItemListener);
            recentSubMenu.add(newItem);
            i++;
        }
    }

    public static class RecentEntry {
        private int configType;
        private String path;
        // epoch millis of the last opening, 0 when unknown (entries saved by older versions)
        private long lastOpened;

        public RecentEntry(String path, int configType) {
            this(path, configType, 0L);
        }

        public RecentEntry(String path, int configType, long lastOpened) {
            this.configType = configType;
            this.path = path;
            this.lastOpened = lastOpened;
        }

        // getters

        public String getConfigPath() { return this.path; }
        public int getConfigType() { return this.configType; }
        public long getLastOpened() { return this.lastOpened; }

        // setters

        public void setConfigPath(String path) { this.path = path; }
        public void setConfigType(int configType) { this.configType = configType; }
        public void setLastOpened(long lastOpened) { this.lastOpened = lastOpened; }
    }

    private static class RecentJMenuItem extends JMenuItem {
        private int configType;
        private String configPath;

        public RecentJMenuItem(String text) {
            super(text);
            this.configType = 0;
            this.configPath = "";
        }

        // getters

        public int getConfigType() { return configType; }
        public String getConfigPath() { return configPath; }

        // setters

        public void setConfigPath(String configPath) { this.configPath = configPath; }
        public void setConfigType(int configType) { this.configType = configType; }
    }
}
