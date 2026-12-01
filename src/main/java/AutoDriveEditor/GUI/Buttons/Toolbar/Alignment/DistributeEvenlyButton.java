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
import static AutoDriveEditor.Managers.ShortcutManager.ShortcutID.DISTRIBUTE_NODES_EVENLY_SHORTCUT;
import static AutoDriveEditor.Managers.ShortcutManager.getUserShortcutByID;
import static AutoDriveEditor.Managers.ShortcutManager.registerShortcut;

/**
 * Spreads the selected nodes evenly between the two ends (see EvenSpacer).
 * Same flow as the other align tools: area select with the right mouse, hover
 * a selected node to preview the new positions, left-click to apply.
 */
public class DistributeEvenlyButton extends AlignBaseButton {

    private static final int GHOST_DIAMETER = 10;

    private MapNode hoveredNode;

    public DistributeEvenlyButton(JPanel panel) {
        ScaleAnimIcon animIcon = createScaleAnimIcon(BUTTON_ALIGN_DISTRIBUTE_ICON, false);
        button = createAnimToggleButton(animIcon, panel, null, null,  false, false, this);
        direction = ALIGN_NONE;

        Shortcut shortcut = getUserShortcutByID(DISTRIBUTE_NODES_EVENLY_SHORTCUT);
        if (shortcut != null) {
            Action buttonAction = new AbstractAction() {
                @Override
                public void actionPerformed(ActionEvent e) {
                    if (button.isEnabled() && !button.isSelected()) {
                        buttonManager.makeCurrent(buttonNode);
                    } else {
                        buttonManager.deSelectAll();
                    }
                }
            };
            registerShortcut(this, shortcut, buttonAction, getMapPanel());
        }
    }

    @Override
    public ToolControls controls() { return ToolControls.onSelection(new GestureRow(GestureRow.Mouse.LEFT_CLICK, "controls_spread_click")); }

    @Override
    public String getButtonID() { return "DistributeEvenlyButton"; }

    @Override
    public String getButtonAction() { return "ActionButton"; }

    @Override
    public String getButtonPanel() { return "Alignment"; }

    @Override
    public String getInfoText() { return getLocaleString("toolbar_align_distribute_infotext"); }

    @Override
    protected void adjustNodesTo(MapNode toNode) {
        List<LineAligner.NodeMove> moves = EvenSpacer.computeMoves(multiSelectList, MapPanel::getYValueFromHeightMap);
        hoveredNode = null;
        if (moves.isEmpty()) return;
        LOG.info("Spreading {} nodes evenly", moves.size());
        changeManager.addChangeable(new LineAlignmentChanger(moves));
        EvenSpacer.apply(moves);
        for (LineAligner.NodeMove move : moves) {
            checkNodeOverlap(move.node);
        }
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
        // the preview skips the heightmap: only X/Z are drawn
        List<LineAligner.NodeMove> preview = EvenSpacer.computeMoves(multiSelectList, LineAligner.NO_HEIGHTMAP);
        if (preview.isEmpty()) return;

        Graphics2D gTemp = (Graphics2D) g.create();
        gTemp.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        gTemp.setComposite(AlphaComposite.SrcOver.derive(0.7f));
        gTemp.setStroke(new BasicStroke(2));
        gTemp.setColor(Color.WHITE);
        for (LineAligner.NodeMove move : preview) {
            Point p = worldPosToScreenPos(move.newX, move.newZ);
            gTemp.drawOval(p.x - GHOST_DIAMETER / 2, p.y - GHOST_DIAMETER / 2, GHOST_DIAMETER, GHOST_DIAMETER);
        }
        gTemp.dispose();
    }

    @Override
    public String buildToolTip() {
        Shortcut s = ShortcutManager.getUserShortcutByID(DISTRIBUTE_NODES_EVENLY_SHORTCUT);
        if (s != null) {
            return getLocaleString("toolbar_align_distribute_tooltip") + "\n\n( Shortcut: " + s.getShortcutString() + " )";
        } else {
            return getLocaleString("toolbar_align_distribute_tooltip");
        }
    }
}
