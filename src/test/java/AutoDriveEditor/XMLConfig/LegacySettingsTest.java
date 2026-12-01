package AutoDriveEditor.XMLConfig;

import org.junit.Test;
import org.w3c.dom.Element;

import javax.xml.parsers.DocumentBuilderFactory;
import java.io.ByteArrayInputStream;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;

import static org.junit.Assert.*;

/** Section 9 migrations of step 11: the legacy alignment tools, the reopen setting, the Curves tab. */
public class LegacySettingsTest {

    private static Element root(String body) throws Exception {
        String xml = "<EditorConfig>" + body + "</EditorConfig>";
        return DocumentBuilderFactory.newInstance().newDocumentBuilder()
                .parse(new ByteArrayInputStream(xml.getBytes(StandardCharsets.UTF_8))).getDocumentElement();
    }

    @Test
    public void theLegacyAlignmentToolsAreHiddenByDefault() throws Exception {
        assertFalse(EditorXML.readLegacyAlignmentTools(root("")));
    }

    @Test
    public void aProfileSavedWithSimplifiedAlignmentOffShowsTheLegacyTools() throws Exception {
        assertTrue(EditorXML.readLegacyAlignmentTools(root("<SimplifiedAlignment>false</SimplifiedAlignment>")));
        assertFalse(EditorXML.readLegacyAlignmentTools(root("<SimplifiedAlignment>true</SimplifiedAlignment>")));
        try (InputStream in = getClass().getResourceAsStream("/config-fixtures/EditorConfig-all-height-fixes.xml")) {
            Element fixture = DocumentBuilderFactory.newInstance().newDocumentBuilder().parse(in).getDocumentElement();
            assertTrue("the fixture has SimplifiedAlignment=false", EditorXML.readLegacyAlignmentTools(fixture));
        }
    }

    @Test
    public void theNewKeyWinsOverTheOldOne() throws Exception {
        assertFalse(EditorXML.readLegacyAlignmentTools(root("<SimplifiedAlignment>false</SimplifiedAlignment><LegacyAlignmentTools>false</LegacyAlignmentTools>")));
    }

    @Test
    public void theSavedConfigWritesTheNewKeyAndDropsTheRemovedOnes() throws Exception {
        Element r = EditorXML.buildConfigDocument().getDocumentElement();
        assertEquals(1, r.getElementsByTagName("LegacyAlignmentTools").getLength());
        for (String removed : new String[]{"SimplifiedAlignment", "ControlPointMoveScaler", "ReopenLastFileAtStartup", "Continuous_Connection"}) {
            assertEquals(removed, 0, r.getElementsByTagName(removed).getLength());
        }
    }

    @Test
    public void aSavedSpacingAboveTwelveMetresIsReadAsTwelve() throws Exception {
        assertEquals(12.0, EditorXML.readNodeSpacing(root("<LinearLineNodeDistance>25.0</LinearLineNodeDistance>")), 1e-9);
        assertEquals(11.0, EditorXML.readNodeSpacing(root("<LinearLineNodeDistance>11.0</LinearLineNodeDistance>")), 1e-9);
        assertEquals(4.5, EditorXML.readNodeSpacing(root("<LinearLineNodeDistance>4.5</LinearLineNodeDistance>")), 1e-9);
        assertEquals("the default, AutoDrive's recorder maximum", 12.0, EditorXML.readNodeSpacing(root("")), 1e-9);
    }
}
