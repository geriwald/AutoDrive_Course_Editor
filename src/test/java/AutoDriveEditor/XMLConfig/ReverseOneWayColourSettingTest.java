package AutoDriveEditor.XMLConfig;

import org.junit.Test;
import org.w3c.dom.Document;
import org.w3c.dom.Element;

import javax.xml.parsers.DocumentBuilderFactory;
import java.awt.*;
import java.io.ByteArrayInputStream;
import java.nio.charset.StandardCharsets;

import static org.junit.Assert.*;

public class ReverseOneWayColourSettingTest {

    private static Element root(String body) throws Exception {
        String xml = "<EditorConfig><EditorColours>" + body + "</EditorColours></EditorConfig>";
        return DocumentBuilderFactory.newInstance().newDocumentBuilder()
                .parse(new ByteArrayInputStream(xml.getBytes(StandardCharsets.UTF_8))).getDocumentElement();
    }

    @Test
    public void anAbsentKeyGivesTheVioletDefault() throws Exception {
        assertEquals(new Color(0xB0, 0x61, 0xFF), EditorXML.readReverseOneWayColour(root("")));
    }

    @Test
    public void aSavedColourIsReadBack() throws Exception {
        Document doc = DocumentBuilderFactory.newInstance().newDocumentBuilder().newDocument();
        Element rootElement = doc.createElement("EditorConfig");
        Element colours = doc.createElement("EditorColours");
        rootElement.appendChild(colours);
        doc.appendChild(rootElement);
        Color chosen = new Color(12, 34, 56);
        EditorXML.writeReverseOneWayColour(doc, colours, chosen);
        assertEquals(1, colours.getElementsByTagName("Colour_Connection_Reverse_One_Way").getLength());
        assertEquals(chosen, EditorXML.readReverseOneWayColour(rootElement));
    }
}
