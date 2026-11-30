package AutoDriveEditor.RoadNetwork;

import org.junit.Test;

import static AutoDriveEditor.RoadNetwork.MapNode.*;
import static org.junit.Assert.*;

public class NodeFlagBitsTest {

    // AutoDrive.lua: FLAG_SUBPRIO = 1, FLAG_TRAFFIC_SYSTEM = 2, FLAG_TRAFFIC_SYSTEM_CONNECTION = 4, FLAG_FIELD_POINT = 8

    @Test
    public void onlyTheFirstBitMeansSubprio() {
        assertFalse(isSubprio(0));
        assertTrue(isSubprio(1));
        assertFalse(isSubprio(2));
        assertTrue(isSubprio(3));
        assertFalse(isSubprio(4));
        assertTrue(isSubprio(5));
        assertTrue(isSubprio(9));
    }

    @Test
    public void editorOnlyNodesAreNeverSubprio() {
        assertFalse(isSubprio(NODE_FLAG_SPECIAL_NODE));
        assertFalse(isSubprio(NODE_FLAG_ROTATION_NODE));
        assertFalse(isSubprio(NODE_FLAG_CONTROL_NODE));
    }

    @Test
    public void togglingPriorityFlipsOnlyTheFirstBit() {
        assertEquals(1, toggleSubprio(0));
        assertEquals(0, toggleSubprio(1));
        assertEquals(3, toggleSubprio(2));
        assertEquals(2, toggleSubprio(3));
        assertEquals(13, toggleSubprio(12));
    }

    @Test
    public void setPriorityKeepsTheOtherBits() {
        assertEquals(3, withSubprio(2, true));
        assertEquals(2, withSubprio(3, false));
        assertEquals(1, withSubprio(1, true));
        assertEquals(0, withSubprio(0, false));
    }
}
