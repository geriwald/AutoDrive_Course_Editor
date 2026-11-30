package AutoDriveEditor.RoadNetwork;

import AutoDriveEditor.GUI.Buttons.BaseButton;
import AutoDriveEditor.GUI.RenderThreads.ConnectionDrawThread;
import org.junit.Test;

import static AutoDriveEditor.XMLConfig.EditorXML.*;
import static org.junit.Assert.*;

/**
 * A link is secondary when it leads into a secondary node, like AutoDrive's route cost
 * (PathCalculation.lua: the x20 factor applies when entering a subprio node).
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
        assertEquals(colourConnectDual, ConnectionDrawThread.dualColour(2));
        assertEquals(colourConnectDualSubprio, ConnectionDrawThread.dualColour(3));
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
    public void aTwoWayLinkIsColouredHalfByHalfByEachTarget() {
        MapNode[] n = twoWay(0, 3);
        Connection c = new Connection(n[0], n[1], Connection.ConnectionType.DUAL);
        assertEquals("half next to the secondary end node", colourConnectDualSubprio, c.getColor());
        assertEquals("half next to the normal start node", colourConnectDual, c.getStartColor());
    }

    @Test
    public void aDualHalfStartsInTheMiddleOfTheLink() {
        assertArrayEquals(new double[]{50, 20}, ConnectionDrawThread.dualHalfStart(0, 0, 100, 40), 1e-9);
    }
}
