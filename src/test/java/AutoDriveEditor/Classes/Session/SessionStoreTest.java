package AutoDriveEditor.Classes.Session;

import org.junit.Test;
import org.w3c.dom.Document;
import org.w3c.dom.Element;

import javax.xml.parsers.DocumentBuilderFactory;
import javax.xml.transform.OutputKeys;
import javax.xml.transform.TransformerFactory;
import javax.xml.transform.dom.DOMSource;
import javax.xml.transform.stream.StreamResult;
import java.io.ByteArrayInputStream;
import java.io.StringWriter;
import java.nio.charset.StandardCharsets;

import static org.junit.Assert.*;

public class SessionStoreTest {

    private static final double EPS = 1e-9;

    private static Element parseRoot(String xml) throws Exception {
        Document doc = DocumentBuilderFactory.newInstance().newDocumentBuilder()
                .parse(new ByteArrayInputStream(xml.getBytes(StandardCharsets.UTF_8)));
        return doc.getDocumentElement();
    }

    private static String serialise(SessionStore store) throws Exception {
        Document doc = DocumentBuilderFactory.newInstance().newDocumentBuilder().newDocument();
        Element root = doc.createElement("EditorConfig");
        doc.appendChild(root);
        store.writeTo(doc, root);
        StringWriter out = new StringWriter();
        javax.xml.transform.Transformer t = TransformerFactory.newInstance().newTransformer();
        t.setOutputProperty(OutputKeys.INDENT, "yes");
        t.transform(new DOMSource(doc), new StreamResult(out));
        return out.toString();
    }

    @Test
    public void roundTripKeepsEveryPerFileViewAndTheLastFile() throws Exception {
        SessionStore store = new SessionStore();
        store.setReopenLastFile(false);
        store.recordView("/maps/a/AutoDrive_config.xml", new FileView(3.5, 0.25, 0.75));
        store.recordView("C:\\FS25\\b & c\\routes.xml", new FileView(12.0, 0.6, 0.4));
        store.setLastFile("/maps/a/AutoDrive_config.xml", 1);

        SessionStore loaded = new SessionStore();
        loaded.readFrom(parseRoot(serialise(store)));

        assertFalse(loaded.isReopenLastFile());
        assertEquals("/maps/a/AutoDrive_config.xml", loaded.getLastFilePath());
        assertEquals(1, loaded.getLastFileType());

        FileView a = loaded.getView("/maps/a/AutoDrive_config.xml");
        assertNotNull(a);
        assertEquals(3.5, a.zoom, EPS);
        assertEquals(0.25, a.centreX, EPS);
        assertEquals(0.75, a.centreY, EPS);

        FileView b = loaded.getView("C:\\FS25\\b & c\\routes.xml");
        assertNotNull(b);
        assertEquals(12.0, b.zoom, EPS);
        assertEquals(0.6, b.centreX, EPS);
        assertEquals(0.4, b.centreY, EPS);
    }

    @Test
    public void recordingTheSameFileAgainReplacesItsView() {
        SessionStore store = new SessionStore();
        store.recordView("/x.xml", new FileView(2, 0.1, 0.1));
        store.recordView("/x.xml", new FileView(5, 0.9, 0.8));
        assertEquals(1, store.getViewCount());
        assertEquals(5, store.getView("/x.xml").zoom, EPS);
    }

    @Test
    public void oldestViewsAreDroppedBeyondTheLimit() {
        SessionStore store = new SessionStore();
        for (int i = 0; i < SessionStore.MAX_VIEWS + 5; i++) {
            store.recordView("/f" + i + ".xml", new FileView(1, 0.5, 0.5));
        }
        assertEquals(SessionStore.MAX_VIEWS, store.getViewCount());
        assertNull(store.getView("/f0.xml"));
        assertNotNull(store.getView("/f" + (SessionStore.MAX_VIEWS + 4) + ".xml"));
    }

    @Test
    public void oldConfigWithoutSessionFieldsLoadsWithDefaults() throws Exception {
        String oldConfig = "<?xml version=\"1.0\" encoding=\"UTF-8\"?>\n" +
                "<EditorConfig>\n" +
                "    <Version>1.0.8</Version>\n" +
                "    <ShowUpdateMessage>true</ShowUpdateMessage>\n" +
                "    <RecentFiles>\n" +
                "        <Recent Path=\"/maps/a/AutoDrive_config.xml\" Type=\"1\"/>\n" +
                "    </RecentFiles>\n" +
                "    <KnownMapSettings/>\n" +
                "</EditorConfig>\n";
        SessionStore store = new SessionStore();
        store.readFrom(parseRoot(oldConfig));

        assertFalse("reopen is off by default, the start page lists recent maps", store.isReopenLastFile());
        assertNull(store.getLastFilePath());
        assertEquals(0, store.getViewCount());
    }

    @Test
    public void malformedViewEntriesAreSkipped() throws Exception {
        String xml = "<EditorConfig>" +
                "<ReopenLastFile>true</ReopenLastFile>" +
                "<LastOpenedFile Path=\"/ok.xml\" Type=\"abc\"/>" +
                "<FileViews>" +
                "<View Path=\"/ok.xml\" Zoom=\"2\" CentreX=\"0.3\" CentreY=\"0.4\"/>" +
                "<View Path=\"/bad.xml\" Zoom=\"oops\" CentreX=\"0.3\" CentreY=\"0.4\"/>" +
                "<View Path=\"\" Zoom=\"2\" CentreX=\"0.3\" CentreY=\"0.4\"/>" +
                "</FileViews>" +
                "</EditorConfig>";
        SessionStore store = new SessionStore();
        store.readFrom(parseRoot(xml));

        assertEquals(1, store.getViewCount());
        assertNotNull(store.getView("/ok.xml"));
        assertNull("a last file with an invalid type is ignored", store.getLastFilePath());
    }

    @Test
    public void reopenIsOffByDefault() {
        assertFalse(new SessionStore().isReopenLastFile());
    }

    @Test
    public void legacyReopenValueWrittenAsADefaultIsIgnored() throws Exception {
        // builds before the start page wrote <ReopenLastFile>true</ReopenLastFile> without the user choosing it
        SessionStore store = new SessionStore();
        store.readFrom(parseRoot("<EditorConfig><ReopenLastFile>true</ReopenLastFile>"
                + "<LastOpenedFile Path=\"/a.xml\" Type=\"1\"/>"
                + "<FileViews><View Path=\"/a.xml\" Zoom=\"2\" CentreX=\"0.3\" CentreY=\"0.4\"/></FileViews>"
                + "</EditorConfig>"));
        assertFalse(store.isReopenLastFile());
        assertEquals("/a.xml", store.getLastFilePath());
        assertNotNull("the saved view is kept for opening from a card", store.getView("/a.xml"));
    }

    @Test
    public void explicitOptInSurvivesASaveAndReload() throws Exception {
        SessionStore store = new SessionStore();
        store.setReopenLastFile(true);
        Document doc = DocumentBuilderFactory.newInstance().newDocumentBuilder().newDocument();
        Element root = doc.createElement("EditorConfig");
        doc.appendChild(root);
        store.writeTo(doc, root);

        SessionStore loaded = new SessionStore();
        loaded.readFrom(root);
        assertTrue(loaded.isReopenLastFile());
    }
}
