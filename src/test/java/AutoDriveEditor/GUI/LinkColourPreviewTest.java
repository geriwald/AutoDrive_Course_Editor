package AutoDriveEditor.GUI;

import AutoDriveEditor.GUI.Buttons.Toolbar.Nodes.LinkButton;
import AutoDriveEditor.GUI.Speed.MapColours;
import AutoDriveEditor.GUI.Speed.MapColours.Links;
import AutoDriveEditor.GUI.Speed.SpeedRamp;
import AutoDriveEditor.RoadNetwork.LinkType;
import AutoDriveEditor.RoadNetwork.MapNode;
import org.junit.After;
import org.junit.Before;
import org.junit.Test;

import static AutoDriveEditor.XMLConfig.EditorXML.*;
import static org.junit.Assert.*;

/** A pending Link tool path draws its links in the Links mode of the Map colours menu. */
public class LinkColourPreviewTest {

    private Links saved;

    @Before
    public void save() { saved = MapColours.links(); }

    @After
    public void restore() { MapColours.setLinks(saved); }

    // a corner of 90 degrees at the middle node
    private static final double[] TURNS = {0, 90, 0};

    @Test
    public void directionKeepsTheLinkTypeColour() {
        MapColours.setLinks(Links.DIRECTION);
        assertEquals(colourConnectRegular, LinkButton.previewLinkColour(LinkType.ONE_WAY, MapNode.NODE_FLAG_REGULAR, TURNS, 0));
        assertEquals(colourConnectDual, LinkButton.previewLinkColour(LinkType.TWO_WAY, MapNode.NODE_FLAG_REGULAR, TURNS, 0));
    }

    @Test
    public void priorityFollowsTheNodeTypeBeingDrawn() {
        MapColours.setLinks(Links.PRIORITY);
        assertEquals(MapColours.PRIORITY_MAIN, LinkButton.previewLinkColour(LinkType.ONE_WAY, MapNode.NODE_FLAG_REGULAR, TURNS, 0));
        assertEquals(MapColours.PRIORITY_SECONDARY, LinkButton.previewLinkColour(LinkType.TWO_WAY, MapNode.NODE_FLAG_SUBPRIO, TURNS, 1));
    }

    @Test
    public void speedTakesTheSlowerPreviewEnd() {
        MapColours.setLinks(Links.SPEED);
        assertEquals(SpeedRamp.colourOf(3), LinkButton.previewLinkColour(LinkType.ONE_WAY, MapNode.NODE_FLAG_REGULAR, TURNS, 0));
        assertEquals(SpeedRamp.colourOf(3), LinkButton.previewLinkColour(LinkType.ONE_WAY, MapNode.NODE_FLAG_REGULAR, TURNS, 1));
        assertEquals(SpeedRamp.NO_LIMIT, LinkButton.previewLinkColour(LinkType.ONE_WAY, MapNode.NODE_FLAG_REGULAR, new double[]{0, 0, 0}, 0));
        // no speeds measured: the link type colour
        assertEquals(colourConnectRegular, LinkButton.previewLinkColour(LinkType.ONE_WAY, MapNode.NODE_FLAG_REGULAR, null, 0));
    }
}
