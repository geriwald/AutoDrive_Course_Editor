package AutoDriveEditor.GUI.StartPage;

import AutoDriveEditor.GUI.Menus.FileMenu.RecentFilesMenu.RecentEntry;

import java.io.File;

/** What one start page card shows for a recent config. */
public final class RecentConfigCard {

    private final String path;
    private final int configType;
    private final String mapName;
    private final String savegameName;
    private final long lastOpened;
    private final boolean missing;

    private RecentConfigCard(String path, int configType, String mapName, String savegameName, long lastOpened, boolean missing) {
        this.path = path;
        this.configType = configType;
        this.mapName = mapName;
        this.savegameName = savegameName;
        this.lastOpened = lastOpened;
        this.missing = missing;
    }

    public static RecentConfigCard from(RecentEntry entry) {
        File file = new File(entry.getConfigPath());
        boolean missing = !file.isFile();
        String mapName = missing ? null : ConfigHeaderReader.readMapName(file);
        File parent = file.getAbsoluteFile().getParentFile();
        String savegame = parent != null ? parent.getName() : "";
        return new RecentConfigCard(entry.getConfigPath(), entry.getConfigType(), mapName, savegame, entry.getLastOpened(), missing);
    }

    public String getPath() { return path; }
    public int getConfigType() { return configType; }
    public String getMapName() { return mapName; }
    public String getSavegameName() { return savegameName; }
    public long getLastOpened() { return lastOpened; }
    public boolean isMissing() { return missing; }

    /** The map name with underscores as spaces, or the file name when the map is unknown. */
    public String getDisplayName() {
        if (mapName != null) return mapName.replace('_', ' ');
        return new File(path).getName();
    }
}
