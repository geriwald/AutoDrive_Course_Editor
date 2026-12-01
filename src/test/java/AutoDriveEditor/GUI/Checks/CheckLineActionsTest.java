package AutoDriveEditor.GUI.Checks;

import org.junit.Test;

import java.util.Arrays;
import java.util.Collections;

import static AutoDriveEditor.GUI.Checks.CheckLineActions.Action.*;
import static AutoDriveEditor.GUI.Checks.ChecksRunner.Check.*;
import static org.junit.Assert.*;

/** Each Checks action sits on the line of the check it fixes (spec 7, AC12). */
public class CheckLineActionsTest {

    @Test
    public void everyFixableLineHasItsOwnAction() {
        assertEquals(Collections.singletonList(LOAD_HEIGHTMAP), CheckLineActions.of(HEIGHTMAP));
        assertEquals(Collections.singletonList(LOAD_HEIGHTMAP), CheckLineActions.of(SCALE));
        assertEquals(Collections.singletonList(FIX_HEIGHTS), CheckLineActions.of(HEIGHTS));
        assertEquals(Collections.singletonList(DELETE_ISOLATED), CheckLineActions.of(ISOLATED));
        assertEquals("Linked to itself and the other link faults show Fix on their line", Collections.singletonList(FIX_LINKS), CheckLineActions.of(LINKS));
        assertEquals(Arrays.asList(SCAN, MERGE), CheckLineActions.of(OVERLAPS));
        assertEquals(Collections.singletonList(SUBDIVIDE), CheckLineActions.of(LONG_SEGMENTS));
        assertEquals(Collections.singletonList(DELETE_OUTSIDE), CheckLineActions.of(BOUNDS));
    }

    @Test
    public void findingsThatNeedAHumanDecisionOnlySelect() {
        for (ChecksRunner.Check c : new ChecksRunner.Check[]{DEAD_ENDS, ISLANDS, UNREACHABLE, SLOW_TURNS, MEDIUM_TURNS, REVERSE_LINKS}) {
            assertTrue(c.name(), CheckLineActions.of(c).isEmpty());
        }
    }

    @Test
    public void heightmapActionsShowOnlyWhenTheHeightmapIsAProblem() {
        assertFalse(CheckLineActions.shown(LOAD_HEIGHTMAP, CheckStatus.OK, 0));
        assertTrue(CheckLineActions.shown(LOAD_HEIGHTMAP, CheckStatus.ERROR, 0));
        assertTrue(CheckLineActions.shown(LOAD_HEIGHTMAP, CheckStatus.WARNING, 0));
        assertFalse("other actions need findings", CheckLineActions.shown(SUBDIVIDE, CheckStatus.WARNING, 0));
        assertTrue(CheckLineActions.shown(SUBDIVIDE, CheckStatus.WARNING, 3));
        assertTrue("scan runs any time", CheckLineActions.shown(SCAN, CheckStatus.OK, 0));
    }
}
