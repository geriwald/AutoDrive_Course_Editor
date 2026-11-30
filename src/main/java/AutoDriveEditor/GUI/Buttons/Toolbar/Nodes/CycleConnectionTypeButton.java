package AutoDriveEditor.GUI.Buttons.Toolbar.Nodes;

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
import java.util.ArrayList;
import java.util.Collection;
import java.util.Iterator;
import java.util.LinkedHashSet;
import java.util.Set;

import static AutoDriveEditor.AutoDriveEditor.*;
import static AutoDriveEditor.GUI.MapPanel.*;
import static AutoDriveEditor.Locale.LocaleManager.getLocaleString;
import static AutoDriveEditor.Managers.MultiSelectManager.selectOnly;
import static AutoDriveEditor.Managers.IconManager.*;
import static AutoDriveEditor.Managers.ShortcutManager.ShortcutID.CYCLE_CONNECTION_TYPE_SHORTCUT;
import static AutoDriveEditor.Managers.ShortcutManager.getUserShortcutByID;
import static AutoDriveEditor.Managers.ShortcutManager.registerShortcut;
import static AutoDriveEditor.XMLConfig.AutoSave.resumeAutoSaving;
import static AutoDriveEditor.XMLConfig.AutoSave.suspendAutoSaving;

/**
 * Cycles the type of the selected connections: single, dual, reverse, then
 * single again. The selection works as for the Flip tool: the connection
 * under the mouse, or every connection crossed by an area selection.
 */
public final class CycleConnectionTypeButton extends ConnectionSelectBaseButton {

    private final ConnectionTypeCycler cycler = new ConnectionTypeCycler();

    public CycleConnectionTypeButton(JPanel panel) {
        ScaleAnimIcon animCycleIcon = createScaleAnimIcon(BUTTON_CYCLE_CONNECTION_TYPE_ICON, false);
        button = createAnimToggleButton(animCycleIcon, panel, null, null, false, false, this);

        Shortcut cycleShortcut = getUserShortcutByID(CYCLE_CONNECTION_TYPE_SHORTCUT);
        if (cycleShortcut != null) {
            Action cycleButtonAction = new AbstractAction() {
                @Override
                public void actionPerformed(ActionEvent e) {
                    if (button.isEnabled() && !button.isSelected()) {
                        buttonManager.makeCurrent(buttonNode);
                    } else {
                        buttonManager.deSelectAll();
                    }
                }
            };
            registerShortcut(this, cycleShortcut, cycleButtonAction, getMapPanel());
        }
    }

    @Override
    public String getButtonID() { return "CycleConnectionTypeButton"; }

    @Override
    public String getButtonAction() { return "ActionButton"; }

    @Override
    public String getButtonPanel() { return "Links"; }

    @Override
    public String getInfoText() { return getLocaleString("toolbar_nodes_cycle_type_infotext"); }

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
        ConnectionTypeCycler.LinkSnapshot before = new ConnectionTypeCycler.LinkSnapshot(nodes);
        Set<MapNode> changed = cycler.cycle(new ArrayList<>(connectionsList));
        resetConnectionList();
        if (!changed.isEmpty()) {
            changeManager.addChangeable(new CycleConnectionChanger(before, new ConnectionTypeCycler.LinkSnapshot(nodes)));
            // the cycled connections' nodes become the selection, as after Flip
            selectOnly(new ArrayList<>(changed));
            setStale(true);
        }
        getMapPanel().repaint();
    }

    // Keeps what the cycler can change, and hides it while the preview shows the result.
    @Override
    protected void filterConnections() {
        Iterator<Connection> iterator = connectionsList.iterator();
        while (iterator.hasNext()) {
            Connection connection = iterator.next();
            if (!connection.isSelectable() || ConnectionTypeCycler.kindOf(connection.getStartNode(), connection.getEndNode()) == null) {
                iterator.remove();
                continue;
            }
            connection.getStartNode().getPreviewConnectionHiddenList().add(connection.getEndNode());
        }
    }

    @Override
    public void drawToScreen(Graphics g) {
        if (buttonManager.getCurrentButton() != this || connectionsList.isEmpty()) return;
        Graphics2D g1 = (Graphics2D) g.create();
        g1.setStroke(new BasicStroke(nodeSizeScaledQuarter));
        for (ConnectionTypeCycler.Step step : cycler.plan(connectionsList)) {
            Connection.ConnectionType type = step.next == ConnectionTypeCycler.Kind.DUAL_LINK ? Connection.ConnectionType.DUAL
                    : step.next == ConnectionTypeCycler.Kind.REVERSE_LINK ? Connection.ConnectionType.REVERSE
                    : Connection.ConnectionType.REGULAR;
            Point start = worldPosToScreenPos(step.start.getX(), step.start.getZ());
            Point end = worldPosToScreenPos(step.end.getX(), step.end.getZ());
            drawArrowBetween(g1, start, end, type == Connection.ConnectionType.DUAL, getConnectionColour(step.start, step.end, type));
        }
        g1.dispose();
    }

    @Override
    public String buildToolTip() {
        Shortcut s = getUserShortcutByID(CYCLE_CONNECTION_TYPE_SHORTCUT);
        String tooltip = getLocaleString("toolbar_nodes_cycle_type_tooltip");
        return s != null ? tooltip + "\n\n( Shortcut: " + s.getShortcutString() + " )" : tooltip;
    }

    public static class CycleConnectionChanger implements ChangeManager.Changeable {
        private final ConnectionTypeCycler.LinkSnapshot before;
        private final ConnectionTypeCycler.LinkSnapshot after;
        private final boolean isStale;

        public CycleConnectionChanger(ConnectionTypeCycler.LinkSnapshot before, ConnectionTypeCycler.LinkSnapshot after) {
            this.before = before;
            this.after = after;
            this.isStale = isStale();
        }

        @Override
        public Collection<MapNode> getChangedNodes() { return after.getNodes(); }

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
