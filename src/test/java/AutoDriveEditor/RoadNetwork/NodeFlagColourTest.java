package AutoDriveEditor.RoadNetwork;

import AutoDriveEditor.GUI.Buttons.BaseButton;
import AutoDriveEditor.GUI.RenderThreads.ConnectionDrawThread;
import org.junit.Test;

import static AutoDriveEditor.XMLConfig.EditorXML.*;
import static org.junit.Assert.*;

public class NodeFlagColourTest {

    private static MapNode node(int id, int flag) {
        return new MapNode(id, id * 10, 0, 0, flag, false);
    }

    private static MapNode[] oneWay(int startFlag) {
        MapNode a = node(1, startFlag), b = node(2, 0);
        a.outgoing.add(b);
        b.incoming.add(a);
        return new MapNode[]{a, b};
    }

    @Test
    public void mapLinkColoursFollowTheSubprioBitOnly() {
        assertEquals(colourConnectRegular, ConnectionDrawThread.regularColour(0));
        assertEquals(colourConnectSubprio, ConnectionDrawThread.regularColour(1));
        assertEquals(colourConnectRegular, ConnectionDrawThread.regularColour(2));
        assertEquals(colourConnectSubprio, ConnectionDrawThread.regularColour(3));
        assertEquals(colourConnectDual, ConnectionDrawThread.dualColour(2, 0));
        assertEquals(colourConnectDualSubprio, ConnectionDrawThread.dualColour(0, 3));
        assertEquals(colourConnectReverse, ConnectionDrawThread.reverseColour(2));
        assertEquals(colourConnectReverseSubprio, ConnectionDrawThread.reverseColour(3));
    }

    @Test
    public void connectionTypeAndColourReadTheSubprioBit() {
        for (int flag = 0; flag <= 3; flag++) {
            MapNode[] n = oneWay(flag);
            boolean sub = (flag & 1) != 0;
            assertEquals("flag " + flag, sub ? Connection.ConnectionType.SUBPRIO : Connection.ConnectionType.REGULAR, RoadMap.getConnection(n[0], n[1]));
            assertEquals("flag " + flag, sub ? colourConnectSubprio : colourConnectRegular,
                    BaseButton.getConnectionColour(n[0], n[1], Connection.ConnectionType.REGULAR));
        }
    }
}
