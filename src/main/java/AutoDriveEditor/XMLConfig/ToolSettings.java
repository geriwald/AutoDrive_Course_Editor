package AutoDriveEditor.XMLConfig;

import AutoDriveEditor.Classes.Util_Classes.NodeSpacing;
import AutoDriveEditor.Classes.Util_Classes.TargetSpeed;
import AutoDriveEditor.Classes.Util_Classes.TurnLimit;
import AutoDriveEditor.RoadNetwork.Falloff;
import AutoDriveEditor.Classes.Manoeuvres.ManoeuvreVehicle;
import AutoDriveEditor.RoadNetwork.LinkType;
import AutoDriveEditor.RoadNetwork.PathDeform;
import AutoDriveEditor.RoadNetwork.MapNode;
import org.w3c.dom.Document;
import org.w3c.dom.Element;

import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;

import static AutoDriveEditor.Classes.Util_Classes.XMLUtils.*;

/**
 * The settings the Tool panel shares between tools: the node type of new nodes (also the Node
 * tool's type), the link type, the link shape and the node spacing. They remember the last
 * choice in EditorConfig.xml as ToolNodeType, ToolLinkType and ToolLinkShape; the spacing keeps
 * its LinearLineNodeDistance key.
 */
public final class ToolSettings {

    public enum NodeType {
        MAIN(MapNode.NODE_FLAG_REGULAR), SECONDARY(MapNode.NODE_FLAG_SUBPRIO);

        private final int flag;

        NodeType(int flag) { this.flag = flag; }

        /** The node flag a new node of this type gets. */
        public int flag() { return flag; }
    }

    public enum Shape { STRAIGHT, CURVE }

    private static NodeType nodeType = NodeType.MAIN;
    private static LinkType linkType = LinkType.ONE_WAY;
    private static Shape shape = Shape.STRAIGHT;
    private static int targetSpeed = TargetSpeed.DEFAULT;
    // radius-safe spacing (speed view spec, revised 2026-12-02): key MaxLateralAcceleration, m/s²
    private static double lateralAcceleration = TurnLimit.DEFAULT_LATERAL_ACCELERATION;
    // the Deform tool (spec 2026-12-01-path-deform-tool, 4.2): DeformRadius, DeformFalloff, DeformResample
    private static double deformRadius = PathDeform.DEFAULT_RADIUS;
    private static Falloff deformFalloff = Falloff.SMOOTH;
    private static boolean deformResample = true;
    // the Manoeuvre tool's own node type (default Secondary, spec 4.8) and vehicle (spec 16.2)
    private static NodeType manoeuvreNodeType = NodeType.SECONDARY;
    private static ManoeuvreVehicle manoeuvreVehicle = ManoeuvreVehicle.TRACTOR;
    private static final List<Runnable> listeners = new CopyOnWriteArrayList<>();

    private ToolSettings() {}

    public static NodeType getNodeType() { return nodeType; }

    public static LinkType getLinkType() { return linkType; }

    public static Shape getShape() { return shape; }

    public static double getSpacing() { return EditorXML.linearLineNodeDistance; }

    /** The Target speed in km/h, {@link TargetSpeed#NO_LIMIT} for none. */
    public static int getTargetSpeed() { return targetSpeed; }

    /** The largest turn at a node of a new or resampled path, from the Target speed. */
    public static double getMaxTurnDegrees() { return TargetSpeed.maxTurnDegrees(targetSpeed); }

    public static void setTargetSpeed(int kmh) { targetSpeed = TargetSpeed.snap(kmh); changed(); }

    /** The Max lateral acceleration in m/s², from which a curve's safe speed follows its radius. */
    public static double getLateralAcceleration() { return lateralAcceleration; }

    public static void setLateralAcceleration(double a) { lateralAcceleration = TurnLimit.clampLateralAcceleration(a); changed(); }

    /** The turn limit new and resampled paths are spaced with: the Target speed and the radius rule. */
    public static TurnLimit getTurnLimit() { return TurnLimit.of(targetSpeed, lateralAcceleration); }

    public static double getDeformRadius() { return deformRadius; }

    public static void setDeformRadius(double metres) { deformRadius = PathDeform.clampRadius(metres); changed(); }

    public static Falloff getDeformFalloff() { return deformFalloff; }

    public static void setDeformFalloff(Falloff f) { deformFalloff = f; changed(); }

    public static boolean isDeformResample() { return deformResample; }

    public static void setDeformResample(boolean on) { deformResample = on; changed(); }

    public static void setNodeType(NodeType type) { nodeType = type; changed(); }

    public static void setLinkType(LinkType type) { linkType = type; changed(); }

    public static void setShape(Shape s) { shape = s; changed(); }

    public static NodeType getManoeuvreNodeType() { return manoeuvreNodeType; }

    public static void setManoeuvreNodeType(NodeType type) { manoeuvreNodeType = type; changed(); }

    public static ManoeuvreVehicle getManoeuvreVehicle() { return manoeuvreVehicle; }

    public static void setManoeuvreVehicle(ManoeuvreVehicle vehicle) { manoeuvreVehicle = vehicle; changed(); }

    /** Sets the node spacing, clamped to the allowed range; the slider and Ctrl + wheel both come here. */
    public static void setSpacing(double spacing) {
        EditorXML.linearLineNodeDistance = NodeSpacing.clamp(spacing);
        changed();
    }

    public static void addListener(Runnable listener) { listeners.add(listener); }

    public static void removeListener(Runnable listener) { listeners.remove(listener); }

    private static void changed() {
        for (Runnable l : listeners) l.run();
    }

    /**
     * Reads the new keys. A profile saved before them gets its node type from CurveNodeDefaultPriority
     * and its link type from CurveDefaultConnection (REGULAR one-way, DUAL two-way, REVERSE reverse).
     */
    public static void read(Element root) {
        NodeType seededNode = getIntegerValue(root, "CurveNodeDefaultPriority", MapNode.NODE_FLAG_REGULAR) == MapNode.NODE_FLAG_SUBPRIO
                ? NodeType.SECONDARY : NodeType.MAIN;
        nodeType = getEnumValue(NodeType.class, root, "ToolNodeType", seededNode);
        linkType = getEnumValue(LinkType.class, root, "ToolLinkType", seededLinkType(getStringValue(root, "CurveDefaultConnection", "")));
        shape = getEnumValue(Shape.class, root, "ToolLinkShape", Shape.STRAIGHT);
        targetSpeed = TargetSpeed.snap(getIntegerValue(root, "TargetSpeed", TargetSpeed.DEFAULT));
        lateralAcceleration = TurnLimit.clampLateralAcceleration(getFloatValue(root, "MaxLateralAcceleration", (float) TurnLimit.DEFAULT_LATERAL_ACCELERATION));
        deformRadius = PathDeform.clampRadius(getFloatValue(root, "DeformRadius", (float) PathDeform.DEFAULT_RADIUS));
        deformFalloff = getEnumValue(Falloff.class, root, "DeformFalloff", Falloff.SMOOTH);
        deformResample = getBooleanValue(root, "DeformResample", true);
        manoeuvreNodeType = getEnumValue(NodeType.class, root, "ManoeuvreNodeType", NodeType.SECONDARY);
        manoeuvreVehicle = getEnumValue(ManoeuvreVehicle.class, root, "ManoeuvreVehicle", ManoeuvreVehicle.TRACTOR);
        changed();
    }

    private static LinkType seededLinkType(String oldConnection) {
        switch (oldConnection) {
            case "DUAL": return LinkType.TWO_WAY;
            case "REVERSE": return LinkType.REVERSE;
            default: return LinkType.ONE_WAY;
        }
    }

    public static void write(Document doc, Element root) {
        setEnumValue(doc, root, "ToolNodeType", nodeType);
        setEnumValue(doc, root, "ToolLinkType", linkType);
        setEnumValue(doc, root, "ToolLinkShape", shape);
        setIntegerValue(doc, root, "TargetSpeed", targetSpeed);
        setFloatValue(doc, root, "MaxLateralAcceleration", (float) lateralAcceleration);
        setFloatValue(doc, root, "DeformRadius", (float) deformRadius);
        setEnumValue(doc, root, "DeformFalloff", deformFalloff);
        setBooleanValue(doc, root, "DeformResample", deformResample);
        setEnumValue(doc, root, "ManoeuvreNodeType", manoeuvreNodeType);
        setEnumValue(doc, root, "ManoeuvreVehicle", manoeuvreVehicle);
    }
}
