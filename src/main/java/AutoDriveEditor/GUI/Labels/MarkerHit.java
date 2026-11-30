package AutoDriveEditor.GUI.Labels;

import java.awt.geom.Rectangle2D;

/** Screen areas of one destination marker drawn in the last frame: its pin and its name label. */
public final class MarkerHit<T> {
    final T target;
    final Rectangle2D pin;
    Rectangle2D label;

    public MarkerHit(T target, Rectangle2D pin) {
        this.target = target;
        this.pin = pin;
    }

    public void setLabel(Rectangle2D label) { this.label = label; }

    public Rectangle2D getLabel() { return label; }
}
