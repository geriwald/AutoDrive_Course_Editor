package AutoDriveEditor.GUI.Buttons.Toolbar.Nodes;

import AutoDriveEditor.GUI.Help.ToolControls;
import AutoDriveEditor.Classes.KeyBinds.Shortcut;
import AutoDriveEditor.Classes.UI_Components.ScaleAnimIcon;
import AutoDriveEditor.GUI.Buttons.ConnectionSelectBaseButton;
import AutoDriveEditor.Managers.ChangeManager;
import AutoDriveEditor.RoadNetwork.Connection;
import AutoDriveEditor.RoadNetwork.MapNode;

import javax.swing.*;
import java.awt.*;
import java.awt.event.ActionEvent;
import java.awt.event.MouseEvent;
import java.util.*;
import java.util.List;

import static AutoDriveEditor.AutoDriveEditor.*;
import static AutoDriveEditor.GUI.MapPanel.*;
import static AutoDriveEditor.Locale.LocaleManager.getLocaleString;
import static AutoDriveEditor.Managers.IconManager.*;
import static AutoDriveEditor.Managers.ShortcutManager.ShortcutID.CUT_LINK_SHORTCUT;
import static AutoDriveEditor.Managers.ShortcutManager.getUserShortcutByID;
import static AutoDriveEditor.Managers.ShortcutManager.registerShortcut;
import static AutoDriveEditor.XMLConfig.AutoSave.resumeAutoSaving;
import static AutoDriveEditor.XMLConfig.AutoSave.suspendAutoSaving;

/**
 * Cuts links: the link under the mouse, or every link an area selection crosses, goes
 * away on release, whatever its type. The selection works as for the Flip tool; the
 * links to be cut show dashed in red first. The nodes stay.
 */
public final class CutLinkButton extends ConnectionSelectBaseButton {

    private static final Color PREVIEW = new Color(230, 40, 40);

    public CutLinkButton(JPanel panel) {
        ScaleAnimIcon animCutIcon = createScaleAnimIcon(BUTTON_CUT_LINK_ICON, false);
        button = createAnimToggleButton(animCutIcon, panel, null, null, false, false, this);

        Shortcut cutShortcut = getUserShortcutByID(CUT_LINK_SHORTCUT);
        if (cutShortcut != null) {
            Action cutButtonAction = new AbstractAction() {
                @Override
                public void actionPerformed(ActionEvent e) {
                    if (button.isEnabled() && !button.isSelected()) {
                        buttonManager.makeCurrent(buttonNode);
                    } else {
                        buttonManager.deSelectAll();
                    }
                }
            };
            registerShortcut(this, cutShortcut, cutButtonAction, getMapPanel());
        }
    }

    @Override
    public ToolControls controls() { return ToolControls.simple("controls_cut_click", "controls_cut_drag", true); }

    @Override
    public String getButtonID() { return "CutLinkButton"; }

    @Override
    public String getButtonAction() { return "ActionButton"; }

    @Override
    public String getButtonPanel() { return "Links"; }

    @Override
    public String getInfoText() { return getLocaleString("toolbar_nodes_cut_link_infotext"); }

    @Override
    public Integer getLineDetectionInterval() { return 20; }

    @Override
    public Boolean showHoverNodeSelect() { return false; }

    @Override
    public void onButtonSelect() {
        connectionTypeFilter = Connection.ConnectionType.NONE;
    }

    @Override
    public void mouseReleased(MouseEvent e) {
        if (connectionsList.isEmpty()) return;
        Set<MapNode> nodes = new LinkedHashSet<>();
        for (Connection connection : connectionsList) {
            nodes.add(connection.getStartNode());
            nodes.add(connection.getEndNode());
        }
        ConnectionCutter.LinkSnapshot before = new ConnectionCutter.LinkSnapshot(nodes);
        List<Connection> selection = new ArrayList<>(connectionsList);
        resetConnectionList();
        CutLinkChanger changer = new CutLinkChanger(before, null);
        ConnectionCutter.cut(selection);
        changer.after = new ConnectionCutter.LinkSnapshot(nodes);
        changeManager.addChangeable(changer);
        setStale(true);
        getMapPanel().repaint();
    }

    @Override
    protected void filterConnections() {
        connectionsList.removeIf(connection -> !connection.isSelectable());
    }

    @Override
    public void drawToScreen(Graphics g) {
        if (buttonManager.getCurrentButton() != this || connectionsList.isEmpty()) return;
        Graphics2D g2 = (Graphics2D) g.create();
        g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        float width = Math.max(2f, (float) nodeSizeScaledQuarter);
        g2.setStroke(new BasicStroke(width, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND, 1f, new float[]{width * 2, width * 2}, 0f));
        g2.setColor(PREVIEW);
        for (MapNode[] pair : ConnectionCutter.pairs(connectionsList)) {
            Point start = worldPosToScreenPos(pair[0].getX(), pair[0].getZ());
            Point end = worldPosToScreenPos(pair[1].getX(), pair[1].getZ());
            g2.drawLine(start.x, start.y, end.x, end.y);
        }
        g2.dispose();
    }

    @Override
    public String buildToolTip() {
        Shortcut s = getUserShortcutByID(CUT_LINK_SHORTCUT);
        String tooltip = getLocaleString("toolbar_nodes_cut_link_tooltip");
        return s != null ? tooltip + "\n\n( Shortcut: " + s.getShortcutString() + " )" : tooltip;
    }

    public static class CutLinkChanger implements ChangeManager.Changeable {
        @Override
        public boolean selectsAffectedNodes() { return false; }

        private final ConnectionCutter.LinkSnapshot before;
        ConnectionCutter.LinkSnapshot after;
        private final boolean isStale;

        public CutLinkChanger(ConnectionCutter.LinkSnapshot before, ConnectionCutter.LinkSnapshot after) {
            this.before = before;
            this.after = after;
            this.isStale = isStale();
        }

        @Override
        public Collection<MapNode> getChangedNodes() { return before.getNodes(); }

        public void undo() {
            suspendAutoSaving();
            before.restore();
            setStale(this.isStale);
            resumeAutoSaving();
            getMapPanel().repaint();
        }

        public void redo() {
            suspendAutoSaving();
            after.restore();
            setStale(true);
            resumeAutoSaving();
            getMapPanel().repaint();
        }
    }
}
