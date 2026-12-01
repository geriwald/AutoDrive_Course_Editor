package AutoDriveEditor.GUI.Buttons.Toolbar.Alignment;

import AutoDriveEditor.GUI.Help.GestureRow;
import AutoDriveEditor.GUI.Help.ToolControls;
import AutoDriveEditor.Classes.KeyBinds.Shortcut;
import AutoDriveEditor.Classes.UI_Components.ScaleAnimIcon;
import AutoDriveEditor.GUI.Buttons.AlignBaseButton;
import AutoDriveEditor.GUI.MapPanel;
import AutoDriveEditor.Managers.ShortcutManager;
import AutoDriveEditor.RoadNetwork.MapNode;

import javax.swing.*;
import java.awt.*;
import java.awt.event.ActionEvent;
import java.awt.event.MouseEvent;
import java.util.List;

import static AutoDriveEditor.AutoDriveEditor.*;
import static AutoDriveEditor.Classes.Util_Classes.LoggerUtils.LOG;
import static AutoDriveEditor.GUI.MapPanel.getNodeAtScreenPosition;
import static AutoDriveEditor.GUI.MapPanel.worldPosToScreenPos;
import static AutoDriveEditor.Locale.LocaleManager.getLocaleString;
import static AutoDriveEditor.Managers.IconManager.*;
import static AutoDriveEditor.Managers.MultiSelectManager.isMultipleSelected;
import static AutoDriveEditor.Managers.MultiSelectManager.multiSelectList;
import static AutoDriveEditor.Managers.ScanManager.checkNodeOverlap;
import static AutoDriveEditor.Managers.ShortcutManager.ShortcutID.ALIGN_NODES_ON_LINE_SHORTCUT;
import static AutoDriveEditor.Managers.ShortcutManager.getUserShortcutByID;
import static AutoDriveEditor.Managers.ShortcutManager.registerShortcut;

/**
 * Aligns the selected nodes on the straight line joining the first and the
 * last one. Same flow as the other align tools: area select with the right
 * mouse, then left-click a node to apply. The clicked node only triggers the
 * action, the line comes from the selection (see LineAligner).
 */
public class LineAlignButton extends AlignBaseButton {

    private MapNode hoveredNode;

    public LineAlignButton(JPanel panel) {
        ScaleAnimIcon animLineAlignIcon = createScaleAnimIcon(BUTTON_ALIGN_LINE_ICON, false);
        button = createAnimToggleButton(animLineAlignIcon, panel, null, null,  false, false, this);
        direction = ALIGN_NONE;

        Shortcut lineAlignShortcut = getUserShortcutByID(ALIGN_NODES_ON_LINE_SHORTCUT);
        if (lineAlignShortcut != null) {
            Action lineAlignButtonAction = new AbstractAction() {
                @Override
                public void actionPerformed(ActionEvent e) {
                    if (button.isEnabled() && !button.isSelected()) {
                        buttonManager.makeCurrent(buttonNode);
                    } else {
                        buttonManager.deSelectAll();
                    }
                }
            };
            registerShortcut(this, lineAlignShortcut, lineAlignButtonAction, getMapPanel());
        }
    }

    @Override
    public ToolControls controls() { return ToolControls.onSelection(new GestureRow(GestureRow.Mouse.LEFT_CLICK, "controls_line_align_click")); }

    @Override
    public String getButtonID() { return "LineAlignButton"; }

    @Override
    public String getButtonAction() { return "ActionButton"; }

    @Override
    public String getButtonPanel() { return "Alignment"; }

    @Override
    public String getInfoText() { return getLocaleString("toolbar_align_line_infotext"); }

    @Override
    protected void adjustNodesTo(MapNode toNode) {
        List<LineAligner.NodeMove> moves = LineAligner.computeMoves(multiSelectList, MapPanel::getYValueFromHeightMap);
        if (moves.isEmpty()) return;
        LOG.info("Aligning {} nodes on a line", moves.size());
        changeManager.addChangeable(new LineAlignmentChanger(moves));
        LineAligner.apply(moves);
        for (LineAligner.NodeMove move : moves) {
            checkNodeOverlap(move.node);
        }
        hoveredNode = null;
    }

    @Override
    public void mouseMoved(MouseEvent e) {
        super.mouseMoved(e);
        MapNode node = (!multiSelectList.isEmpty() && isMultipleSelected) ? getNodeAtScreenPosition(e.getX(), e.getY()) : null;
        if (node != hoveredNode) {
            hoveredNode = node;
            getMapPanel().repaint();
        }
    }

    @Override
    public void drawToScreen(Graphics g) {
        super.drawToScreen(g);
        if (hoveredNode == null || multiSelectList.size() < 3 || !isMultipleSelected) return;
        MapNode[] ends = LineAligner.findEndpoints(multiSelectList);
        if (ends == null) return;

        Graphics2D gTemp = (Graphics2D) g.create();
        Point start = worldPosToScreenPos(ends[0].x, ends[0].z);
        Point end = worldPosToScreenPos(ends[1].x, ends[1].z);
        BasicStroke bsDash = new BasicStroke(3, BasicStroke.CAP_BUTT, BasicStroke.JOIN_ROUND, 1.0f, new float[]{8f, 0f, 4f}, 3f);
        gTemp.setComposite(AlphaComposite.SrcOver.derive(0.5f));
        gTemp.setStroke(bsDash);
        gTemp.setColor(Color.WHITE);
        gTemp.drawLine(start.x, start.y, end.x, end.y);
        gTemp.dispose();
    }

    @Override
    public String buildToolTip() {
        Shortcut s = ShortcutManager.getUserShortcutByID(ALIGN_NODES_ON_LINE_SHORTCUT);
        if (s != null) {
            return getLocaleString("toolbar_align_line_tooltip") + "\n\n( Shortcut: " + s.getShortcutString() + " )";
        } else {
            return getLocaleString("toolbar_align_line_tooltip");
        }
    }
}
