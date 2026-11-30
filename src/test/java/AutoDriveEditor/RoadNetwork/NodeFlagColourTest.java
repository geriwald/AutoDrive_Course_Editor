package AutoDriveEditor.RoadNetwork;

import AutoDriveEditor.GUI.Buttons.BaseButton;
import AutoDriveEditor.GUI.RenderThreads.ConnectionDrawThread;
import org.junit.Test;

import static AutoDriveEditor.XMLConfig.EditorXML.*;
import static org.junit.Assert.*;

/**
 * A link is secondary when it leads into a secondary node, like AutoDrive's route cost
 * (PathCalculation.lua: the x20 factor applies when entering a subprio node); a two-way
 * link leads into both of its nodes, so it is secondary when either node is.
 */
public class NodeFlagColourTest {

    private static MapNode node(int id, int flag) {
        return new MapNode(id, id * 10, 0, 0, flag, false);
    }

    private static MapNode[] oneWay(int startFlag, int endFlag) {
        MapNode a = node(1, startFlag), b = node(2, endFlag);
        a.outgoing.add(b);
        b.incoming.add(a);
        return new MapNode[]{a, b};
    }

    private static MapNode[] twoWay(int startFlag, int endFlag) {
        MapNode a = node(1, startFlag), b = node(2, endFlag);
        a.outgoing.add(b);
        b.incoming.add(a);
        b.outgoing.add(a);
        a.incoming.add(b);
        return new MapNode[]{a, b};
    }

    @Test
    public void mapColoursFollowTheTargetNodeSubprioBit() {
        assertEquals(colourConnectRegular, ConnectionDrawThread.regularColour(0));
        assertEquals(colourConnectSubprio, ConnectionDrawThread.regularColour(1));
        assertEquals(colourConnectRegular, ConnectionDrawThread.regularColour(2));
        assertEquals(colourConnectSubprio, ConnectionDrawThread.regularColour(3));
        assertEquals(colourConnectDual, ConnectionDrawThread.dualColour(2, 0));
        assertEquals(colourConnectDualSubprio, ConnectionDrawThread.dualColour(3, 0));
        assertEquals(colourConnectDualSubprio, ConnectionDrawThread.dualColour(0, 1));
        assertEquals(colourConnectReverse, ConnectionDrawThread.reverseColour(2));
        assertEquals(colourConnectReverseSubprio, ConnectionDrawThread.reverseColour(3));
    }

    @Test
    public void aOneWayLinkIsSecondaryWhenItLeadsIntoASecondaryNode() {
        for (int start = 0; start <= 3; start++) {
            for (int end = 0; end <= 3; end++) {
                MapNode[] n = oneWay(start, end);
                boolean sub = (end & 1) != 0;
                Connection.ConnectionType type = RoadMap.getConnection(n[0], n[1]);
                assertEquals(start + ">" + end, sub ? Connection.ConnectionType.SUBPRIO : Connection.ConnectionType.REGULAR, type);
                assertEquals(start + ">" + end, sub ? colourConnectSubprio : colourConnectRegular,
                        BaseButton.getConnectionColour(n[0], n[1], type));
                assertEquals(start + ">" + end, sub ? colourConnectSubprio : colourConnectRegular,
                        new Connection(n[0], n[1], type).getColor());
            }
        }
    }

    @Test
    public void aTwoWayLinkIsSecondaryWhenEitherNodeIs() {
        // both ends of a two-way link are destinations, so either secondary node makes it secondary
        MapNode[] n = twoWay(0, 3);
        assertEquals(colourConnectDualSubprio, new Connection(n[0], n[1], Connection.ConnectionType.DUAL).getColor());
        assertEquals(colourConnectDualSubprio, new Connection(n[1], n[0], Connection.ConnectionType.DUAL).getColor());
        assertEquals(colourConnectDualSubprio, BaseButton.getConnectionColour(n[0], n[1], Connection.ConnectionType.DUAL));
        MapNode[] plain = twoWay(2, 0);
        assertEquals(colourConnectDual, BaseButton.getConnectionColour(plain[0], plain[1], Connection.ConnectionType.DUAL));
    }
}
