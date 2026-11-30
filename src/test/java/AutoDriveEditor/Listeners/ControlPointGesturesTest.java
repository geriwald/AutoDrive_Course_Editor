package AutoDriveEditor.Listeners;

import AutoDriveEditor.Listeners.ControlPointGestures.PressAction;
import AutoDriveEditor.Listeners.ControlPointGestures.PressTarget;
import org.junit.Test;

import java.awt.event.MouseEvent;
import java.awt.geom.Point2D;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;

import static org.junit.Assert.*;

public class ControlPointGesturesTest {

    // hit test

    @Test
    public void hitInsideTheHandleSquare() {
        List<Point2D> handles = Collections.singletonList(new Point2D.Double(100, 100));
        assertEquals(0, ControlPointGestures.hitIndex(handles, 100, 100, 5));
        assertEquals(0, ControlPointGestures.hitIndex(handles, 104, 96, 5));
    }

    @Test
    public void missOutsideOrOnTheEdgeOfTheHandleSquare() {
        List<Point2D> handles = Collections.singletonList(new Point2D.Double(100, 100));
        assertEquals(-1, ControlPointGestures.hitIndex(handles, 106, 100, 5));
        assertEquals(-1, ControlPointGestures.hitIndex(handles, 105, 100, 5));
        assertEquals(-1, ControlPointGestures.hitIndex(handles, 100, 94, 5));
    }

    @Test
    public void overlappingHandlesReturnTheTopmostOne() {
        List<Point2D> handles = Arrays.asList(new Point2D.Double(100, 100), new Point2D.Double(102, 100));
        assertEquals(1, ControlPointGestures.hitIndex(handles, 101, 100, 5));
    }

    @Test
    public void noHandlesNoHit() {
        assertEquals(-1, ControlPointGestures.hitIndex(Collections.emptyList(), 0, 0, 5));
    }

    // press decision

    @Test
    public void leftPressOnAControlPointDragsIt() {
        assertEquals(PressAction.DRAG_CONTROL_POINT, ControlPointGestures.decidePress(MouseEvent.BUTTON1, PressTarget.CONTROL_POINT));
    }

    @Test
    public void leftPressOnANodeOrEmptySpaceKeepsTheDefaultBehaviour() {
        assertEquals(PressAction.DEFAULT, ControlPointGestures.decidePress(MouseEvent.BUTTON1, PressTarget.NODE));
        assertEquals(PressAction.DEFAULT, ControlPointGestures.decidePress(MouseEvent.BUTTON1, PressTarget.EMPTY));
    }

    @Test
    public void middleAndRightPressesKeepTheDefaultBehaviourEverywhere() {
        for (int button : new int[]{MouseEvent.BUTTON2, MouseEvent.BUTTON3}) {
            for (PressTarget target : PressTarget.values()) {
                assertEquals(button + " on " + target, PressAction.DEFAULT, ControlPointGestures.decidePress(button, target));
            }
        }
    }

    @Test
    public void dragStartsOnlyPastTheThreshold() {
        assertFalse(ControlPointGestures.isPastDragThreshold(10, 10, 11, 11));
        assertTrue(ControlPointGestures.isPastDragThreshold(10, 10, 10 + ControlPointGestures.DRAG_THRESHOLD, 10));
    }

    // game-controls mode

    @Test
    public void gameModeRightPressOnAControlPointDragsIt() {
        assertEquals(PressAction.DRAG_CONTROL_POINT, ControlPointGestures.decidePress(MouseEvent.BUTTON3, PressTarget.CONTROL_POINT, true));
    }

    @Test
    public void gameModeRightPressOffAControlPointKeepsTheDefault() {
        // on a node the right drag moves the node, on empty ground it keeps its usual meaning
        assertEquals(PressAction.DEFAULT, ControlPointGestures.decidePress(MouseEvent.BUTTON3, PressTarget.NODE, true));
        assertEquals(PressAction.DEFAULT, ControlPointGestures.decidePress(MouseEvent.BUTTON3, PressTarget.EMPTY, true));
    }

    @Test
    public void gameModeLeftPressNeverDragsAndMiddleKeepsTheDefault() {
        // in game-controls mode the right button moves things; the left one keeps the tool's meaning
        assertEquals(PressAction.DEFAULT, ControlPointGestures.decidePress(MouseEvent.BUTTON1, PressTarget.CONTROL_POINT, true));
        assertEquals(PressAction.DEFAULT, ControlPointGestures.decidePress(MouseEvent.BUTTON1, PressTarget.NODE, true));
        for (PressTarget target : PressTarget.values()) {
            assertEquals(PressAction.DEFAULT, ControlPointGestures.decidePress(MouseEvent.BUTTON2, target, true));
        }
    }

    @Test
    public void withoutGameModeTheRightButtonNeverDragsAControlPoint() {
        assertEquals(PressAction.DEFAULT, ControlPointGestures.decidePress(MouseEvent.BUTTON3, PressTarget.CONTROL_POINT, false));
    }
}
