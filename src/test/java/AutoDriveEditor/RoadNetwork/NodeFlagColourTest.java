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
    public void aLinkIsSecondaryWhenOneOfItsNodesIs() {
        // fork display rule: either end, for one-way, two-way and reverse alike
        assertEquals(colourConnectRegular, ConnectionDrawThread.regularColour(0, 2));
        assertEquals(colourConnectSubprio, ConnectionDrawThread.regularColour(1, 0));
        assertEquals(colourConnectSubprio, ConnectionDrawThread.regularColour(0, 3));
        assertEquals(colourConnectDual, ConnectionDrawThread.dualColour(2, 0));
        assertEquals(colourConnectDualSubprio, ConnectionDrawThread.dualColour(0, 3));
        assertEquals(colourConnectReverse, ConnectionDrawThread.reverseColour(2, 4));
        assertEquals(colourConnectReverseSubprio, ConnectionDrawThread.reverseColour(0, 1));
        assertEquals(colourConnectReverseSubprio, ConnectionDrawThread.reverseColour(3, 0));
    }

    @Test
    public void previewColourUsesTheSameRule() {
        MapNode a = node(1, 0), b = node(2, 3);
        assertEquals(colourConnectSubprio, BaseButton.getConnectionColour(a, b, Connection.ConnectionType.REGULAR));
        assertEquals(colourConnectReverseSubprio, BaseButton.getConnectionColour(a, b, Connection.ConnectionType.REVERSE));
        assertEquals(colourConnectRegular, BaseButton.getConnectionColour(node(3, 2), node(4, 0), Connection.ConnectionType.REGULAR));
    }

    @Test
    public void connectionTypeAndColourReadTheSubprioBit() {
        for (int flag = 0; flag <= 3; flag++) {
            MapNode[] n = oneWay(flag);
            boolean sub = (flag & 1) != 0;
            assertEquals("flag " + flag, sub ? Connection.ConnectionType.SUBPRIO : Connection.ConnectionType.REGULAR, RoadMap.getConnection(n[0], n[1]));
        }
    }
}
