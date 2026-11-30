package AutoDriveEditor.Classes.Session;

/**
 * The map view of one config file: zoom level and the view centre, expressed as
 * a fraction (0..1) of the map image width and height, as used by MapPanel.
 */
public final class FileView {
    public final double zoom;
    public final double centreX;
    public final double centreY;

    public FileView(double zoom, double centreX, double centreY) {
        this.zoom = zoom;
        this.centreX = centreX;
        this.centreY = centreY;
    }
}
