package AutoDriveEditor.GUI;

import org.junit.After;
import org.junit.Test;

import static org.junit.Assert.*;

public class SpacingOverlayTest {

    private long now;

    @After
    public void restoreClock() { SpacingOverlay.useClock(System::currentTimeMillis); }

    @Test
    public void hiddenUntilTheSpacingIsChanged() {
        SpacingOverlay.useClock(() -> now);
        SpacingOverlay.reset();
        now = 10_000;
        assertEquals(0f, SpacingOverlay.opacity(), 0f);
        assertFalse(SpacingOverlay.isShown());
    }

    @Test
    public void fullyShownJustAfterAChangeThenFadesOut() {
        SpacingOverlay.useClock(() -> now);
        now = 1_000;
        SpacingOverlay.markChanged();
        assertEquals(1f, SpacingOverlay.opacity(), 0f);
        now = 1_000 + SpacingOverlay.HOLD_MS;
        assertEquals(1f, SpacingOverlay.opacity(), 0f);
        now = 1_000 + SpacingOverlay.HOLD_MS + SpacingOverlay.FADE_MS / 2;
        assertEquals(0.5f, SpacingOverlay.opacity(), 0.01f);
        now = 1_000 + SpacingOverlay.HOLD_MS + SpacingOverlay.FADE_MS;
        assertEquals(0f, SpacingOverlay.opacity(), 0f);
        assertFalse(SpacingOverlay.isShown());
    }

    @Test
    public void theWholeShowLastsAboutOneAndAHalfSeconds() {
        assertEquals(1500, SpacingOverlay.HOLD_MS + SpacingOverlay.FADE_MS);
    }

    @Test
    public void anotherChangeRestartsTheShow() {
        SpacingOverlay.useClock(() -> now);
        now = 0;
        SpacingOverlay.markChanged();
        now = 1_400;
        SpacingOverlay.markChanged();
        now = 2_400;
        assertEquals(1f, SpacingOverlay.opacity(), 0f);
    }
}
