package AutoDriveEditor.GameControls;

import org.junit.Test;

import java.awt.event.KeyEvent;
import java.util.EnumSet;

import static AutoDriveEditor.GameControls.GameModifier.*;
import static java.awt.event.InputEvent.*;
import static java.awt.event.KeyEvent.*;
import static org.junit.Assert.assertEquals;

public class ModifierKeyTrackerTest {

    private final ModifierKeyTracker tracker = new ModifierKeyTracker();

    @Test
    public void noModifier() {
        assertEquals(EnumSet.noneOf(GameModifier.class), tracker.modifiersFor(0));
    }

    @Test
    public void leftAndRightShiftAreToldApart() {
        tracker.update(VK_SHIFT, KEY_LOCATION_RIGHT, true);
        assertEquals(EnumSet.of(RIGHT_SHIFT), tracker.modifiersFor(SHIFT_DOWN_MASK));
        tracker.update(VK_SHIFT, KEY_LOCATION_LEFT, true);
        assertEquals(EnumSet.of(LEFT_SHIFT, RIGHT_SHIFT), tracker.modifiersFor(SHIFT_DOWN_MASK));
    }

    @Test
    public void anUnknownSideCountsAsLeft() {
        assertEquals(EnumSet.of(LEFT_SHIFT, LEFT_CTRL, LEFT_ALT),
                tracker.modifiersFor(SHIFT_DOWN_MASK | CTRL_DOWN_MASK | ALT_DOWN_MASK));
    }

    @Test
    public void rightCtrlAndRightAltAreIgnoredLikeInGame() {
        tracker.update(VK_CONTROL, KEY_LOCATION_RIGHT, true);
        tracker.update(VK_ALT, KEY_LOCATION_RIGHT, true);
        assertEquals(EnumSet.noneOf(GameModifier.class), tracker.modifiersFor(CTRL_DOWN_MASK | ALT_DOWN_MASK));
    }

    @Test
    public void aMissedReleaseIsForgottenWhenTheMouseSaysTheKeyIsUp() {
        tracker.update(VK_SHIFT, KEY_LOCATION_RIGHT, true);
        tracker.modifiersFor(0);
        // a later left Shift press whose side the tracker did not see
        assertEquals(EnumSet.of(LEFT_SHIFT), tracker.modifiersFor(SHIFT_DOWN_MASK));
    }

    @Test
    public void releasingAKeyClearsIt() {
        tracker.update(KeyEvent.VK_SHIFT, KEY_LOCATION_RIGHT, true);
        tracker.update(KeyEvent.VK_SHIFT, KEY_LOCATION_RIGHT, false);
        assertEquals(EnumSet.of(LEFT_SHIFT), tracker.modifiersFor(SHIFT_DOWN_MASK));
    }
}
