package AutoDriveEditor.GUI.Speed;

import org.junit.Test;

import java.awt.*;

import static org.junit.Assert.*;

/** The speed view's colours: a sequential ramp from 60 down to 3 km/h, and a neutral for no limit. */
public class SpeedRampTest {

    // CIE L* of an sRGB colour: the lightness a colour-blind reader still sees
    private static double lightness(Color c) {
        double y = 0.2126 * lin(c.getRed()) + 0.7152 * lin(c.getGreen()) + 0.0722 * lin(c.getBlue());
        return y > 216.0 / 24389 ? 116 * Math.cbrt(y) - 16 : y * 24389.0 / 27;
    }

    private static double lin(int v) {
        double s = v / 255.0;
        return s <= 0.04045 ? s / 12.92 : Math.pow((s + 0.055) / 1.055, 2.4);
    }

    @Test
    public void noLimitIsTheNeutralColour() {
        assertEquals(SpeedRamp.NO_LIMIT, SpeedRamp.colourOf(Double.POSITIVE_INFINITY));
    }

    @Test
    public void theTicksHaveTheirStopColours() {
        assertEquals(new Color(0xFED976), SpeedRamp.colourOf(60));
        assertEquals(new Color(0xE31A1C), SpeedRamp.colourOf(12));
        assertEquals(new Color(0x800026), SpeedRamp.colourOf(3));
        // the ticks the legend shows
        assertArrayEquals(new int[]{60, 48, 36, 24, 12, 3}, SpeedRamp.TICKS);
    }

    @Test
    public void slowerIsAlwaysDarker() {
        // a sequential ramp: lightness alone orders the speeds, whatever the colour vision
        double previous = Double.MAX_VALUE;
        for (double kmh = 60; kmh >= 12; kmh -= 0.5) {
            double l = lightness(SpeedRamp.colourOf(kmh));
            assertTrue("at " + kmh + " km/h", l < previous);
            previous = l;
        }
        assertTrue(lightness(SpeedRamp.colourOf(3)) < lightness(SpeedRamp.colourOf(12)) - 15);
    }

    @Test
    public void inBetweenSpeedsBlendTheirStops() {
        Color c = SpeedRamp.colourOf(54);
        Color a = SpeedRamp.colourOf(60), b = SpeedRamp.colourOf(48);
        assertEquals((a.getGreen() + b.getGreen()) / 2.0, c.getGreen(), 1);
    }

    @Test
    public void theNeutralIsCoolAndTheRampWarm() {
        // blue against yellow to red: the opposition red-green colour blindness keeps
        Color n = SpeedRamp.NO_LIMIT;
        assertTrue(n.getBlue() > n.getRed());
        for (int t : SpeedRamp.TICKS) {
            Color c = SpeedRamp.colourOf(t);
            assertTrue(t + " km/h", c.getRed() > c.getBlue());
        }
    }

    @Test
    public void theSpeedTextRoundsToWholeKmh() {
        assertEquals("50", SpeedRamp.kmhText(50.4));
        assertEquals("3", SpeedRamp.kmhText(3));
    }
}
