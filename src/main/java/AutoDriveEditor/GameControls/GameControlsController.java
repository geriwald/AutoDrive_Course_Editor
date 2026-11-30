package AutoDriveEditor.GameControls;

import java.util.List;
import java.util.Set;

import static AutoDriveEditor.GameControls.GameModifier.*;

/**
 * Mouse handling of AutoDrive's in-game editor (extended editor mode), ported
 * from AutoDriveHud:mouseEvent() in FS25_AutoDrive 3.0.1.4 (scripts/Hud.lua).
 * <p>
 * The steps of a left click run in the same order as in the game, so that
 * one click can, like in the game, select a node and then act on it.
 * docs/game-controls-mode.md lists every gesture.
 * <p>
 * Differences with the game, all on purpose (the gestures run in the editor's Select tool):
 * <ul>
 *     <li>a plain click belongs to the Select tool: it neither starts nor ends a
 *     connection; a node becomes pending with left Ctrl + click (a chain start);</li>
 *     <li>a right drag on a selected node moves the whole selection; the left
 *     button selects, the right drag pans from empty space;</li>
 *     <li>left Ctrl + right click adds or edits a destination, left Alt + right
 *     click removes it (the game only does this from HUD buttons, on the
 *     waypoint closest to the vehicle).</li>
 *     <li>left Shift + click is a selection click; with a chain under way its node joins
 *     the selection. It replaces the game's subprio toggles (single node and section);</li>
 *     <li>Escape (see {@link #cancel()}), a plain right click and a plain left click
 *     drop the pending node.</li>
 * </ul>
 *
 * @param <N> the node type
 */
public class GameControlsController<N> {

    private final GameGraph<N> graph;

    // AutoDrive's vehicle.ad.selectedNodeId and vehicle.ad.newcreated
    private N selected;
    private N chainAnchor;

    // node under a pressed button, that a drag will move
    private N moveCandidate;
    private GameMouseButton moveButton;
    private boolean moving;
    // the pointer travelled between the press and the release: a drag, not a click
    private boolean dragged;

    public GameControlsController(GameGraph<N> graph) {
        this.graph = graph;
    }

    public N getSelected() { return selected; }

    public boolean isChaining() { return chainAnchor != null && selected == chainAnchor; }

    public boolean isMoving() { return moving; }

    /**
     * Forgets the selected node (and the chain) without touching the network.
     *
     * @return true when something was pending
     */
    public boolean cancel() {
        boolean pending = selected != null;
        selected = null;
        chainAnchor = null;
        return pending;
    }

    public void reset() {
        selected = null;
        chainAnchor = null;
        moveCandidate = null;
        moveButton = null;
        moving = false;
        dragged = false;
    }

    private void dropRemovedNodes() {
        if (selected != null && !graph.exists(selected)) selected = null;
        if (chainAnchor != null && !graph.exists(chainAnchor)) chainAnchor = null;
    }

    /**
     * A mouse button went down.
     *
     * @param hovered the node under the mouse, or null
     * @param middleIsPan true when the middle button pans the map
     * @return true when the press is used to move a node, so the map must not pan
     */
    public boolean mousePressed(GameMouseButton button, Set<GameModifier> mods, N hovered, boolean middleIsPan) {
        dropRemovedNodes();
        if (moveCandidate == null) dragged = false;
        if (hovered == null || moveCandidate != null || !canHoldDuringMove(mods)) return false;
        // the left button pans the map, as does the middle one when it is the pan button
        if (button == GameMouseButton.LEFT || (button == GameMouseButton.MIDDLE && middleIsPan)) return false;
        moveCandidate = hovered;
        moveButton = button;
        moving = false;
        return true;
    }

    // left Shift keeps the height and left Alt skips node snapping, so they may already be down on the press
    private static boolean canHoldDuringMove(Set<GameModifier> mods) {
        for (GameModifier m : mods) if (m != LEFT_SHIFT && m != LEFT_ALT) return false;
        return true;
    }

    /** Forgets a press that would have moved a node; the press is handled as a click instead. */
    public void cancelMove() {
        moveCandidate = null;
        moveButton = null;
        moving = false;
        dragged = false;
    }

    /**
     * The mouse moved far enough with a button held to count as a drag.
     *
     * @return true when a node is being moved
     */
    public boolean mouseDragged(Set<GameModifier> mods, double worldX, double worldZ) {
        dragged = true;
        if (moveCandidate == null) return false;
        if (!moving) {
            moving = true;
            graph.startMove(moveCandidate);
        }
        // like AutoDrive.moveNodeToMousePos(): left Shift keeps the height
        graph.moveNode(moveCandidate, worldX, worldZ, mods.contains(LEFT_SHIFT));
        return true;
    }

    /**
     * A mouse button went up.
     *
     * @param hovered the node under the mouse, or null
     * @return true when the release did something
     */
    public boolean mouseReleased(GameMouseButton button, Set<GameModifier> mods, N hovered, double worldX, double worldZ) {
        dropRemovedNodes();
        if (moveCandidate != null && button == moveButton) {
            N moved = moveCandidate;
            boolean wasMoving = moving;
            moveCandidate = null;
            moveButton = null;
            moving = false;
            if (wasMoving) {
                graph.finishMove(moved);
                return true;
            }
        }
        // a pan drag ends with a release too, and it must not cancel the selection
        if (dragged) {
            dragged = false;
            return false;
        }
        if (button == GameMouseButton.LEFT) return leftClick(mods, hovered, worldX, worldZ);
        if (button == GameMouseButton.RIGHT) return rightClick(mods, hovered);
        return false;
    }

    private static boolean only(Set<GameModifier> mods, GameModifier... wanted) {
        if (mods.size() != wanted.length) return false;
        for (GameModifier m : wanted) if (!mods.contains(m)) return false;
        return true;
    }

    /** True when a left click with these keys, on this node or on empty ground (null), creates a node. */
    public boolean wouldCreateNode(Set<GameModifier> mods, N hovered) {
        return hovered == null && mods.contains(LEFT_CTRL);
    }

    private boolean leftClick(Set<GameModifier> mods, N hovered, double worldX, double worldZ) {
        boolean lShift = mods.contains(LEFT_SHIFT);
        boolean lCtrl = mods.contains(LEFT_CTRL);
        boolean lAlt = mods.contains(LEFT_ALT);
        boolean rShift = mods.contains(RIGHT_SHIFT);
        boolean acted = false;
        boolean adjustedPaths = false;

        // editor addition, in place of the game's subprio toggles: in the Select tool a left Shift + click
        // selects; the tool toggles the clicked node itself, this drops the pending node into the selection
        if (only(mods, LEFT_SHIFT) && hovered != null) {
            if (selected == null) return false;
            N pending = selected;
            selected = null;
            chainAnchor = null;
            if (pending != hovered) graph.selectNodes(List.of(pending));
            return true;
        }

        // mouseEventResetSelectedNode(): a plain click ends a chain of new nodes
        if (mods.isEmpty() && chainAnchor != null && selected == chainAnchor) {
            selected = null;
            chainAnchor = null;
            acted = true;
        }

        // editor rule: a plain click belongs to the Select tool; it ends the pending node
        if (mods.isEmpty() && selected != null) {
            selected = null;
            chainAnchor = null;
            return true;
        }

        if (hovered != null && selected != null) {
            // mouseEventSelectOrConnectWaypoint(), from a node made pending by left Ctrl + click:
            // right Shift connects in reverse, left Ctrl + left Alt dual. Nothing starts a connection here.
            boolean connectReverse = only(mods, RIGHT_SHIFT);
            boolean connectDual = !lShift && lCtrl && lAlt;
            if (connectReverse || connectDual) {
                if (selected != hovered) graph.toggleConnection(selected, hovered, rShift, connectDual);
                selected = null;
                adjustedPaths = true;
                acted = true;
            }
        }

        // mouseEventSetupAutoConnection(): left Ctrl on a node starts a chain from it
        if (only(mods, LEFT_CTRL) && selected == null && hovered != null) {
            chainAnchor = hovered;
            selected = hovered;
            acted = true;
        }

        // mouseEventCreateWaypoint(): left Ctrl on empty ground
        if (wouldCreateNode(mods, hovered)) {
            boolean subprio = lShift && !rShift;
            boolean dual = lAlt && !rShift;
            N from = (chainAnchor != null && selected == chainAnchor) ? chainAnchor : null;
            N created = graph.createNode(worldX, worldZ, subprio, from, rShift, dual);
            if (created != null) {
                chainAnchor = created;
                selected = created;
            }
            acted = true;
        }

        // mouseEventDeleteWaypoint()
        if (only(mods, LEFT_ALT) && hovered != null && selected == null && !adjustedPaths) {
            if (chainAnchor == hovered) chainAnchor = null;
            graph.deleteNodes(List.of(hovered));
            acted = true;
        }

        // AutoDrive.handleWayPointSection()
        if (selected != null && hovered != null && selected != hovered) {
            int direction = GameConnections.junctionDirection(graph, selected, hovered);
            if (direction > GameConnections.NO_JUNCTION && direction < GameConnections.REVERSE) {
                List<N> section = GameConnections.sectionNodes(graph, selected, hovered, direction);
                if (only(mods, LEFT_CTRL)) {
                    int next = direction + 1;
                    if (next > GameConnections.DUAL) next = GameConnections.AHEAD;
                    if (section.size() > 2) graph.setSectionDirection(section, next);
                    selected = null;
                    acted = true;
                }
                if (only(mods, LEFT_SHIFT, LEFT_CTRL, LEFT_ALT)) {
                    List<N> toDelete = GameConnections.sectionNodesToDelete(graph, section);
                    if (!toDelete.isEmpty()) graph.deleteNodes(toDelete);
                    selected = null;
                    acted = true;
                }
            }
        }
        return acted;
    }

    // Editor addition: destinations from the map, see the class comment.
    // A plain right click, on a node or not, cancels a pending selection.
    private boolean rightClick(Set<GameModifier> mods, N hovered) {
        if (mods.isEmpty()) return cancel();
        if (hovered == null) return false;
        if (only(mods, LEFT_CTRL)) {
            graph.addOrEditMarker(hovered);
            return true;
        }
        if (only(mods, LEFT_ALT)) {
            graph.deleteMarker(hovered);
            return true;
        }
        return false;
    }
}
