package AutoDriveEditor.Tools.TestTrack;

import AutoDriveEditor.RoadNetwork.MapNode;
import AutoDriveEditor.XMLConfig.NodeFlagsCodec;
import AutoDriveEditor.XMLConfig.WaypointLinksCodec;
import org.w3c.dom.Document;
import org.w3c.dom.Element;
import org.w3c.dom.Node;
import org.w3c.dom.NodeList;

import javax.xml.parsers.DocumentBuilderFactory;
import javax.xml.transform.OutputKeys;
import javax.xml.transform.Transformer;
import javax.xml.transform.TransformerFactory;
import javax.xml.transform.dom.DOMSource;
import javax.xml.transform.stream.StreamResult;
import java.io.File;
import java.util.List;
import java.util.Locale;

/**
 * Appends nodes and their destinations to an AutoDrive_config.xml without touching what is
 * there: each {@code <waypoints>} list keeps its text as it was, the new entries follow it, and
 * the new destinations follow the existing {@code <mapmarker>} entries. The lists of the new
 * nodes are written by the editor's own codecs ({@link WaypointLinksCodec}, {@link NodeFlagsCodec}).
 */
public final class ConfigAppender {

    private static final String[] LISTS = {"id", "x", "y", "z", "out", "incoming", "flags"};

    private ConfigAppender() {}

    /** The number of waypoints in the config. */
    public static int countWaypoints(File config) throws Exception {
        Element waypoints = waypoints(parse(config));
        String ids = child(waypoints, "id").getTextContent().trim();
        return ids.isEmpty() ? 0 : ids.split(",").length;
    }

    /**
     * @param added the new nodes, ids following the existing ones (count + 1, count + 2…), in id order;
     *              their links only reach each other
     */
    public static void append(File in, File out, List<MapNode> added) throws Exception {
        append(in, out, added, java.util.Collections.emptySet());
    }

    /**
     * As {@link #append(File, File, List)}, where the new nodes may also link to and from the
     * {@code edited} existing nodes: those nodes' {@code <out>} and {@code <incoming>} entries keep
     * their text and get the new ids after it; every other entry is kept as it is.
     */
    public static void append(File in, File out, List<MapNode> added, java.util.Set<MapNode> edited) throws Exception {
        if (in.getCanonicalFile().equals(out.getCanonicalFile())) throw new IllegalArgumentException("output would overwrite the input");
        Document doc = parse(in);
        Element waypoints = waypoints(doc);
        String[] ids = child(waypoints, "id").getTextContent().trim().split(",");
        int count = ids.length;
        if (Integer.parseInt(ids[count - 1].trim()) != count) throw new IllegalStateException("waypoint ids are not 1.." + count);
        for (int i = 0; i < added.size(); i++) {
            if (added.get(i).id != count + 1 + i) throw new IllegalArgumentException("new node " + i + " has id " + added.get(i).id + ", expected " + (count + 1 + i));
        }
        for (MapNode n : added) {
            for (MapNode o : n.outgoing) if (o.id <= count && !edited.contains(o)) throw new IllegalArgumentException("new node " + n.id + " links into the existing network");
            for (MapNode o : n.incoming) if (o.id <= count && !edited.contains(o)) throw new IllegalArgumentException("new node " + n.id + " links into the existing network");
        }
        for (MapNode e : edited) {
            if (e.id < 1 || e.id > count) throw new IllegalArgumentException("edited node " + e.id + " is not an existing node");
            for (String list : new String[]{"out", "incoming"}) {
                Element el = child(waypoints, list);
                String[] entries = el.getTextContent().split(";", -1);
                List<MapNode> links = list.equals("out") ? e.outgoing : e.incoming;
                StringBuilder extra = new StringBuilder();
                for (MapNode o : links) {
                    if (o.id <= count) continue;
                    if (extra.length() > 0) extra.append(',');
                    extra.append(o.id);
                }
                if (extra.length() == 0) continue;
                String was = entries[e.id - 1];
                entries[e.id - 1] = was.trim().equals("-1") ? extra.toString() : was + "," + extra;
                el.setTextContent(String.join(";", entries));
            }
        }
        if (!added.isEmpty()) {
            for (String list : LISTS) {
                Element e = child(waypoints, list);
                if (e == null) throw new IllegalStateException("<waypoints> has no <" + list + ">");
                String sep = list.equals("out") || list.equals("incoming") ? ";" : ",";
                e.setTextContent(e.getTextContent() + sep + tail(list, added));
            }
        }
        appendMarkers(doc, added);

        Transformer t = TransformerFactory.newInstance().newTransformer();
        t.setOutputProperty(OutputKeys.ENCODING, "UTF-8");
        // the declaration and the line breaks around the root as AutoDrive writes them
        t.setOutputProperty(OutputKeys.OMIT_XML_DECLARATION, "yes");
        File parent = out.getAbsoluteFile().getParentFile();
        if (parent != null) parent.mkdirs();
        java.io.StringWriter body = new java.io.StringWriter();
        t.transform(new DOMSource(doc), new StreamResult(body));
        String xml = "<?xml version=\"1.0\" encoding=\"utf-8\" standalone=\"no\"?>\n" + body + "\n";
        java.nio.file.Files.write(out.toPath(), xml.getBytes(java.nio.charset.StandardCharsets.UTF_8));
    }

    private static String tail(String list, List<MapNode> added) {
        switch (list) {
            case "out": return WaypointLinksCodec.format(added, false);
            case "incoming": return WaypointLinksCodec.format(added, true);
            case "flags": return NodeFlagsCodec.format(added, ",");
            default:
                StringBuilder sb = new StringBuilder();
                for (MapNode n : added) {
                    if (sb.length() > 0) sb.append(',');
                    if (list.equals("id")) sb.append(n.id);
                    else sb.append(String.format(Locale.ROOT, "%.3f", list.equals("x") ? n.x : list.equals("y") ? n.y : n.z));
                }
                return sb.toString();
        }
    }

    private static void appendMarkers(Document doc, List<MapNode> added) {
        Element root = doc.getDocumentElement();
        Element markers = child(root, "mapmarker");
        int next = 1;
        if (markers == null) {
            markers = doc.createElement("mapmarker");
            Node waypoints = waypoints(doc);
            root.insertBefore(markers, waypoints.getNextSibling());
            root.insertBefore(doc.createTextNode("\n    "), markers);
        } else {
            for (Node c = markers.getFirstChild(); c != null; c = c.getNextSibling()) {
                if (c instanceof Element && c.getNodeName().matches("mm\\d+")) next = Math.max(next, Integer.parseInt(c.getNodeName().substring(2)) + 1);
            }
        }
        for (MapNode n : added) {
            if (!n.hasMapMarker()) continue;
            Element mm = doc.createElement("mm" + next++);
            mm.appendChild(text(doc, "id", String.valueOf(n.id)));
            mm.appendChild(text(doc, "name", n.getMarkerName()));
            mm.appendChild(text(doc, "group", n.getMarkerGroup()));
            markers.appendChild(mm);
        }
    }

    private static Element text(Document doc, String name, String value) {
        Element e = doc.createElement(name);
        e.setTextContent(value);
        return e;
    }

    private static Document parse(File f) throws Exception {
        DocumentBuilderFactory f2 = DocumentBuilderFactory.newInstance();
        return f2.newDocumentBuilder().parse(f);
    }

    private static Element waypoints(Document doc) {
        Element w = child(doc.getDocumentElement(), "waypoints");
        if (w == null) throw new IllegalStateException("no <waypoints>");
        return w;
    }

    private static Element child(Element parent, String name) {
        NodeList list = parent.getChildNodes();
        for (int i = 0; i < list.getLength(); i++) {
            Node n = list.item(i);
            if (n instanceof Element && n.getNodeName().equals(name)) return (Element) n;
        }
        return null;
    }
}
