package AutoDriveEditor.GUI.Checks;

import org.junit.Test;

import java.util.Arrays;

import static org.junit.Assert.*;

public class ChangeDebouncerTest {

    private final ChangeDebouncer debouncer = new ChangeDebouncer(500);

    @Test
    public void aNewStateRunsOnceItHasBeenStableForTheDelay() {
        assertFalse(debouncer.poll(Arrays.asList(1, 2), 0));
        assertFalse(debouncer.poll(Arrays.asList(1, 2), 499));
        assertTrue(debouncer.poll(Arrays.asList(1, 2), 500));
    }

    @Test
    public void anUnchangedStateDoesNotRunAgain() {
        debouncer.poll("a", 0);
        assertTrue(debouncer.poll("a", 600));
        assertFalse(debouncer.poll("a", 1200));
        assertFalse(debouncer.poll("a", 99999));
    }

    @Test
    public void eachChangeRestartsTheDelay() {
        debouncer.poll("a", 0);
        debouncer.poll("b", 400);
        assertFalse(debouncer.poll("b", 800));
        assertTrue(debouncer.poll("b", 900));
    }

    @Test
    public void goingBackToTheLastCheckedStateDoesNotRun() {
        debouncer.poll("a", 0);
        assertTrue(debouncer.poll("a", 500));
        debouncer.poll("b", 600);
        debouncer.poll("a", 700);
        assertFalse(debouncer.poll("a", 1500));
    }

    @Test
    public void forceRunsAtTheNextPollEvenWhenNothingChanged() {
        debouncer.poll("a", 0);
        assertTrue(debouncer.poll("a", 500));
        debouncer.force();
        assertTrue(debouncer.poll("a", 510));
        assertFalse(debouncer.poll("a", 520));
    }
}
