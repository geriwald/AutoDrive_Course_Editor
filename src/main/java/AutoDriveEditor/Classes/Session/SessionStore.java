package AutoDriveEditor.Classes.Session;

import org.w3c.dom.Document;
import org.w3c.dom.Element;
import org.w3c.dom.Node;
import org.w3c.dom.NodeList;

import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * Session state kept in EditorConfig.xml: the "reopen last file" option, the last
 * opened config file, and the saved map view of each config file.
 * Free of Swing so it can be unit tested.
 */
public class SessionStore {

    public static final int MAX_VIEWS = 50;

    // A new tag on purpose: earlier builds wrote <ReopenLastFile>true</ReopenLastFile> as a
    // default, so that value says nothing about what the user wants and is ignored.
    static final String TAG_REOPEN = "ReopenLastFileAtStartup";
    static final String TAG_LAST_FILE = "LastOpenedFile";
    static final String TAG_VIEWS = "FileViews";
    static final String TAG_VIEW = "View";

    // insertion order = least recently recorded first
    private final LinkedHashMap<String, FileView> views = new LinkedHashMap<>();
    // off by default: the start page lists the recent maps instead
    private boolean reopenLastFile = false;
    private String lastFilePath;
    private int lastFileType;

    public boolean isReopenLastFile() { return reopenLastFile; }
    public void setReopenLastFile(boolean reopen) { this.reopenLastFile = reopen; }

    public String getLastFilePath() { return lastFilePath; }
    public int getLastFileType() { return lastFileType; }

    /** Remember the last opened file. Types other than 1 (savegame) or 2 (route manager) are ignored. */
    public void setLastFile(String path, int type) {
        if (path == null || path.isEmpty() || !isValidType(type)) return;
        this.lastFilePath = path;
        this.lastFileType = type;
    }

    public void recordView(String path, FileView view) {
        if (path == null || path.isEmpty() || view == null) return;
        views.remove(path);
        views.put(path, view);
        Iterator<String> oldest = views.keySet().iterator();
        while (views.size() > MAX_VIEWS) {
            oldest.next();
            oldest.remove();
        }
    }

    public FileView getView(String path) { return path == null ? null : views.get(path); }
    public int getViewCount() { return views.size(); }

    public void readFrom(Element root) {
        Element reopen = firstChild(root, TAG_REOPEN);
        reopenLastFile = reopen != null && "true".equalsIgnoreCase(reopen.getTextContent().trim());

        lastFilePath = null;
        lastFileType = 0;
        Element last = firstChild(root, TAG_LAST_FILE);
        if (last != null) {
            try {
                setLastFile(last.getAttribute("Path"), Integer.parseInt(last.getAttribute("Type")));
            } catch (NumberFormatException ignored) {
                // invalid entry, start without a last file
            }
        }

        views.clear();
        Element list = firstChild(root, TAG_VIEWS);
        if (list == null) return;
        NodeList entries = list.getChildNodes();
        for (int i = 0; i < entries.getLength(); i++) {
            Node node = entries.item(i);
            if (node.getNodeType() != Node.ELEMENT_NODE || !TAG_VIEW.equals(node.getNodeName())) continue;
            Element e = (Element) node;
            try {
                recordView(e.getAttribute("Path"), new FileView(
                        Double.parseDouble(e.getAttribute("Zoom")),
                        Double.parseDouble(e.getAttribute("CentreX")),
                        Double.parseDouble(e.getAttribute("CentreY"))));
            } catch (NumberFormatException ignored) {
                // skip a malformed entry, the file then opens with the default view
            }
        }
    }

    public void writeTo(Document doc, Element root) {
        Element reopen = doc.createElement(TAG_REOPEN);
        reopen.appendChild(doc.createTextNode(String.valueOf(reopenLastFile)));
        root.appendChild(reopen);

        if (lastFilePath != null) {
            Element last = doc.createElement(TAG_LAST_FILE);
            last.setAttribute("Path", lastFilePath);
            last.setAttribute("Type", String.valueOf(lastFileType));
            root.appendChild(last);
        }

        Element list = doc.createElement(TAG_VIEWS);
        for (Map.Entry<String, FileView> entry : views.entrySet()) {
            Element e = doc.createElement(TAG_VIEW);
            e.setAttribute("Path", entry.getKey());
            e.setAttribute("Zoom", String.valueOf(entry.getValue().zoom));
            e.setAttribute("CentreX", String.valueOf(entry.getValue().centreX));
            e.setAttribute("CentreY", String.valueOf(entry.getValue().centreY));
            list.appendChild(e);
        }
        root.appendChild(list);
    }

    static boolean isValidType(int type) { return type == 1 || type == 2; }

    private static Element firstChild(Element parent, String tag) {
        NodeList children = parent.getChildNodes();
        for (int i = 0; i < children.getLength(); i++) {
            Node node = children.item(i);
            if (node.getNodeType() == Node.ELEMENT_NODE && tag.equals(node.getNodeName())) return (Element) node;
        }
        return null;
    }
}
