package AutoDriveEditor.GUI.View;

import org.junit.Test;
import org.w3c.dom.Document;
import org.w3c.dom.Element;

import javax.xml.parsers.DocumentBuilderFactory;

import static org.junit.Assert.*;

public class PanelStateTest {

    private static Document newDoc() throws Exception {
        return DocumentBuilderFactory.newInstance().newDocumentBuilder().newDocument();
    }

    @Test
    public void theHelpAndLegendPanelsAreShownDockedByDefault() {
        assertTrue(new PanelState("HelpPanel", true).visible);
        assertTrue(AutoDriveEditor.XMLConfig.EditorXML.DEFAULT_HELP_PANEL_VISIBLE);
        assertTrue(AutoDriveEditor.XMLConfig.EditorXML.DEFAULT_LEGEND_PANEL_VISIBLE);
        assertFalse(new PanelState("HelpPanel", true).floating);
    }

    @Test
    public void defaultsAreHiddenAndDocked() {
        PanelState s = new PanelState("HelpPanel");
        assertFalse(s.visible);
        assertFalse(s.floating);
        assertFalse(s.hasBounds());
    }

    @Test
    public void roundTripsThroughTheConfigXml() throws Exception {
        PanelState s = new PanelState("LegendPanel");
        s.visible = true;
        s.floating = true;
        s.setBounds(10, 20, 400, 300);
        Document doc = newDoc();
        Element root = doc.createElement("EditorConfig");
        doc.appendChild(root);
        s.write(doc, root);

        PanelState read = new PanelState("LegendPanel");
        read.read(root);
        assertTrue(read.visible);
        assertTrue(read.floating);
        assertTrue(read.hasBounds());
        assertEquals(10, read.x);
        assertEquals(20, read.y);
        assertEquals(400, read.width);
        assertEquals(300, read.height);
    }

    @Test
    public void eachPanelUsesItsOwnKeys() throws Exception {
        Document doc = newDoc();
        Element root = doc.createElement("EditorConfig");
        doc.appendChild(root);
        PanelState help = new PanelState("HelpPanel");
        help.visible = true;
        help.write(doc, root);
        assertEquals(1, root.getElementsByTagName("HelpPanelVisible").getLength());
        PanelState legend = new PanelState("LegendPanel");
        legend.read(root);
        assertFalse(legend.visible);
    }

    @Test
    public void tinyBoundsAreIgnored() {
        PanelState s = new PanelState("HelpPanel");
        s.setBounds(0, 0, 20, 10);
        assertFalse(s.hasBounds());
    }
}
