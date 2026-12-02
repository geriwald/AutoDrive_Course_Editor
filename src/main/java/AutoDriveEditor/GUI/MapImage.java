package AutoDriveEditor.GUI;

import AutoDriveEditor.AutoDriveEditor;
import AutoDriveEditor.Classes.SimpleImageInfo;
import AutoDriveEditor.Classes.Util_Classes.AsyncLoader;
import AutoDriveEditor.Classes.Util_Classes.FSUtils;
import AutoDriveEditor.Classes.Util_Classes.MapImageAliases;
import AutoDriveEditor.RoadNetwork.MapNode;
import AutoDriveEditor.RoadNetwork.RoadMap;

import javax.imageio.ImageIO;
import javax.swing.*;
import java.awt.*;
import java.awt.image.BufferedImage;
import java.awt.image.DataBufferUShort;
import java.io.File;
import java.io.IOException;
import java.net.MalformedURLException;
import java.net.URL;
import java.nio.file.Files;
import java.nio.file.Paths;
import java.util.ArrayList;
import java.util.LinkedList;
import java.util.List;
import java.util.Objects;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

import static AutoDriveEditor.AutoDriveEditor.editor;
import static AutoDriveEditor.AutoDriveEditor.getMapPanel;
import static AutoDriveEditor.Classes.UI_Components.MapInfoLabel.LabelStatus.*;
import static AutoDriveEditor.Classes.Util_Classes.FileUtils.*;
import static AutoDriveEditor.Classes.Util_Classes.ImageUtils.getNewBufferImage;
import static AutoDriveEditor.Classes.Util_Classes.LoggerUtils.LOG;
import static AutoDriveEditor.GUI.Buttons.ActionBar.ConfigPanel.MapInfoButton.setHeightmapImageLabel;
import static AutoDriveEditor.GUI.Buttons.ActionBar.ConfigPanel.MapInfoButton.setMapImageLabel;
import static AutoDriveEditor.GUI.MapPanel.*;
import static AutoDriveEditor.GUI.Menus.DebugMenu.Logging.LogFileIOMenu.bDebugLogFileIO;
import static AutoDriveEditor.GUI.Menus.EditorMenu.heightmapMenuEnabled;
import static AutoDriveEditor.GUI.Menus.EditorMenu.mapImageMenuEnabled;
import static AutoDriveEditor.GUI.TextPanel.showInTextArea;
import static AutoDriveEditor.Locale.LocaleManager.getLocaleString;
import static AutoDriveEditor.XMLConfig.EditorXML.bUseOnlineMapImages;
import static AutoDriveEditor.XMLConfig.EditorXML.getStoredHeightScaleFor;
import static AutoDriveEditor.XMLConfig.GameXML.*;
import static java.nio.file.StandardCopyOption.REPLACE_EXISTING;

@SuppressWarnings("LoggingSimilarMessage")
public class MapImage {

    public static BufferedImage pdaImage;
    public static BufferedImage mapPanelImage;

    public enum HeightmapFormat { BYTE, USHORT_GREY }
    public static HeightmapFormat heightmapType;
    public static BufferedImage heightMapImage;
    public static double heightMapScale = 1;
    /** True when the last map image lookup found nothing and the plain background is shown. */
    public static boolean mapImageMissing = false;

    // Height in metres of the maximum 16-bit heightmap value, the map.i3d TerrainTransformGroup
    // heightScale. It can be changed per map with <HeightScale> in EditorConfig.xml.
    public static final double DEFAULT_HEIGHTMAP_HEIGHT_SCALE = 255;
    public static double heightMapHeightScale = DEFAULT_HEIGHTMAP_HEIGHT_SCALE;

    // Extract the 16-bit pixel values
    public static BufferedImage heightMapImage16bit;
    public static DataBufferUShort heightMapDataBuffer;
    public static short[] heightMapPixelData;

    // The map image and the heightmap are 4-5 MB PNGs; decoding them on the EDT froze the
    // editor for about 0.4 s on each config load. They now decode on this worker, the
    // network shows at once on a neutral background, and the images swap in when ready.
    private static final ExecutorService IMAGE_WORKER = Executors.newSingleThreadExecutor(r -> {
        Thread t = new Thread(r, "MapImage Loader");
        t.setDaemon(true);
        return t;
    });
    private static final AsyncLoader<BufferedImage> mapImageLoader = new AsyncLoader<>(IMAGE_WORKER, SwingUtilities::invokeLater);
    private static final AsyncLoader<LoadedHeightMap> heightMapLoader = new AsyncLoader<>(IMAGE_WORKER, SwingUtilities::invokeLater);
    private static final Color PLACEHOLDER_COLOUR = new Color(0x55, 0x58, 0x5A);

    private static final class LoadedHeightMap {
        final HeightmapFormat format;
        final BufferedImage display;
        final BufferedImage raw16;

        LoadedHeightMap(HeightmapFormat format, BufferedImage display, BufferedImage raw16) {
            this.format = format;
            this.display = display;
            this.raw16 = raw16;
        }
    }

    /**
     * Height lookups call this first: while the heightmap of the loaded config is still
     * decoding, the lookup waits for it instead of reading the previous or no heightmap.
     */
    public static void awaitHeightMap() {
        if (heightMapLoader.getState() != AsyncLoader.State.LOADING) return;
        if (SwingUtilities.isEventDispatchThread()) {
            heightMapLoader.awaitAndApply();
        } else {
            try {
                SwingUtilities.invokeAndWait(heightMapLoader::awaitAndApply);
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
            } catch (java.lang.reflect.InvocationTargetException e) {
                LOG.error("Failed to finish loading the heightmap", e);
            }
        }
    }

    private static BufferedImage decodeMapImage(File file) throws IOException {
        long start = System.currentTimeMillis();
        BufferedImage loaded = ImageIO.read(file);
        if (loaded == null) throw new IOException("Unreadable image " + file);
        BufferedImage image = getNewBufferImage(loaded.getWidth(), loaded.getHeight(), Transparency.OPAQUE);
        Graphics2D g = (Graphics2D) image.getGraphics();
        g.drawImage(loaded, 0, 0, loaded.getWidth(), loaded.getHeight(), null);
        g.dispose();
        LOG.info("Decoded map image off the EDT in {} ms", System.currentTimeMillis() - start);
        return image;
    }

    private static LoadedHeightMap decodeHeightMap(File file) throws IOException {
        long start = System.currentTimeMillis();
        BufferedImage loaded = ImageIO.read(file);
        if (loaded == null) throw new IOException("Unreadable heightmap " + file);
        boolean is16bit = loaded.getType() == BufferedImage.TYPE_USHORT_GRAY;
        BufferedImage display = getNewBufferImage(loaded.getWidth(), loaded.getHeight(), Transparency.OPAQUE);
        Graphics2D g = (Graphics2D) display.getGraphics();
        g.drawImage(loaded, 0, 0, loaded.getWidth(), loaded.getHeight(), null);
        g.dispose();
        LOG.info("Decoded heightmap off the EDT in {} ms", System.currentTimeMillis() - start);
        return new LoadedHeightMap(is16bit ? HeightmapFormat.USHORT_GREY : HeightmapFormat.BYTE, display, is16bit ? loaded : null);
    }

    /** A plain image of the map's size, so the network can show before the real image is decoded. */
    private static void showMapImagePlaceholder(int width, int height) {
        BufferedImage placeholder = getNewBufferImage(width, height, Transparency.OPAQUE);
        Graphics2D g = placeholder.createGraphics();
        g.setColor(PLACEHOLDER_COLOUR);
        g.fillRect(0, 0, width, height);
        g.dispose();
        pdaImage = placeholder;
        mapPanelImage = placeholder;
    }

    public static void loadMapImage(String mapName) {
        String location;
        // a load still running for the previous config must not land on this one
        mapImageLoader.cancel();

        mapImageMissing = false;
        if (mapName != null) {
            LOG.info("-----------------------------------------");
            LOG.info("Loading MapImage..... ");
            LOG.info(".....");
            LOG.info("Checking known locations for {}.png", mapName);
            location = findImageLocationFor(mapName,"");

            if (location != null) {
                try {
                    SimpleImageInfo imageInfo = new SimpleImageInfo(new File(location));
                    showMapImagePlaceholder(imageInfo.getWidth(), imageInfo.getHeight());
                    File file = new File(location);
                    mapImageLoader.request(() -> decodeMapImage(file), image -> {
                        pdaImage = image;
                        setMapImageLabel(LOADED);
                        setMapPanelImage(pdaImage, false);
                        getMapPanel().repaint();
                    }, e -> LOG.info("Failed to decode map image {}: {}", location, e.getMessage()));
                } catch (IOException ignored) {}
            } else {
                LOG.info("could not find map image on disk or online, using default background");
                mapImageMissing = true;
                useDefaultMapImage();
                forceMapImageRedraw();
                if (configType == CONFIG_SAVEGAME) {
                    JOptionPane.showMessageDialog(editor, getLocaleString("dialog_gamexml_mapimage_not_found_message"), getLocaleString("dialog_mapimage_not_found_title"), JOptionPane.ERROR_MESSAGE);
                } else if (configType == CONFIG_ROUTEMANAGER) {
                    JOptionPane.showMessageDialog(editor, getLocaleString("dialog_routexml_mapimage_not_found_message"), getLocaleString("dialog_mapimage_not_found_title"), JOptionPane.ERROR_MESSAGE);
                }
                setMapImageLabel(NOT_FOUND);
            }
            mapImageMenuEnabled(true);
        }
    }

    public static void setPDAImage(BufferedImage image) {
        mapImageLoader.cancel();
        if (image != null) {
            LOG.info("Set PDA Image, required size {} x {}",image.getWidth(), image.getHeight());

            // actually draw the image and dispose of the graphics context that is no longer needed

            pdaImage = getNewBufferImage(image.getWidth(), image.getHeight(), Transparency.OPAQUE);
            Graphics2D g = (Graphics2D) pdaImage.getGraphics();

            if (image.getWidth() != 2048 || image.getHeight() != 2048 ) {
                LOG.info("Scaling PDA image to 2048 x 2048");
                Image tempImage = image.getScaledInstance(2048,2048, Image.SCALE_DEFAULT);
                //Graphics2D g = (Graphics2D) mapPanelImage.getGraphics();
                g.drawImage(tempImage, 0 , 0 , null);
                //g.dispose();
            } else {
                g.drawImage(image, 0, 0, null);
            }
            g.dispose();
        } else {
            LOG.info("## setPDAImage() ## image = null");
        }
    }

    public static void manualLoadHeightMap(File path) {
        heightMapLoader.cancel();
        BufferedImage loadedImage;
        try {
            loadedImage = ImageIO.read(path);
            LOG.info("HeightMap Image size {} x {}", loadedImage.getWidth(), loadedImage.getHeight());

            if (loadedImage.getType() != BufferedImage.TYPE_USHORT_GRAY) {
                    LOG.info("Image is not in 16-bit grayscale format");
                    heightMapImage = getNewBufferImage(loadedImage.getWidth(), loadedImage.getHeight(), Transparency.OPAQUE);
                    heightmapType = HeightmapFormat.BYTE;
            } else {
                    LOG.info("HeightMap Image is a 16-bit grayscale PNG");
                    heightMapImage = getNewBufferImage(loadedImage.getWidth(), loadedImage.getHeight(), Transparency.OPAQUE);
                    heightMapImage16bit = loadedImage;
                    heightMapDataBuffer = (DataBufferUShort) loadedImage.getRaster().getDataBuffer();
                    heightMapPixelData = heightMapDataBuffer.getData();
                    heightmapType = HeightmapFormat.USHORT_GREY;
            }
            Graphics2D g = (Graphics2D) heightMapImage.getGraphics();
            g.drawImage(loadedImage, 0, 0, loadedImage.getWidth(), loadedImage.getHeight(), null);
            g.dispose();
            setHeightmapImageLabel(MANUAL_LOAD);


            heightmapMenuEnabled(true);
            heightMapHeightScale = getStoredHeightScaleFor(RoadMap.mapName);
            heightMapScale = calculateHeightMapScaling();
            LOG.info("HeightMap Scale = {}", heightMapScale);
            getMapPanel().repaint();
        } catch (IOException e) {
            setHeightmapImageLabel(NOT_FOUND);
            showInTextArea(getLocaleString("dialog_mapimage_not_found_title"), true, true);
            throw new RuntimeException(e);
        }
    }

    public static void loadHeightMap(String mapName) {
        String location;
        String configPath;
        heightMapLoader.cancel();

        if (mapName != null) {
            LOG.info("-----------------------------------------");
            LOG.info("Loading HeightMap..... ");
            try {
                //check if the file is in the same location as config file
                configPath = removeFilenameFromString(xmlConfigFile.toString());
                location = configPath + "terrain.heightmap.png";
                @SuppressWarnings("unused")
                SimpleImageInfo imageInfo = new SimpleImageInfo(new File(location));
                LOG.info("Found file at {}", location);
            } catch (Exception e) {
                LOG.info("Failed to find 'terrain.heightmap.png' at config location");
                LOG.info(".....");
                LOG.info("Checking known locations for {}_HeightMap.png", mapName);
                location = findImageLocationFor(mapName, "_HeightMap");
            }

            if (location != null) {
                //BufferedImage loadedImage;
                //SimpleImageInfo imageInfo;

                //imageInfo = new SimpleImageInfo(new File(location));
//                    if (EXPERIMENTAL) {
//                        heightMapImage = new BufferedImage(imageInfo.getWidth(), imageInfo.getHeight(), BufferedImage.TYPE_USHORT_565_RGB);
//                    } else {
//                        heightMapImage = getNewBufferImage(imageInfo.getWidth(), imageInfo.getHeight(), Transparency.OPAQUE);
//                    }

                String heightMapPath = location;
                File file = new File(heightMapPath);
                String loadedFor = mapName;
                heightMapLoader.request(() -> decodeHeightMap(file), loaded -> {
                    heightmapType = loaded.format;
                    heightMapImage = loaded.display;
                    if (loaded.raw16 != null) {
                        LOG.info("HeightMap Type = 16-bit Grayscale ( {} )", HeightmapFormat.USHORT_GREY);
                        heightMapImage16bit = loaded.raw16;
                        heightMapDataBuffer = (DataBufferUShort) loaded.raw16.getRaster().getDataBuffer();
                        heightMapPixelData = heightMapDataBuffer.getData();
                    } else {
                        LOG.info("Heightmap Type = 8bit RGB ( {} )", HeightmapFormat.BYTE);
                    }
                    setHeightmapImageLabel(LOADED);
                    heightmapMenuEnabled(true);
                    heightMapHeightScale = getStoredHeightScaleFor(loadedFor);
                    heightMapScale = calculateHeightMapScaling();
                    LOG.info("HeightMap size = {} x {}", heightMapImage.getWidth(), heightMapImage.getHeight());
                    LOG.info("HeightMap Scale = {}", heightMapScale);
                    if (heightmapType == HeightmapFormat.USHORT_GREY) LOG.info("HeightMap Height Scale = {}", heightMapHeightScale);
                    LOG.info("-----------------------------------------");
                    getMapPanel().repaint();
                }, e -> LOG.info("Failed to decode heightmap {}: {}", heightMapPath, e.getMessage()));
            } else {
                LOG.info("Failed to load HeightMap");
                heightMapScale = 1;
                setHeightmapImageLabel(NOT_FOUND);
                heightmapMenuEnabled(true);
                if (configType == CONFIG_SAVEGAME) {
                    JOptionPane.showMessageDialog(editor, getLocaleString("dialog_heightmap_not_found_game"), getLocaleString("dialog_heightmap_not_found_title"), JOptionPane.ERROR_MESSAGE);
                } else if (configType == CONFIG_ROUTEMANAGER) {
                    JOptionPane.showMessageDialog(editor, getLocaleString("dialog_heightmap_not_found_route"), getLocaleString("dialog_heightmap_not_found_title"), JOptionPane.ERROR_MESSAGE);
                }
            }
        }
    }

    @SuppressWarnings({"unused", "UnusedAssignment"})
    private static String findImageLocationFor(String file, String nameExtension) {

        SimpleImageInfo imageInfo;
        String filePath = null;
        boolean bIsLegacyLocation = false;
        boolean bFileFound = false;

        String currentLocation = getCurrentLocation();
        String name = removePathFromString(file);

        // The config's MapName is the map title in the game language, which can differ from the
        // folder name chosen at zip import, so fall back to the aliases recorded at import.
        if (currentLocation != null
                && !new File(currentLocation + "mapImages/" + name + "/" + name + nameExtension + ".png").exists()
                && !new File(currentLocation + "mapImages/" + name + nameExtension + ".png").exists()) {
            List<String> candidates = new ArrayList<>();
            candidates.add(name);
            if (configType == CONFIG_SAVEGAME && xmlConfigFile != null) {
                candidates.add(MapImageAliases.readModNameFromSavegame(xmlConfigFile.getAbsoluteFile().getParentFile()));
            }
            String aliasFolder = MapImageAliases.findFolder(new File(currentLocation + "mapImages"), candidates, nameExtension);
            if (aliasFolder != null) {
                LOG.info("Map name '{}' matches the imported images in folder '{}'", name, aliasFolder);
                name = aliasFolder;
            }
        }

        try {
            //try default location
            if (currentLocation != null) {
                filePath = currentLocation + "mapImages/" + name + "/" + name + nameExtension + ".png";
            } else {
                filePath = "./mapImages/" + name + "/" + name + nameExtension + ".png";
            }
            imageInfo = new SimpleImageInfo(new File(filePath));
            LOG.info("Found file at {}", filePath);
            bFileFound = true;
        } catch (Exception e1) {
            try {
                // try the legacy location ( v0.80.0 and below )
                LOG.info("failed to find file at '{}'", filePath);
                LOG.info("Looking in legacy locations");
                if (currentLocation != null) {
                    filePath = currentLocation + "mapImages/" + name + nameExtension + ".png";
                } else {
                    filePath = "./mapImages/" + name + nameExtension + ".png";
                }
                imageInfo = new SimpleImageInfo(new File(filePath));
                LOG.info("--> Found file in legacy location {}", filePath);
                bFileFound = true;
                bIsLegacyLocation = true;
            } catch (Exception e2) {
                // try the resource location from sourcecode
                LOG.info("-->Failed to find file at {}", filePath);
                try {
                    if (currentLocation != null) {
                        filePath = currentLocation + "src/main/resources/mapImages/" + name + nameExtension + ".png";
                    } else {
                        filePath = "./src/mapImages/" + name + ".png";
                    }
                    imageInfo = new SimpleImageInfo(new File(filePath));
                    LOG.info("-->Found file at {}", filePath);
                    bFileFound = true;
                    bIsLegacyLocation = true;
                } catch (Exception e3) {
                    // try the same location as JAR file
                    LOG.info("-->failed to find file at {}", filePath);
                    try {
                        filePath = Objects.requireNonNullElse(currentLocation, "./") + name + nameExtension + ".png";
                        //pdaImage = ImageIO.read(new File(mapPath));
                        imageInfo = new SimpleImageInfo(new File(filePath));
                        LOG.info("-->Found file at {}", filePath);
                        bFileFound = true;
                        bIsLegacyLocation = true;
                    } catch (Exception e4) {
                        LOG.info("-->failed to find file at {}", filePath);
                    }
                }
            }
        }

        if (bIsLegacyLocation) {
            LOG.info("Moving Legacy file to correct location");
            if (currentLocation != null) {
                filePath = currentLocation + "mapImages/" + name + "/" + name + nameExtension + ".png";
            } else {
                filePath = "./mapImages/" + name + "/" + name + nameExtension + ".png";
            }

            File newFile = new File(filePath);
            if (!newFile.exists()) {
                File parent = newFile.getParentFile();
                if ((parent != null) && (!parent.exists())) {
                    if (parent.mkdirs()) {
                        LOG.info("Created correct directory for legacy file - {}", parent.getAbsolutePath());

                    } else {
                        LOG.info("Failed to create directory {}", parent.getAbsolutePath());
                    }
                }
            }
            try {
                Files.move(Paths.get("mapImages/" + name + nameExtension + ".png"), Paths.get("mapImages/" + name + "/" + name + nameExtension + ".png"), REPLACE_EXISTING);
                LOG.info("Moved legacy file to {}", filePath);
            } catch (IOException e) {
                LOG.info("Failed to move legacy file to new location");
                e.printStackTrace();
            }

        }


        if (!bFileFound) {
            if (bUseOnlineMapImages) {
                //String fullPath;
                if (currentLocation != null) {
                    String gitPath = "https://raw.githubusercontent.com/KillBait/AutoDrive_MapImages/master/mapImages/" + name + "/" + name + nameExtension + ".png";
                    LOG.info("Checking GitHub repository for {}",gitPath);

                    //check if the URL is valid
                    URL gitUrl = null;
                    try {
                        gitUrl = new URL(gitPath);
                    } catch (MalformedURLException ex) {
                        ex.printStackTrace();
                    }

                    // set the save path for the downloaded image
                    filePath = currentLocation + "mapImages/" + name + "/" + name + nameExtension + ".png";
                    File localFile = new File(filePath);

                    // try and download the image
                    File newFile = null;
                    if (gitUrl != null) {
                        newFile = copyURLToFile(gitUrl, localFile, filePath);
                    }

                    if (newFile != null) {
                        //pdaImage = ImageIO.read(loadImage);
                        LOG.info("{}.png downloaded from GitHub repository", name + nameExtension);
                        try {
                            imageInfo = new SimpleImageInfo(new File(filePath));
                        } catch (IOException e) {
                            throw new RuntimeException(e);
                        }
                        bFileFound = true;
                    } else {
                        LOG.info("{}.png not found in GitHub repository", name + nameExtension);
                        //bMapImageFound = false;
                    }
                } else {
                    if (bDebugLogFileIO) LOG.info("getCurrentLocation returned null");
                    return null;
                }
            } else {
                LOG.info("Not checking online repository, using default image");
            }
        }
        return bFileFound ? filePath : null;
    }


    public static float  calculateHeightMapScaling(){
        double heightDiff = 0;
        int validNodes = 0;

        LinkedList<MapNode> mapNodes = RoadMap.networkNodesList;
        if (heightMapImage != null) {
            for (MapNode node : mapNodes) {
                // Nodes at or below 0 (or non-finite) carry no usable height, and dividing
                // by y == 0 would turn the whole average into Infinity (issue #112)
                if (!Double.isFinite(node.y) || node.y <= 0) continue;
                double nodeDiff = (getYValueFromHeightMap(node.x, node.z) - node.y) / node.y;
                if (!Double.isFinite(nodeDiff)) continue;
                heightDiff += nodeDiff;
                validNodes++;
            }
            if (validNodes == 0) return 1;
            float average = (float) heightDiff / validNodes;
            if (!Float.isFinite(average)) return 1;
            int result = Math.round(average);
            if (result < 1 ) result = 1;
            return result;
        } else {
            return 1;
        }
    }

    /** File > Close: no map image and no heightmap, as at start-up; a decode still running is dropped. */
    public static void unloadImages() {
        mapImageLoader.cancel();
        heightMapLoader.cancel();
        pdaImage = null;
        mapPanelImage = null;
        heightMapImage = null;
        heightMapImage16bit = null;
        heightMapDataBuffer = null;
        heightMapPixelData = null;
        heightmapType = null;
        heightMapScale = 1;
        mapImageMissing = false;
    }

    public static void useDefaultMapImage() {
        mapImageLoader.cancel();
        String fullPath = "/mapImages/Blank.png";
        URL url = AutoDriveEditor.class.getResource(fullPath);
        if (url != null) {
            try {
                //SimpleImageInfo imageInfo = new SimpleImageInfo(new File(url.getFile()));
                pdaImage = getNewBufferImage(2048, 2048, Transparency.OPAQUE);
                BufferedImage tempBuffer = ImageIO.read(url);
                Graphics2D g = (Graphics2D) pdaImage.getGraphics();
                g.drawImage(tempBuffer, 0, 0, pdaImage.getWidth(), pdaImage.getHeight(), null);
                g.dispose();
                setMapPanelImage(pdaImage, false);
            } catch (IOException e) {
                e.printStackTrace();
            }
        }
    }

    @SuppressWarnings("unused")
    public static BufferedImage getMapPanelImage() {
        return mapPanelImage;
    }

    // TODO:-   eliminate mapPanelImage entirely, will need to change how the
    //          map image is loaded so pdaImage is a scaled down version of
    //          the original file.

    public static boolean setMapPanelImage(BufferedImage image, Boolean scaleToCorrectSize) {
        if (image != null) {
            LOG.info("MapPanel Image size {} x {}",image.getWidth(), image.getHeight());
            if (image.getWidth() != 2048 || image.getHeight() != 2048 ) {
                if (scaleToCorrectSize) {
                    LOG.info("Scaling image to required size 2048 x 2048");
                    Image tempImage = image.getScaledInstance(2048,2048, Image.SCALE_DEFAULT);
                    Graphics2D g = (Graphics2D) mapPanelImage.getGraphics();
                    g.drawImage(tempImage, 0 , 0 , null);
                    g.dispose();
                } else {
                    String message;
                    if (configVersion == FSUtils.GameVersion.FS19) {
                        message = getLocaleString("dialog_mapimage_incorrect_size") + "\n\n" + getLocaleString("dialog_mapimage_incorrect_size_fs19");
                    } else if (configVersion == FSUtils.GameVersion.FS22) {
                        message = getLocaleString("dialog_mapimage_incorrect_size") + "\n\n" + getLocaleString("dialog_mapimage_incorrect_size_fs22");
                    } else {
                        message = getLocaleString("dialog_mapimage_incorrect_size");
                    }
                    LOG.info(message);
                    JOptionPane.showConfirmDialog(editor, message, "AutoDriveEditor", JOptionPane.DEFAULT_OPTION, JOptionPane.ERROR_MESSAGE);
                    return false;
                }
            } else {
                // actually draw the image and dispose of the graphics context that is no longer needed
                mapPanelImage = getNewBufferImage(image.getWidth(), image.getHeight(), Transparency.OPAQUE);
                Graphics2D g2d = (Graphics2D) mapPanelImage.getGraphics();
                g2d.drawImage(image, 0, 0, null);
                g2d.dispose();
            }
            return true;
        } else {
            LOG.info("## setMapPanelImage() ## image = null");
            return false;
        }
    }

    public static class EditorImages {
        private final BufferedImage mapPanelImage;
        private BufferedImage heightMapImage;
        private BufferedImage pdaImage;
        private float heightMapScaleFactor;
        private float heightMapUnitsPerPixel;
        private BufferedImage heightMapImage16bit;
        private DataBufferUShort heightMapDataBuffer;
        private short[] heightMapPixelData;

        public EditorImages() {
            this.mapPanelImage = getNewBufferImage(2048, 2048, Transparency.OPAQUE);
            this.heightMapImage = null;
            this.pdaImage = null;
            this.heightMapScaleFactor = 1;
            this.heightMapUnitsPerPixel = 2;
        }

        public boolean setMapPanelImage(BufferedImage image, boolean scaleToCorrectSize) {
            if (image != null) {
                Graphics2D g = (Graphics2D) this.mapPanelImage.getGraphics();
                LOG.info("New Image size {} x {}", image.getWidth(), image.getHeight());
                if (image.getWidth() != 2048 || image.getHeight() != 2048) {
                    if (scaleToCorrectSize) {
                        LOG.info("Scaling image to required size 2048 x 2048");
                        //Image tempImage = image.getScaledInstance(2048, 2048, Image.SCALE_DEFAULT);
                        g.drawImage(image.getScaledInstance(2048, 2048, Image.SCALE_DEFAULT), 0, 0, null);
                    } else {
                        String message;
                        if (configVersion == FSUtils.GameVersion.FS19) {
                            message = getLocaleString("dialog_mapimage_incorrect_size") + "\n\n" + getLocaleString("dialog_mapimage_incorrect_size_fs19");
                        } else if (configVersion == FSUtils.GameVersion.FS22) {
                            message = getLocaleString("dialog_mapimage_incorrect_size") + "\n\n" + getLocaleString("dialog_mapimage_incorrect_size_fs22");
                        } else {
                            message = getLocaleString("dialog_mapimage_incorrect_size");
                        }
                        LOG.info(message);
                        JOptionPane.showConfirmDialog(editor, message, "AutoDriveEditor", JOptionPane.DEFAULT_OPTION, JOptionPane.ERROR_MESSAGE);
                        return false;
                    }
                } else {
                    g.drawImage(image, 0, 0, null);
                }
                g.dispose();
                return true;
            } else {
                LOG.info("## setMapPanelImage() ## image = null");
                return false;
            }
        }

        public BufferedImage getMapPanelImage() {
            return this.mapPanelImage;
        }
    }
}
