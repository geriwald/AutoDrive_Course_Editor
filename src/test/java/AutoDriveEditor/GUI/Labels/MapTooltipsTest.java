package AutoDriveEditor.GUI.Labels;

import AutoDriveEditor.XMLConfig.EditorXML;
import org.junit.After;
import org.junit.Test;
import org.w3c.dom.Document;
import org.w3c.dom.Element;

import javax.xml.parsers.DocumentBuilderFactory;

import static org.junit.Assert.*;

/** The Map tooltips setting: Off, Simple or Detailed hover boxes, Simple by default, kept in the editor config. */
public class MapTooltipsTest {

    @After
    public void reset() {
        MapTooltips.set(MapTooltips.SIMPLE);
    }

    private static Element emptyRoot() throws Exception {
        Document doc = DocumentBuilderFactory.newInstance().newDocumentBuilder().newDocument();
        Element root = doc.createElement("EditorConfig");
        doc.appendChild(root);
        return root;
    }

    @Test
    public void simpleForAConfigWithoutTheKeyOrWithAnUnknownValue() throws Exception {
        Element root = emptyRoot();
        assertEquals(MapTooltips.SIMPLE, MapTooltips.read(root));
        Element key = root.getOwnerDocument().createElement("MapTooltips");
        key.setTextContent("Loud");
        root.appendChild(key);
        assertEquals(MapTooltips.SIMPLE, MapTooltips.read(root));
    }

    @Test
    public void theModeIsSavedWithTheEditorConfig() throws Exception {
        MapTooltips.set(MapTooltips.DETAILED);
        Element root = EditorXML.buildConfigDocument().getDocumentElement();
        assertEquals("DETAILED", root.getElementsByTagName("MapTooltips").item(0).getTextContent());
        assertEquals(MapTooltips.DETAILED, MapTooltips.read(root));
        MapTooltips.set(MapTooltips.OFF);
        assertEquals(MapTooltips.OFF, MapTooltips.read(EditorXML.buildConfigDocument().getDocumentElement()));
    }

    @Test
    public void theShortcutStepsThroughTheModes() {
        MapTooltips.set(MapTooltips.OFF);
        MapTooltips.next();
        assertEquals(MapTooltips.SIMPLE, MapTooltips.current());
        MapTooltips.next();
        assertEquals(MapTooltips.DETAILED, MapTooltips.current());
        MapTooltips.next();
        assertEquals(MapTooltips.OFF, MapTooltips.current());
    }

    @Test
    public void listenersHearEveryChange() {
        int[] heard = {0};
        Runnable listener = () -> heard[0]++;
        MapTooltips.addListener(listener);
        try {
            MapTooltips.set(MapTooltips.DETAILED);
            MapTooltips.set(MapTooltips.DETAILED);
            MapTooltips.set(MapTooltips.OFF);
            assertEquals("a change, then the same mode again (no change), then a change", 2, heard[0]);
        } finally {
            MapTooltips.removeListener(listener);
        }
    }

    @Test
    public void onlyOffHidesTheBoxes() {
        assertFalse(MapTooltips.OFF.shows());
        assertTrue(MapTooltips.SIMPLE.shows());
        assertTrue(MapTooltips.DETAILED.shows());
        assertTrue(MapTooltips.DETAILED.detailed());
        assertFalse(MapTooltips.SIMPLE.detailed());
    }
}
