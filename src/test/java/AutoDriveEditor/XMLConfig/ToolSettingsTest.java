package AutoDriveEditor.XMLConfig;

import AutoDriveEditor.RoadNetwork.LinkType;
import org.junit.After;
import org.junit.Before;
import org.junit.Test;
import org.w3c.dom.Document;
import org.w3c.dom.Element;

import javax.xml.parsers.DocumentBuilderFactory;
import java.io.ByteArrayInputStream;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;

import static AutoDriveEditor.XMLConfig.ToolSettings.NodeType.*;
import static AutoDriveEditor.XMLConfig.ToolSettings.Shape.*;
import static org.junit.Assert.*;

/** The Tool panel's shared settings and the migration of the old curve keys (spec section 9). */
public class ToolSettingsTest {

    private ToolSettings.NodeType nodeType;
    private LinkType linkType;
    private ToolSettings.Shape shape;
    private double spacing;
    private int targetSpeed;
    private double deformRadius;
    private AutoDriveEditor.RoadNetwork.Falloff deformFalloff;
    private boolean deformResample;

    @Before
    public void save() {
        nodeType = ToolSettings.getNodeType();
        linkType = ToolSettings.getLinkType();
        shape = ToolSettings.getShape();
        spacing = EditorXML.linearLineNodeDistance;
        targetSpeed = ToolSettings.getTargetSpeed();
        deformRadius = ToolSettings.getDeformRadius();
        deformFalloff = ToolSettings.getDeformFalloff();
        deformResample = ToolSettings.isDeformResample();
    }

    @After
    public void restore() {
        ToolSettings.setNodeType(nodeType);
        ToolSettings.setLinkType(linkType);
        ToolSettings.setShape(shape);
        EditorXML.linearLineNodeDistance = spacing;
        ToolSettings.setTargetSpeed(targetSpeed);
        ToolSettings.setDeformRadius(deformRadius);
        ToolSettings.setDeformFalloff(deformFalloff);
        ToolSettings.setDeformResample(deformResample);
    }

    // ---- the Deform tool (spec 2026-12-01-path-deform-tool, 4.2)

    @Test
    public void theDeformDefaultsAreTwentyFiveMetresSmoothAndResample() throws Exception {
        ToolSettings.setDeformRadius(80);
        ToolSettings.setDeformFalloff(AutoDriveEditor.RoadNetwork.Falloff.SHARP);
        ToolSettings.setDeformResample(false);
        ToolSettings.read(root(""));
        assertEquals(25, ToolSettings.getDeformRadius(), 0);
        assertEquals(AutoDriveEditor.RoadNetwork.Falloff.SMOOTH, ToolSettings.getDeformFalloff());
        assertTrue(ToolSettings.isDeformResample());
    }

    @Test
    public void theDeformSettingsRoundTripAndTheRadiusIsClamped() throws Exception {
        ToolSettings.setDeformRadius(63.5);
        ToolSettings.setDeformFalloff(AutoDriveEditor.RoadNetwork.Falloff.LINEAR);
        ToolSettings.setDeformResample(false);
        Document doc = DocumentBuilderFactory.newInstance().newDocumentBuilder().newDocument();
        Element r = doc.createElement("EditorConfig");
        doc.appendChild(r);
        ToolSettings.write(doc, r);
        ToolSettings.read(root(""));
        ToolSettings.read(r);
        assertEquals(63.5, ToolSettings.getDeformRadius(), 1e-3);
        assertEquals(AutoDriveEditor.RoadNetwork.Falloff.LINEAR, ToolSettings.getDeformFalloff());
        assertFalse(ToolSettings.isDeformResample());
        ToolSettings.setDeformRadius(1000);
        assertEquals(200, ToolSettings.getDeformRadius(), 0);
        ToolSettings.setDeformRadius(0);
        assertEquals(2, ToolSettings.getDeformRadius(), 0);
    }

    @Test
    public void theTargetSpeedIsFiftyForAProfileWithoutTheKey() throws Exception {
        ToolSettings.setTargetSpeed(20);
        ToolSettings.read(root(""));
        assertEquals(50, ToolSettings.getTargetSpeed());
    }

    @Test
    public void theTargetSpeedRoundTrips() throws Exception {
        for (int kmh : new int[]{0, 60, 40, 20}) {
            ToolSettings.setTargetSpeed(kmh);
            Document doc = DocumentBuilderFactory.newInstance().newDocumentBuilder().newDocument();
            Element r = doc.createElement("EditorConfig");
            doc.appendChild(r);
            ToolSettings.write(doc, r);
            ToolSettings.setTargetSpeed(50);
            ToolSettings.read(r);
            assertEquals(kmh, ToolSettings.getTargetSpeed());
        }
    }

    @Test
    public void changingTheTargetSpeedTellsTheListeners() {
        List<String> heard = new ArrayList<>();
        Runnable l = () -> heard.add("x");
        ToolSettings.addListener(l);
        try {
            ToolSettings.setTargetSpeed(ToolSettings.getTargetSpeed() == 30 ? 40 : 30);
            assertEquals(1, heard.size());
        } finally {
            ToolSettings.removeListener(l);
        }
    }

    private static Element root(String body) throws Exception {
        String xml = "<EditorConfig>" + body + "</EditorConfig>";
        return DocumentBuilderFactory.newInstance().newDocumentBuilder()
                .parse(new ByteArrayInputStream(xml.getBytes(StandardCharsets.UTF_8))).getDocumentElement();
    }

    private static Element fixture() throws Exception {
        try (InputStream in = ToolSettingsTest.class.getResourceAsStream("/config-fixtures/EditorConfig-all-height-fixes.xml")) {
            return DocumentBuilderFactory.newInstance().newDocumentBuilder().parse(in).getDocumentElement();
        }
    }

    @Test
    public void defaultsAreMainOneWayStraight() throws Exception {
        ToolSettings.read(root(""));
        assertEquals(MAIN, ToolSettings.getNodeType());
        assertEquals(LinkType.ONE_WAY, ToolSettings.getLinkType());
        assertEquals(STRAIGHT, ToolSettings.getShape());
    }

    @Test
    public void theOldCurveDefaultsSeedTheNewKeysOfAnOlderProfile() throws Exception {
        ToolSettings.read(fixture());
        assertEquals(SECONDARY, ToolSettings.getNodeType());
        assertEquals(LinkType.TWO_WAY, ToolSettings.getLinkType());
        assertEquals(STRAIGHT, ToolSettings.getShape());
    }

    @Test
    public void everyOldConnectionTypeMapsToItsLinkType() throws Exception {
        String[][] cases = {{"REGULAR", "ONE_WAY"}, {"DUAL", "TWO_WAY"}, {"REVERSE", "REVERSE"}, {"SUBPRIO", "ONE_WAY"}};
        for (String[] c : cases) {
            ToolSettings.read(root("<CurveDefaultConnection>" + c[0] + "</CurveDefaultConnection>"));
            assertEquals(c[0], LinkType.valueOf(c[1]), ToolSettings.getLinkType());
        }
        ToolSettings.read(root("<CurveNodeDefaultPriority>0</CurveNodeDefaultPriority>"));
        assertEquals(MAIN, ToolSettings.getNodeType());
    }

    @Test
    public void theNewKeysWinOverTheOldOnes() throws Exception {
        ToolSettings.read(root("<CurveNodeDefaultPriority>1</CurveNodeDefaultPriority><ToolNodeType>MAIN</ToolNodeType>"
                + "<CurveDefaultConnection>DUAL</CurveDefaultConnection><ToolLinkType>REVERSE_PLUS_ONE_WAY</ToolLinkType>"
                + "<ToolLinkShape>CURVE</ToolLinkShape>"));
        assertEquals(MAIN, ToolSettings.getNodeType());
        assertEquals(LinkType.REVERSE_PLUS_ONE_WAY, ToolSettings.getLinkType());
        assertEquals(CURVE, ToolSettings.getShape());
    }

    @Test
    public void onlyTheNewKeysAreWritten() throws Exception {
        ToolSettings.setNodeType(SECONDARY);
        ToolSettings.setLinkType(LinkType.REVERSE);
        ToolSettings.setShape(CURVE);
        Document doc = DocumentBuilderFactory.newInstance().newDocumentBuilder().newDocument();
        Element r = doc.createElement("EditorConfig");
        doc.appendChild(r);
        ToolSettings.write(doc, r);
        ToolSettings.setNodeType(MAIN);
        ToolSettings.read(r);
        assertEquals(SECONDARY, ToolSettings.getNodeType());
        assertEquals(LinkType.REVERSE, ToolSettings.getLinkType());
        assertEquals(CURVE, ToolSettings.getShape());
        assertEquals(0, r.getElementsByTagName("CurveNodeDefaultPriority").getLength());
        assertEquals(0, r.getElementsByTagName("CurveDefaultConnection").getLength());
    }

    @Test
    public void theSavedConfigNoLongerHoldsTheRemovedCurveAndLineKeys() throws Exception {
        Element r = EditorXML.buildConfigDocument().getDocumentElement();
        for (String removed : new String[]{"CreateLinearLineEndNode", "CurveSliderMaximum", "CurveSliderDefault", "CurveNodeDefaultPriority", "CurveDefaultConnection"}) {
            assertEquals(removed, 0, r.getElementsByTagName(removed).getLength());
        }
        for (String kept : new String[]{"ToolNodeType", "ToolLinkType", "ToolLinkShape", "LinearLineNodeDistance", "NumControlPoints"}) {
            assertEquals(kept, 1, r.getElementsByTagName(kept).getLength());
        }
    }

    @Test
    public void listenersHearEveryChangeIncludingTheSpacing() {
        List<String> heard = new ArrayList<>();
        Runnable l = () -> heard.add("x");
        ToolSettings.addListener(l);
        try {
            ToolSettings.setNodeType(ToolSettings.getNodeType() == MAIN ? SECONDARY : MAIN);
            ToolSettings.setLinkType(ToolSettings.getLinkType() == LinkType.TWO_WAY ? LinkType.REVERSE : LinkType.TWO_WAY);
            ToolSettings.setShape(ToolSettings.getShape() == CURVE ? STRAIGHT : CURVE);
            ToolSettings.setSpacing(99);
            assertEquals(12.0, EditorXML.linearLineNodeDistance, 1e-9);
            assertEquals(4, heard.size());
        } finally {
            ToolSettings.removeListener(l);
        }
    }

    @Test
    public void theNodeTypeGivesTheNodeFlag() {
        assertEquals(AutoDriveEditor.RoadNetwork.MapNode.NODE_FLAG_REGULAR, MAIN.flag());
        assertEquals(AutoDriveEditor.RoadNetwork.MapNode.NODE_FLAG_SUBPRIO, SECONDARY.flag());
    }

    @Test
    public void theManoeuvreSettingsDefaultAndRoundTrip() throws Exception {
        ToolSettings.NodeType savedType = ToolSettings.getManoeuvreNodeType();
        AutoDriveEditor.Classes.Manoeuvres.ManoeuvreVehicle savedVehicle = ToolSettings.getManoeuvreVehicle();
        try {
            ToolSettings.read(root(""));
            assertEquals(SECONDARY, ToolSettings.getManoeuvreNodeType());
            assertEquals(AutoDriveEditor.Classes.Manoeuvres.ManoeuvreVehicle.TRACTOR, ToolSettings.getManoeuvreVehicle());
            ToolSettings.setManoeuvreNodeType(MAIN);
            ToolSettings.setManoeuvreVehicle(AutoDriveEditor.Classes.Manoeuvres.ManoeuvreVehicle.TRUCK_TRAILER);
            Document doc = DocumentBuilderFactory.newInstance().newDocumentBuilder().newDocument();
            Element r = doc.createElement("EditorConfig");
            doc.appendChild(r);
            ToolSettings.write(doc, r);
            ToolSettings.read(root(""));
            ToolSettings.read(r);
            assertEquals(MAIN, ToolSettings.getManoeuvreNodeType());
            assertEquals(AutoDriveEditor.Classes.Manoeuvres.ManoeuvreVehicle.TRUCK_TRAILER, ToolSettings.getManoeuvreVehicle());
        } finally {
            ToolSettings.setManoeuvreNodeType(savedType);
            ToolSettings.setManoeuvreVehicle(savedVehicle);
        }
    }
}
