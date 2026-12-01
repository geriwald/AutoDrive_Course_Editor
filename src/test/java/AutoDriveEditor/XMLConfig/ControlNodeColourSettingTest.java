package AutoDriveEditor.XMLConfig;

import org.junit.Test;
import org.w3c.dom.Document;
import org.w3c.dom.Element;

import javax.xml.parsers.DocumentBuilderFactory;
import java.awt.*;
import java.io.ByteArrayInputStream;
import java.nio.charset.StandardCharsets;

import static org.junit.Assert.*;

public class ControlNodeColourSettingTest {

    private static Element root(String body) throws Exception {
        String xml = "<EditorConfig><EditorColours>" + body + "</EditorColours></EditorConfig>";
        return DocumentBuilderFactory.newInstance().newDocumentBuilder()
                .parse(new ByteArrayInputStream(xml.getBytes(StandardCharsets.UTF_8))).getDocumentElement();
    }

    @Test
    public void anAbsentKeyGivesTheWhiteDefault() throws Exception {
        assertEquals(Color.WHITE, EditorXML.readControlNodeColour(root("")));
    }

    @Test
    public void theOldVioletDefaultIsReadAsTheNewWhiteDefault() throws Exception {
        assertEquals(Color.WHITE, EditorXML.readControlNodeColour(root("<Colour_Node_Control>#d800ffff</Colour_Node_Control>")));
        assertEquals(Color.WHITE, EditorXML.readControlNodeColour(root("<Colour_Node_Control>#d800ff</Colour_Node_Control>")));
        assertEquals(Color.WHITE, EditorXML.readControlNodeColour(root("<Colour_Node_Control>#D800FF</Colour_Node_Control>")));
    }

    @Test
    public void anyOtherSavedColourIsKept() throws Exception {
        assertEquals(new Color(0xd8, 0x00, 0xfe), EditorXML.readControlNodeColour(root("<Colour_Node_Control>#d800feff</Colour_Node_Control>")));
        assertEquals(Color.MAGENTA, EditorXML.readControlNodeColour(root("<Colour_Node_Control>#ff00ffff</Colour_Node_Control>")));
        assertEquals(new Color(0xd8, 0x00, 0xff, 0x80), EditorXML.readControlNodeColour(root("<Colour_Node_Control>#d800ff80</Colour_Node_Control>")));
    }

    @Test
    public void aSavedColourStaysEditable() throws Exception {
        Document doc = DocumentBuilderFactory.newInstance().newDocumentBuilder().newDocument();
        Element rootElement = doc.createElement("EditorConfig");
        Element colours = doc.createElement("EditorColours");
        rootElement.appendChild(colours);
        doc.appendChild(rootElement);
        Color chosen = new Color(12, 34, 56);
        EditorXML.writeControlNodeColour(doc, colours, chosen);
        assertEquals(1, colours.getElementsByTagName("Colour_Node_Control").getLength());
        assertEquals(chosen, EditorXML.readControlNodeColour(rootElement));
    }
}
