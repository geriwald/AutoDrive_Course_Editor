package AutoDriveEditor.GUI.Buttons.Toolbar.Nodes;

import AutoDriveEditor.Managers.ShortcutManager;
import AutoDriveEditor.GUI.Help.GestureRow;
import AutoDriveEditor.GUI.Help.ToolControls;
import AutoDriveEditor.Classes.UI_Components.ScaleAnimIcon;
import AutoDriveEditor.GUI.Buttons.BaseButton;
import AutoDriveEditor.RoadNetwork.MapNode;
import AutoDriveEditor.RoadNetwork.PathWalk;
import AutoDriveEditor.RoadNetwork.RoadMap;

import javax.swing.*;
import java.awt.event.MouseEvent;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.Set;

import static AutoDriveEditor.AutoDriveEditor.getMapPanel;
import static AutoDriveEditor.GUI.MapPanel.getNodeAtScreenPosition;
import static AutoDriveEditor.Locale.LocaleManager.getLocaleString;
import static AutoDriveEditor.Managers.IconManager.*;
import static AutoDriveEditor.Managers.MultiSelectManager.*;

public class MultiSelectButton extends BaseButton {

    public static final String STATE_EMPTY = ToolControls.STATE_EMPTY, STATE_SELECTED = ToolControls.STATE_SELECTED;

    private static final String PATH = "controls_select_double_click", PATH_ADD = "controls_select_shift_double_click";
    /** The resample preview is shown: Enter applies it, Esc cancels it. */
    public static final String STATE_RESAMPLE = "resample";
    private static final String RESAMPLE_ENTER = "controls_resample_enter", RESAMPLE_ESC = "controls_resample_esc";
    /** The merge preview is shown: Enter applies the merge, Esc cancels it. */
    public static final String STATE_MERGE = "merge";
    private static final String MERGE_ENTER = "controls_merge_enter", MERGE_ESC = "controls_merge_esc";
    /** An axis card of the Tools section (Align H, V) waits for the reference node; Align Z has its own. */
    public static final String STATE_ALIGN_AXIS = "alignAxis", STATE_ALIGN_HEIGHT = "alignHeight";
    private static final String AXIS_CLICK = "controls_align_line_click", HEIGHT_CLICK = "controls_align_height_click",
            REFERENCE_ESC = "controls_align_reference_esc";

    @Override
    public ToolControls controls() {
        // the selection rows are shared with the tools that work on a selection (ToolControls.onSelection)
        java.util.List<GestureRow> selection = ToolControls.selectionRows();
        String area = selection.get(0).meaningKey, clear = selection.get(1).meaningKey, esc = selection.get(2).meaningKey;
        ToolControls.Builder b = ToolControls.builder()
                .row(new GestureRow(GestureRow.Mouse.LEFT_CLICK, "controls_select_click"))
                .row(new GestureRow(GestureRow.Mouse.LEFT_DOUBLE_CLICK, PATH))
                .row(new GestureRow(GestureRow.Mouse.LEFT_DOUBLE_CLICK, PATH_ADD, "Shift"))
                .row(selection.get(0))
                .row(ToolControls.moveRow());
        boolean middlePans = AutoDriveEditor.GUI.Help.MouseControls.middlePans(AutoDriveEditor.XMLConfig.EditorXML.bMiddleMouseMove);
        if (middlePans) b.row(new GestureRow(GestureRow.Mouse.MIDDLE_DRAG, "help_mouse_pan"));
        return b.row(new GestureRow(GestureRow.Mouse.WHEEL, "help_mouse_wheel_zoom"))
                .row(selection.get(1))
                .row(selection.get(2))
                .row(GestureRow.keys("controls_delete_key", "Delete"))
                .row(GestureRow.keys(RESAMPLE_ENTER, "Enter"))
                .row(GestureRow.keys(RESAMPLE_ESC, "Esc"))
                .row(GestureRow.keys(MERGE_ENTER, "Enter"))
                .row(GestureRow.keys(MERGE_ESC, "Esc"))
                .row(new GestureRow(GestureRow.Mouse.LEFT_CLICK, AXIS_CLICK))
                .row(new GestureRow(GestureRow.Mouse.LEFT_CLICK, HEIGHT_CLICK))
                .row(GestureRow.keys(REFERENCE_ESC, "Esc"))
                .state(STATE_EMPTY, "controls_select_click", PATH, PATH_ADD, area, ToolControls.moveRow().meaningKey)
                .state(STATE_SELECTED, "controls_select_click", PATH, PATH_ADD, area, ToolControls.moveRow().meaningKey,
                        clear, esc, "controls_delete_key")
                .state(STATE_RESAMPLE, "controls_select_click", PATH, PATH_ADD, area, RESAMPLE_ENTER, RESAMPLE_ESC)
                .state(STATE_MERGE, "controls_select_click", PATH, PATH_ADD, area, MERGE_ENTER, MERGE_ESC)
                .state(STATE_ALIGN_AXIS, AXIS_CLICK, REFERENCE_ESC)
                .state(STATE_ALIGN_HEIGHT, HEIGHT_CLICK, REFERENCE_ESC)
                // one source per mode: the preview shown decides which Enter and Esc rows apply
                .stateFrom(MultiSelectButton::controlState)
                .build();
    }

    private static String controlState() {
        SelectionTools.Tool waiting = SelectionTools.armed();
        if (waiting != null) return waiting == SelectionTools.Tool.ALIGN_Z ? STATE_ALIGN_HEIGHT : STATE_ALIGN_AXIS;
        return ResamplePreview.isMerging() ? STATE_MERGE : ResamplePreview.isActive() ? STATE_RESAMPLE : ToolControls.selectionState();
    }

    @Override
    public String getButtonID() { return "MultiSelectButton"; }

    @Override
    public String getButtonAction() { return "ActionButton"; }

    @Override
    public String getButtonPanel() { return "Nodes"; }

    @Override
    public String getInfoText() { return getLocaleString("toolbar_nodes_select_infotext"); }

    @Override
    public Boolean useMultiSelection() { return true; }

    @Override
    public Boolean usePanelEdgeScrolling() { return true; }

    public MultiSelectButton(JPanel panel) {
        // one fixed icon: a toolbar icon never follows the tool's settings (spec 3.1)
        ScaleAnimIcon icon = createScaleAnimIcon(SELECTION_ICON, false);
        button = createAnimToggleButton(icon, panel, null, null, false, false, this);
        // the shape is chosen in the Tool panel; the saved choice applies at once
        setUseRectangularSelection(AutoDriveEditor.XMLConfig.EditorXML.bUseRectangularSelection);
        ResamplePreview.install();
        // a new selection is no longer the one the axis card was clicked for
        onSelectionChanged(SelectionTools::cancelReference);
    }

    /** Another tool, or no tool: a resample preview is applied, never dropped (as pending paths are). */
    @Override
    public void onButtonDeselect() {
        super.onButtonDeselect();
        ResamplePreview.apply();
        SelectionTools.cancelReference();
    }

    private MapNode hovered;

    @Override
    public void mouseMoved(MouseEvent e) {
        if (SelectionTools.armed() == null) return;
        MapNode node = getNodeAtScreenPosition(e.getX(), e.getY());
        if (node != hovered) {
            hovered = node;
            getMapPanel().repaint();
        }
    }

    @Override
    public void drawToScreen(java.awt.Graphics g) {
        ResamplePreview.draw(g);
        SelectionTools.drawReferenceGuide(g, hovered);
    }

    @Override
    public JComponent createToolOptions() { return new AutoDriveEditor.GUI.ToolPanel.SelectOptionsPage(() -> {}); }

    @Override
    public void mousePressed(MouseEvent e) {
        MapNode selectedNode = getNodeAtScreenPosition(e.getX(), e.getY());
        // an axis card waits: the clicked node is the reference, the selection stays as it is
        if (e.getButton() == MouseEvent.BUTTON1 && SelectionTools.pickReference(selectedNode)) {
            hovered = null;
            return;
        }
        if (selectedNode != null ) {
            if (selectedNode.isSelectable() && e.getButton() == MouseEvent.BUTTON1 && e.getClickCount() >= 2) {
                // the first click of the double-click toggled the node; the path decides now
                selectPath(selectedNode, e.isShiftDown());
                return;
            }
            if (selectedNode.isSelectable()) {
                if (!multiSelectList.contains(selectedNode)) {
                    addToMultiSelectList(selectedNode);
                    selectedNode.setSelected(true);
                } else {
                    removeFromMultiSelectList(selectedNode);
                    selectedNode.setSelected(false);
                }
                getMapPanel().repaint();
            }
        }
    }

    /**
     * Selects the path through the node (see {@link PathWalk}), in place of the selection, or added
     * to it with Shift: one selection change.
     */
    public static void selectPath(MapNode node, boolean add) {
        Set<MapNode> nodes = new LinkedHashSet<>();
        if (add) nodes.addAll(multiSelectList);
        for (MapNode n : new PathWalk(RoadMap.networkNodesList).fromNode(node).nodes) if (n.isSelectable()) nodes.add(n);
        selectOnly(new ArrayList<>(nodes));
    }

    @Override
    protected ShortcutManager.ShortcutID toolTipShortcut() { return ShortcutManager.ShortcutID.SELECT_SHORTCUT; }
}
