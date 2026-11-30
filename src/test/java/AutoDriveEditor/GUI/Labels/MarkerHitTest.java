package AutoDriveEditor.GUI.Labels;

import org.junit.Test;

import java.awt.geom.Rectangle2D;
import java.util.ArrayList;
import java.util.List;

import static AutoDriveEditor.GUI.Labels.MapLabelLayout.*;
import static org.junit.Assert.*;

public class MarkerHitTest {

    private static final double EPS = 1e-9;

    @Test
    public void pinHitBoxCoversThePinFromItsHeadToItsTip() {
        Rectangle2D r = pinHitBounds(100, 50, 25);
        assertEquals(100, r.getCenterX(), EPS);
        assertEquals(50 + 25 * PIN_TIP_RATIO, r.getMaxY(), EPS);
        assertTrue("the box covers the pin head", r.contains(100, 50 - 8));
        assertFalse("the box is narrower than the icon", r.contains(100 - 12, 50));
    }

    @Test
    public void clickOnAPinFindsItsMarker() {
        List<MarkerHit<String>> hits = new ArrayList<>();
        hits.add(new MarkerHit<>("Garage 1", pinHitBounds(100, 50, 25)));
        assertEquals("Garage 1", markerAt(hits, 100, 48));
    }

    @Test
    public void clickOnALabelFindsItsMarker() {
        List<MarkerHit<String>> hits = new ArrayList<>();
        MarkerHit<String> hit = new MarkerHit<>("Garage 1", pinHitBounds(100, 50, 25));
        hit.setLabel(new Rectangle2D.Double(111, 42, 60, 16));
        hits.add(hit);
        assertEquals("Garage 1", markerAt(hits, 150, 50));
    }

    @Test
    public void clickOutsideEveryMarkerFindsNothing() {
        List<MarkerHit<String>> hits = new ArrayList<>();
        MarkerHit<String> hit = new MarkerHit<>("Garage 1", pinHitBounds(100, 50, 25));
        hit.setLabel(new Rectangle2D.Double(111, 42, 60, 16));
        hits.add(hit);
        assertNull(markerAt(hits, 300, 300));
        assertNull(markerAt(new ArrayList<MarkerHit<String>>(), 100, 48));
    }

    @Test
    public void markerWithoutPinCanStillBeHitByItsLabel() {
        List<MarkerHit<String>> hits = new ArrayList<>();
        MarkerHit<String> hit = new MarkerHit<>("Garage 1", null);
        hit.setLabel(new Rectangle2D.Double(10, 10, 50, 16));
        hits.add(hit);
        assertEquals("Garage 1", markerAt(hits, 20, 15));
    }

    @Test
    public void theLastDrawnMarkerWinsWhenTheyOverlap() {
        List<MarkerHit<String>> hits = new ArrayList<>();
        hits.add(new MarkerHit<>("below", pinHitBounds(100, 50, 25)));
        hits.add(new MarkerHit<>("above", pinHitBounds(102, 50, 25)));
        assertEquals("above", markerAt(hits, 101, 48));
    }
}
