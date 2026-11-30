package AutoDriveEditor.GUI.Buttons.Toolbar.Alignment;

import AutoDriveEditor.Managers.ChangeManager;
import AutoDriveEditor.RoadNetwork.MapNode;

import java.util.ArrayList;
import java.util.Collection;
import java.util.List;

import static AutoDriveEditor.AutoDriveEditor.getMapPanel;
import static AutoDriveEditor.GUI.MapPanel.isStale;
import static AutoDriveEditor.GUI.MapPanel.setStale;
import static AutoDriveEditor.Managers.ScanManager.checkNodeOverlap;
import static AutoDriveEditor.XMLConfig.AutoSave.resumeAutoSaving;
import static AutoDriveEditor.XMLConfig.AutoSave.suspendAutoSaving;

/**
 * Undo/redo entry for the "align on line" tool. Unlike AlignmentChanger, each
 * node moves to its own position, so the exact positions before and after are
 * stored and restored instead of offsets.
 */
public class LineAlignmentChanger implements ChangeManager.Changeable {

    private final Boolean isStale;
    private final List<LineAligner.NodeMove> moves;

    public LineAlignmentChanger(List<LineAligner.NodeMove> moves) {
        this.isStale = isStale();
        this.moves = new ArrayList<>(moves);
    }

    @Override
    public Collection<MapNode> getChangedNodes() {
        List<MapNode> nodes = new ArrayList<>();
        for (LineAligner.NodeMove move : moves) nodes.add(move.node);
        return nodes;
    }

    void revertPositions() { LineAligner.revert(moves); }

    void reapplyPositions() { LineAligner.apply(moves); }

    public void undo() {
        suspendAutoSaving();
        revertPositions();
        for (LineAligner.NodeMove move : moves) checkNodeOverlap(move.node);
        setStale(this.isStale);
        resumeAutoSaving();
        getMapPanel().repaint();
    }

    public void redo() {
        suspendAutoSaving();
        reapplyPositions();
        for (LineAligner.NodeMove move : moves) checkNodeOverlap(move.node);
        setStale(true);
        resumeAutoSaving();
        getMapPanel().repaint();
    }
}
