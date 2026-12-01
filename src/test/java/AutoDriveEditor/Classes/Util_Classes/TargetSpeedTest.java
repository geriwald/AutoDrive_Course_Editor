package AutoDriveEditor.Classes.Util_Classes;

import org.junit.Test;

import static org.junit.Assert.*;

public class TargetSpeedTest {

    @Test
    public void noLimitKeepsEveryTurnUnderAutoDrivesFiveDegrees() {
        assertEquals(5.0, TargetSpeed.maxTurnDegrees(TargetSpeed.NO_LIMIT), 1e-9);
    }

    @Test
    public void theTurnIsTheInverseOfAutoDrivesCornerSpeed() {
        // AutoDrive: 5 to 30 degrees -> 60 down to 12 km/h, linear
        assertEquals(5.0, TargetSpeed.maxTurnDegrees(60), 1e-9);
        assertEquals(5 + 25 * (1 - 38 / 48.0), TargetSpeed.maxTurnDegrees(50), 1e-9);
        assertEquals(10.21, TargetSpeed.maxTurnDegrees(50), 0.01);
        assertEquals(15.42, TargetSpeed.maxTurnDegrees(40), 0.01);
        assertEquals(30.0, TargetSpeed.maxTurnDegrees(12), 1e-9);
        assertEquals("12 km/h and below: up to 30 degrees", 30.0, TargetSpeed.maxTurnDegrees(5), 1e-9);
    }

    @Test
    public void theChoicesAreNoLimitThenSixtyDownToTwenty() {
        assertArrayEquals(new int[]{0, 60, 50, 40, 30, 20}, TargetSpeed.CHOICES);
        assertEquals(50, TargetSpeed.DEFAULT);
    }

    @Test
    public void aSavedValueTakesTheNearestChoice() {
        assertEquals(50, TargetSpeed.snap(50));
        assertEquals(40, TargetSpeed.snap(43));
        assertEquals(20, TargetSpeed.snap(3));
        assertEquals(60, TargetSpeed.snap(200));
        assertEquals(TargetSpeed.NO_LIMIT, TargetSpeed.snap(0));
        assertEquals(TargetSpeed.NO_LIMIT, TargetSpeed.snap(-1));
    }
}
