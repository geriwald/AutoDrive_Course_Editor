package AutoDriveEditor.GUI.RenderThreads;

import org.junit.Test;

import static AutoDriveEditor.GUI.RenderThreads.ParkingBadge.onNode;
import static org.junit.Assert.*;

public class ParkingBadgeTest {

    @Test
    public void aHoveredParkDestinationPaintsNoBadgeOverItsNode() {
        // the hover box header carries the P, so the node dot stays clear
        assertFalse(onNode(true, false, true));
    }

    @Test
    public void anUnlabelledParkDestinationKeepsItsBadgeOnTheNode() {
        assertTrue(onNode(true, false, false));
    }

    @Test
    public void aLabelledParkDestinationCarriesTheBadgeInItsLabel() {
        assertFalse(onNode(true, true, false));
    }

    @Test
    public void aNodeThatIsNotAParkDestinationHasNoBadge() {
        assertFalse(onNode(false, false, false));
        assertFalse(onNode(false, false, true));
    }
}
