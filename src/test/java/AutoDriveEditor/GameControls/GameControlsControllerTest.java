package AutoDriveEditor.GameControls;

import AutoDriveEditor.GameControls.FakeGraph.Node;
import org.junit.Before;
import org.junit.Test;

import java.util.EnumSet;
import java.util.List;
import java.util.Set;

import static AutoDriveEditor.GameControls.GameModifier.*;
import static AutoDriveEditor.GameControls.GameMouseButton.*;
import static org.junit.Assert.*;

/**
 * The gesture table of docs/game-controls-mode.md, one test per row.
 */
public class GameControlsControllerTest {

    private FakeGraph graph;
    private GameControlsController<Node> controller;
    private Node a, b;

    @Before
    public void setUp() {
        graph = new FakeGraph();
        controller = new GameControlsController<>(graph);
        a = graph.node("A");
        b = graph.node("B");
    }

    private static Set<GameModifier> mods(GameModifier... m) {
        Set<GameModifier> set = EnumSet.noneOf(GameModifier.class);
        set.addAll(List.of(m));
        return set;
    }

    /** a click: press and release without moving */
    private void click(GameMouseButton button, Node hovered, GameModifier... m) {
        controller.mousePressed(button, mods(m), hovered, true);
        controller.mouseReleased(button, mods(m), hovered, 10, 20);
    }

    private void leftClick(Node hovered, GameModifier... m) { click(LEFT, hovered, m); }

    @Test
    public void clickSelectsANode() {
        leftClick(a);
        assertSame(a, controller.getSelected());
        assertTrue(graph.log.isEmpty());
    }

    @Test
    public void clickSecondNodeConnectsOneWayAndUnselects() {
        leftClick(a);
        leftClick(b);
        assertEquals(List.of("toggle A->B"), graph.log);
        assertEquals(List.of(b), a.out);
        assertEquals(List.of(a), b.in);
        assertNull(controller.getSelected());
    }

    @Test
    public void clickingAnExistingConnectionAgainRemovesIt() {
        graph.link(a, b);
        leftClick(a);
        leftClick(b);
        assertTrue(a.out.isEmpty());
        assertTrue(b.in.isEmpty());
    }

    @Test
    public void clickSameNodeTwiceUnselectsWithoutConnecting() {
        leftClick(a);
        leftClick(a);
        assertNull(controller.getSelected());
        assertTrue(graph.log.isEmpty());
    }

    @Test
    public void ctrlAltClickConnectsDual() {
        leftClick(a);
        leftClick(b, LEFT_CTRL, LEFT_ALT);
        assertEquals(List.of("toggle A->B dual"), graph.log);
        assertEquals(List.of(b), a.out);
        assertEquals(List.of(a), b.out);
    }

    @Test
    public void ctrlAltClickAlsoSelectsTheFirstNode() {
        leftClick(a, LEFT_CTRL, LEFT_ALT);
        assertSame(a, controller.getSelected());
    }

    @Test
    public void rightShiftClickConnectsReverse() {
        leftClick(a);
        leftClick(b, RIGHT_SHIFT);
        assertEquals(List.of("toggle A->B reverse"), graph.log);
        assertEquals(List.of(b), a.out);
        assertTrue("a reverse link has no incoming entry", b.in.isEmpty());
    }

    @Test
    public void leftShiftClickOnANodeSelectsItWithTheSelectTool() {
        leftClick(a, LEFT_SHIFT);
        assertEquals(List.of("select [A]"), graph.log);
        assertFalse("no longer the game's subprio toggle", a.subprio);
        assertNull(controller.getSelected());
    }

    @Test
    public void leftShiftClickWithAPendingNodeCancelsItAndSelectsBoth() {
        leftClick(a);
        leftClick(b, LEFT_SHIFT);
        assertEquals(List.of("select [A, B]"), graph.log);
        assertTrue("no connection", a.out.isEmpty());
        assertNull(controller.getSelected());
    }

    @Test
    public void leftShiftClickOnThePendingNodeSelectsItOnce() {
        leftClick(a);
        leftClick(a, LEFT_SHIFT);
        assertEquals(List.of("select [A]"), graph.log);
        assertNull(controller.getSelected());
    }

    @Test
    public void leftShiftClickEndsAChainAndSelectsItsLastNodeWithTheClickedOne() {
        leftClick(a, LEFT_CTRL);
        leftClick(b, LEFT_SHIFT);
        assertEquals(List.of("select [A, B]"), graph.log);
        assertFalse(controller.isChaining());
    }

    @Test
    public void leftShiftClickOnEmptyGroundDoesNothing() {
        leftClick(a);
        leftClick(null, LEFT_SHIFT);
        assertTrue(graph.log.isEmpty());
        assertSame(a, controller.getSelected());
    }

    @Test
    public void leftAltClickDeletesTheNode() {
        leftClick(a, LEFT_ALT);
        assertEquals(List.of("delete [A]"), graph.log);
        assertFalse(graph.exists(a));
    }

    @Test
    public void ctrlClickOnEmptyGroundCreatesANodeAndSelectsIt() {
        leftClick(null, LEFT_CTRL);
        assertEquals(List.of("create new1"), graph.log);
        assertEquals("new1", controller.getSelected().name);
        assertTrue(controller.isChaining());
    }

    @Test
    public void ctrlClicksChainNewNodes() {
        leftClick(null, LEFT_CTRL);
        leftClick(null, LEFT_CTRL);
        leftClick(null, LEFT_CTRL);
        assertEquals(List.of("create new1", "create new2 from new1", "create new3 from new2"), graph.log);
    }

    @Test
    public void ctrlClickOnANodeStartsAChainFromIt() {
        leftClick(a, LEFT_CTRL);
        leftClick(null, LEFT_CTRL);
        assertEquals(List.of("create new1 from A"), graph.log);
    }

    @Test
    public void createModifiersGiveSubprioDualAndReverse() {
        leftClick(a, LEFT_CTRL);
        leftClick(null, LEFT_CTRL, LEFT_SHIFT);
        leftClick(null, LEFT_CTRL, LEFT_ALT);
        leftClick(null, LEFT_CTRL, RIGHT_SHIFT);
        assertEquals(List.of(
                "create new1 subprio from A",
                "create new2 from new1 dual",
                "create new3 from new2 reverse"), graph.log);
    }

    @Test
    public void rightShiftCancelsSubprioAndDualOnCreation() {
        leftClick(a, LEFT_CTRL);
        leftClick(null, LEFT_CTRL, LEFT_SHIFT, LEFT_ALT, RIGHT_SHIFT);
        assertEquals(List.of("create new1 from A reverse"), graph.log);
    }

    @Test
    public void ctrlClickAfterAPlainSelectionCreatesAnUnconnectedNode() {
        leftClick(a);
        leftClick(null, LEFT_CTRL);
        assertEquals(List.of("create new1"), graph.log);
    }

    @Test
    public void plainClickEndsTheChain() {
        leftClick(null, LEFT_CTRL);
        leftClick(null);
        assertNull(controller.getSelected());
        leftClick(null, LEFT_CTRL);
        assertEquals(List.of("create new1", "create new2"), graph.log);
    }

    @Test
    public void leftDragOnANodeDoesNotMoveIt() {
        // the left button pans the map; the right button moves nodes
        assertFalse(controller.mousePressed(LEFT, mods(), a, true));
        assertFalse(controller.mouseDragged(mods(), 5, 6));
        controller.mouseReleased(LEFT, mods(), a, 5, 6);
        assertTrue(graph.log.isEmpty());
        assertNull("a drag is not a click", controller.getSelected());
    }

    @Test
    public void rightDragOnANodeMovesIt() {
        assertTrue("the press must not pan the map", controller.mousePressed(RIGHT, mods(), a, true));
        controller.mouseDragged(mods(), 5, 6);
        controller.mouseDragged(mods(), 7, 8);
        controller.mouseReleased(RIGHT, mods(), a, 7, 8);
        assertEquals(List.of("start move A", "move A to 5,6", "move A to 7,8", "finish move A"), graph.log);
        assertNull("a drag is not a click", controller.getSelected());
    }

    @Test
    public void leftShiftDragKeepsTheHeight() {
        controller.mousePressed(RIGHT, mods(), a, true);
        controller.mouseDragged(mods(LEFT_SHIFT), 5, 6);
        assertEquals("move A to 5,6 keep height", graph.log.get(1));
    }

    @Test
    public void leftShiftOrLeftAltHeldFromThePressStillMoves() {
        // left Shift keeps the height, left Alt places the node freely (no node snapping)
        assertTrue(controller.mousePressed(RIGHT, mods(LEFT_SHIFT), a, true));
        assertTrue(controller.mouseDragged(mods(LEFT_SHIFT), 5, 6));
        controller.mouseReleased(RIGHT, mods(LEFT_SHIFT), a, 5, 6);
        assertTrue(controller.mousePressed(RIGHT, mods(LEFT_ALT), a, true));
        assertTrue(controller.mouseDragged(mods(LEFT_ALT), 7, 8));
    }

    @Test
    public void altRightClickWithoutMovingStillDeletesTheDestination() {
        click(RIGHT, a, LEFT_ALT);
        assertEquals(List.of("delete marker A"), graph.log);
    }

    @Test
    public void aCancelledMovePressNeverMoves() {
        assertTrue(controller.mousePressed(RIGHT, mods(), a, true));
        controller.cancelMove();
        assertFalse(controller.mouseDragged(mods(), 5, 6));
        assertTrue(graph.log.isEmpty());
    }

    @Test
    public void middleButtonPansWhenItIsThePanButton() {
        assertFalse(controller.mousePressed(MIDDLE, mods(), a, true));
        assertFalse(controller.mouseDragged(mods(), 5, 6));
    }

    @Test
    public void middleDragMovesWhenTheLeftButtonPans() {
        assertTrue(controller.mousePressed(MIDDLE, mods(), a, false));
        assertTrue(controller.mouseDragged(mods(), 5, 6));
    }

    @Test
    public void leftDragOnEmptyGroundDoesNothing() {
        assertFalse(controller.mousePressed(LEFT, mods(), null, true));
        assertFalse(controller.mouseDragged(mods(), 5, 6));
        controller.mouseReleased(LEFT, mods(), null, 5, 6);
        assertTrue(graph.log.isEmpty());
    }

    @Test
    public void aCtrlPressDoesNotMove() {
        assertFalse(controller.mousePressed(RIGHT, mods(LEFT_CTRL), a, true));
        assertFalse(controller.mouseDragged(mods(LEFT_CTRL), 5, 6));
    }

    @Test
    public void ctrlRightClickAddsOrEditsADestination() {
        click(RIGHT, a, LEFT_CTRL);
        assertEquals(List.of("marker A"), graph.log);
    }

    @Test
    public void altRightClickDeletesADestination() {
        click(RIGHT, a, LEFT_ALT);
        assertEquals(List.of("delete marker A"), graph.log);
    }

    @Test
    public void plainRightClickDoesNothing() {
        click(RIGHT, a);
        assertTrue(graph.log.isEmpty());
    }

    @Test
    public void aSelectionRemovedByUndoIsDropped() {
        leftClick(a);
        graph.nodes.remove(a);
        leftClick(b);
        assertSame("B is selected, nothing is connected to the removed node", b, controller.getSelected());
        assertTrue(graph.log.isEmpty());
    }

    //
    // Sections: a chain of single nodes between two junctions
    //

    /** J1 (junction) -> s1 -> s2 -> J2 (junction), one way, plus side roads on both junctions */
    private Node[] section() {
        Node j1 = graph.node("J1"), s1 = graph.node("s1"), s2 = graph.node("s2"), j2 = graph.node("J2");
        Node x1 = graph.node("x1"), y1 = graph.node("y1"), x2 = graph.node("x2"), y2 = graph.node("y2");
        graph.link(x1, j1);
        graph.link(y1, j1);
        graph.link(j1, s1);
        graph.link(s1, s2);
        graph.link(s2, j2);
        graph.link(j2, x2);
        graph.link(j2, y2);
        return new Node[]{j1, s1, s2, j2};
    }

    @Test
    public void ctrlClickOnASectionCyclesItsDirection() {
        Node[] s = section();
        leftClick(s[0]);
        leftClick(s[1], LEFT_CTRL);
        assertEquals(List.of("section [J1, s1, s2, J2] direction 2"), graph.log);
        assertTrue("s1 now leads back to J1", s[1].out.contains(s[0]));
        assertFalse(s[0].out.contains(s[1]));
        assertNull(controller.getSelected());
    }

    @Test
    public void shiftClickFromAJunctionSelectsBothNodesInsteadOfTheSectionSubprio() {
        Node[] s = section();
        leftClick(s[0]);
        leftClick(s[1], LEFT_SHIFT);
        assertEquals(List.of("select [J1, s1]"), graph.log);
    }

    @Test
    public void shiftCtrlAltClickOnASectionDeletesItsInnerNodes() {
        Node[] s = section();
        leftClick(s[0]);
        leftClick(s[1], LEFT_SHIFT, LEFT_CTRL, LEFT_ALT);
        assertEquals(List.of("delete [s1, s2]"), graph.log);
    }

    // ---- cancelling a pending selection ----

    @Test
    public void cancelClearsThePendingNode() {
        leftClick(a);
        assertTrue(controller.cancel());
        assertNull(controller.getSelected());
        leftClick(b);
        assertSame("B starts a new connection, nothing was connected", b, controller.getSelected());
        assertTrue(graph.log.isEmpty());
    }

    @Test
    public void cancelWithNothingPendingReturnsFalse() {
        assertFalse(controller.cancel());
    }

    @Test
    public void cancelEndsAChain() {
        leftClick(a, LEFT_CTRL);
        assertTrue(controller.isChaining());
        assertTrue(controller.cancel());
        assertNull(controller.getSelected());
        assertFalse(controller.isChaining());
    }

    @Test
    public void plainRightClickOnEmptyGroundCancels() {
        leftClick(a);
        click(RIGHT, null);
        assertNull(controller.getSelected());
        assertTrue(graph.log.isEmpty());
    }

    @Test
    public void plainRightClickOnAnotherNodeCancels() {
        leftClick(a);
        click(RIGHT, b);
        assertNull(controller.getSelected());
        assertTrue(graph.log.isEmpty());
    }

    @Test
    public void rightClickWithModifierDoesNotCancel() {
        leftClick(a);
        click(RIGHT, b, LEFT_CTRL);
        assertSame(a, controller.getSelected());
    }

    @Test
    public void rightDragOnEmptyGroundDoesNotCancel() {
        leftClick(a);
        assertFalse(controller.mousePressed(RIGHT, mods(), null, true));
        controller.mouseDragged(mods(), 5, 6);
        controller.mouseReleased(RIGHT, mods(), null, 5, 6);
        assertSame("the pan drag leaves the selection alone", a, controller.getSelected());
    }

    @Test
    public void leftDragOnEmptyGroundDoesNotCancel() {
        leftClick(a);
        controller.mousePressed(LEFT, mods(), null, true);
        controller.mouseDragged(mods(), 5, 6);
        controller.mouseReleased(LEFT, mods(), null, 5, 6);
        assertSame(a, controller.getSelected());
    }

    @Test
    public void plainLeftClickOnEmptyGroundCancels() {
        leftClick(a);
        leftClick(null);
        assertNull(controller.getSelected());
        assertTrue(graph.log.isEmpty());
    }

    @Test
    public void ctrlLeftClickOnEmptyGroundStillCreatesANodeFromTheSelection() {
        leftClick(a, LEFT_CTRL);
        leftClick(null, LEFT_CTRL);
        assertNotNull(controller.getSelected());
        assertNotSame(a, controller.getSelected());
    }

    @Test
    public void aNextPressAfterADragIsAClickAgain() {
        leftClick(a);
        controller.mousePressed(RIGHT, mods(), null, true);
        controller.mouseDragged(mods(), 5, 6);
        controller.mouseReleased(RIGHT, mods(), null, 5, 6);
        click(RIGHT, null);
        assertNull(controller.getSelected());
    }

    // the "+" insert indicator follows the same rule as the click that creates a node

    @Test
    public void leftCtrlOffNodesWouldCreateANode() {
        assertTrue(controller.wouldCreateNode(mods(LEFT_CTRL), null));
        assertTrue(controller.wouldCreateNode(mods(LEFT_CTRL, LEFT_SHIFT), null));
        assertTrue(controller.wouldCreateNode(mods(LEFT_CTRL, RIGHT_SHIFT), null));
    }

    @Test
    public void noCreationOnANodeOrWithoutLeftCtrl() {
        assertFalse(controller.wouldCreateNode(mods(LEFT_CTRL), a));
        assertFalse(controller.wouldCreateNode(mods(), null));
        assertFalse(controller.wouldCreateNode(mods(LEFT_SHIFT), null));
    }

    @Test
    public void wouldCreateNodeMatchesTheClick() {
        int before = graph.nodes.size();
        assertTrue(controller.wouldCreateNode(mods(LEFT_CTRL, LEFT_ALT), null));
        leftClick(null, LEFT_CTRL, LEFT_ALT);
        assertEquals(before + 1, graph.nodes.size());
    }
}
