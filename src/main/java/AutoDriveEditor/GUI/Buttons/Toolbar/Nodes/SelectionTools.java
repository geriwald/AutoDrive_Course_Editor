package AutoDriveEditor.GUI.Buttons.Toolbar.Nodes;

import AutoDriveEditor.GUI.Buttons.Toolbar.Alignment.EvenSpacer;
import AutoDriveEditor.GUI.Buttons.Toolbar.Alignment.GroundHeight;
import AutoDriveEditor.GUI.Buttons.Toolbar.Alignment.LineAligner;
import AutoDriveEditor.GUI.Buttons.Toolbar.Alignment.LineAlignmentChanger;
import AutoDriveEditor.GUI.MapImage;
import AutoDriveEditor.GUI.MapPanel;
import AutoDriveEditor.Managers.ShortcutManager;
import AutoDriveEditor.RoadNetwork.MapNode;
import AutoDriveEditor.XMLConfig.EditorXML;

import java.awt.*;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;

import static AutoDriveEditor.AutoDriveEditor.*;
import static AutoDriveEditor.Classes.Util_Classes.LoggerUtils.LOG;
import static AutoDriveEditor.GUI.MapPanel.isStale;
import static AutoDriveEditor.GUI.MapPanel.setStale;
import static AutoDriveEditor.GUI.MapPanel.worldPosToScreenPos;
import static AutoDriveEditor.Managers.IconManager.*;
import static AutoDriveEditor.Managers.MultiSelectManager.multiSelectList;
import static AutoDriveEditor.Managers.ScanManager.checkNodeOverlap;
import static AutoDriveEditor.XMLConfig.AutoSave.resumeAutoSaving;
import static AutoDriveEditor.XMLConfig.AutoSave.suspendAutoSaving;

/**
 * The Tools section of the Select tool's page: actions on the node selection, once toolbar tools
 * (request of 2026-12-02). Align, Spread and Fix height act at once, as one undo step each. The
 * legacy axis tools (Align H, V, Z) still need a reference node: their card waits for a left click
 * on it in the Select tool, then aligns once; Esc, another tool or a new selection stops the wait.
 */
public final class SelectionTools {

    public enum Tool {
        ALIGN_LINE("toolpanel_card_align", "toolpanel_card_align_line", "AlignLine", BUTTON_ALIGN_LINE_ICON,
                ShortcutManager.ShortcutID.ALIGN_NODES_ON_LINE_SHORTCUT, null),
        SPREAD("toolpanel_card_spread", null, "Spread", BUTTON_ALIGN_DISTRIBUTE_ICON,
                ShortcutManager.ShortcutID.DISTRIBUTE_NODES_EVENLY_SHORTCUT, null),
        FIX_HEIGHT("toolpanel_card_fix_height", null, "FixHeight", BUTTON_FIX_HEIGHT_ICON,
                ShortcutManager.ShortcutID.FIX_HEIGHT_SHORTCUT, null),
        ALIGN_H("toolpanel_card_align_h", null, "AlignH", BUTTON_ALIGN_HORIZONTAL_ICON,
                ShortcutManager.ShortcutID.ALIGN_NODES_HORIZONTALLY_SHORTCUT, LineAligner.Axis.Z),
        ALIGN_V("toolpanel_card_align_v", null, "AlignV", BUTTON_ALIGN_VERTICAL_ICON,
                ShortcutManager.ShortcutID.ALIGN_NODES_VERTICALLY_SHORTCUT, LineAligner.Axis.X),
        ALIGN_Z("toolpanel_card_align_z", null, "AlignZ", BUTTON_ALIGN_TERRAIN_ICON, null, LineAligner.Axis.Y);

        /** The card label; the legacy label while the axis tools are shown (Align becomes Align line). */
        public final String labelKey, legacyLabelKey;
        /** Name and description: toolpanel_name_[id] and help_action_[id]_what, the tooltip's and the Help's. */
        public final String id;
        public final String iconName;
        public final ShortcutManager.ShortcutID shortcut;
        /** The coordinate the axis tools copy from the reference node; null for the immediate tools. */
        public final LineAligner.Axis axis;

        Tool(String labelKey, String legacyLabelKey, String id, String iconName, ShortcutManager.ShortcutID shortcut, LineAligner.Axis axis) {
            this.labelKey = labelKey;
            this.legacyLabelKey = legacyLabelKey;
            this.id = id;
            this.iconName = iconName;
            this.shortcut = shortcut;
            this.axis = axis;
        }

        public boolean isLegacy() { return axis != null; }

        public String labelKey() { return EditorXML.bLegacyAlignmentTools && legacyLabelKey != null ? legacyLabelKey : labelKey; }
    }

    private static Tool armed;
    private static final List<Runnable> listeners = new CopyOnWriteArrayList<>();

    private SelectionTools() {}

    /** Called when the wait for a reference node starts or stops, or the legacy setting changes. */
    public static void addListener(Runnable r) { listeners.add(r); }

    public static void removeListener(Runnable r) { listeners.remove(r); }

    private static void fire() { for (Runnable r : listeners) r.run(); }

    /** Settings › Editor › Display legacy alignment tools: shows or hides the axis cards. */
    public static void setLegacyShown(boolean shown) {
        EditorXML.bLegacyAlignmentTools = shown;
        if (!shown && armed != null) armed = null;
        fire();
    }

    /** @return why the tool cannot run on the selection now, as a locale key; null when it can */
    public static String refusal(Tool tool) {
        int n = multiSelectList.size();
        switch (tool) {
            case ALIGN_LINE:
            case SPREAD:
                return n < 3 ? "toolpanel_tools_need_three" : null;
            case FIX_HEIGHT:
                if (n == 0) return "toolpanel_tools_need_one";
                return MapImage.heightMapImage == null ? "toolpanel_tools_need_heightmap" : null;
            default:
                if (tool.isLegacy() && !EditorXML.bLegacyAlignmentTools) return "toolpanel_tools_need_legacy";
                return n == 0 ? "toolpanel_tools_need_one" : null;
        }
    }

    /** The card or the key: runs the tool on the selection, or for an axis tool waits for the reference node. */
    public static void run(Tool tool) {
        if (refusal(tool) != null) return;
        if (tool.isLegacy()) {
            armed = armed == tool ? null : tool;
            fire();
            return;
        }
        switch (tool) {
            case ALIGN_LINE:
                applyMoves(LineAligner.computeMoves(multiSelectList, MapPanel::getYValueFromHeightMap), "Aligning {} nodes on a line");
                break;
            case SPREAD:
                applyMoves(EvenSpacer.computeMoves(multiSelectList, MapPanel::getYValueFromHeightMap), "Spreading {} nodes evenly");
                break;
            case FIX_HEIGHT:
                fixHeight();
                break;
            default:
                break;
        }
    }

    /** @return the axis tool waiting for its reference node, or null */
    public static Tool armed() { return armed; }

    /** Esc, another tool, a new selection: stops waiting for the reference node. @return true when it was waiting */
    public static boolean cancelReference() {
        if (armed == null) return false;
        armed = null;
        fire();
        return true;
    }

    /**
     * A left click on a node in the Select tool while an axis tool waits: aligns the selection on it.
     * @return true when the click was taken
     */
    public static boolean pickReference(MapNode reference) {
        if (armed == null || reference == null) return false;
        Tool tool = armed;
        armed = null;
        if (!multiSelectList.isEmpty()) {
            applyMoves(LineAligner.axisMoves(new ArrayList<>(multiSelectList), tool.axis, reference), "Aligning {} nodes on a reference node");
        }
        fire();
        return true;
    }

    private static void applyMoves(List<LineAligner.NodeMove> moves, String log) {
        if (moves.isEmpty()) return;
        LOG.info(log, moves.size());
        suspendAutoSaving();
        changeManager.addChangeable(new LineAlignmentChanger(moves));
        LineAligner.apply(moves);
        for (LineAligner.NodeMove move : moves) checkNodeOverlap(move.node);
        if (curveManager != null && curveManager.isCurvePreviewCreated()) curveManager.updateAllCurves();
        setStale(true);
        resumeAutoSaving();
        if (editorSplitPane != null) getMapPanel().repaint();
    }

    private static void fixHeight() {
        boolean wasStale = isStale();
        suspendAutoSaving();
        List<GroundHeight.Change> changes = GroundHeight.apply(new ArrayList<>(multiSelectList), MapPanel::getYValueFromHeightMap);
        if (!changes.isEmpty()) {
            changeManager.addChangeable(new GroundHeight.Changer(changes, wasStale));
            setStale(true);
        }
        resumeAutoSaving();
        if (editorSplitPane != null) getMapPanel().repaint();
    }

    /** While an axis tool waits: the dashed line through the hovered node that the selection would join. */
    public static void drawReferenceGuide(Graphics g, MapNode hovered) {
        if (armed == null || hovered == null || armed.axis == LineAligner.Axis.Y) return;
        Graphics2D g2 = (Graphics2D) g.create();
        Point p = worldPosToScreenPos(hovered.x, hovered.z);
        g2.setComposite(AlphaComposite.SrcOver.derive(0.5f));
        g2.setStroke(new BasicStroke(3, BasicStroke.CAP_BUTT, BasicStroke.JOIN_ROUND, 1.0f, new float[]{8f, 0f, 4f}, 3f));
        g2.setColor(Color.WHITE);
        if (armed.axis == LineAligner.Axis.Z) g2.drawLine(0, p.y, getMapPanel().getWidth(), p.y);
        else g2.drawLine(p.x, 0, p.x, getMapPanel().getHeight());
        g2.dispose();
    }
}
