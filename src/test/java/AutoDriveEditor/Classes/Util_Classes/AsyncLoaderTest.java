package AutoDriveEditor.Classes.Util_Classes;

import AutoDriveEditor.Classes.Util_Classes.AsyncLoader.State;
import org.junit.Before;
import org.junit.Test;

import java.io.IOException;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.List;
import java.util.concurrent.Executor;
import java.util.concurrent.atomic.AtomicInteger;

import static org.junit.Assert.*;

public class AsyncLoaderTest {

    /** Runs queued tasks only when the test says so. */
    static class StepExecutor implements Executor {
        final Deque<Runnable> queue = new ArrayDeque<>();
        @Override public void execute(Runnable r) { queue.add(r); }
        void runAll() { while (!queue.isEmpty()) queue.poll().run(); }
        void runOne() { queue.poll().run(); }
    }

    private StepExecutor worker;
    private StepExecutor edt;
    private AsyncLoader<String> loader;
    private List<String> applied;
    private List<Exception> failures;

    @Before
    public void setUp() {
        worker = new StepExecutor();
        edt = new StepExecutor();
        loader = new AsyncLoader<>(worker, edt);
        applied = new ArrayList<>();
        failures = new ArrayList<>();
    }

    private void request(String value) {
        loader.request(() -> value, applied::add, failures::add);
    }

    @Test
    public void startsIdle() {
        assertEquals(State.IDLE, loader.getState());
    }

    @Test
    public void appliesTheResultOnTheEdtAfterTheWorkerDecodes() {
        request("map");
        assertEquals(State.LOADING, loader.getState());
        worker.runAll();
        assertTrue("nothing applied before the EDT runs", applied.isEmpty());
        assertEquals(State.LOADING, loader.getState());
        edt.runAll();
        assertEquals(List.of("map"), applied);
        assertEquals(State.READY, loader.getState());
    }

    @Test
    public void aNewerRequestMakesTheOlderResultStale() {
        request("first");
        request("second");
        // the second decode finishes first, the first one last
        worker.queue.pollLast().run();
        edt.runAll();
        worker.runAll();
        edt.runAll();
        assertEquals(List.of("second"), applied);
        assertEquals(State.READY, loader.getState());
    }

    @Test
    public void cancelDropsAPendingResult() {
        request("map");
        loader.cancel();
        assertEquals(State.IDLE, loader.getState());
        worker.runAll();
        edt.runAll();
        assertTrue(applied.isEmpty());
        assertEquals(State.IDLE, loader.getState());
    }

    @Test
    public void aFailedDecodeReportsAndAppliesNothing() {
        loader.request(() -> { throw new IOException("broken png"); }, applied::add, failures::add);
        worker.runAll();
        edt.runAll();
        assertTrue(applied.isEmpty());
        assertEquals(1, failures.size());
        assertEquals(State.FAILED, loader.getState());
    }

    @Test
    public void awaitingWhileLoadingAppliesAtOnceAndOnlyOnce() {
        AtomicInteger decodes = new AtomicInteger();
        loader.request(() -> { decodes.incrementAndGet(); return "heightmap"; }, applied::add, failures::add);

        loader.awaitAndApply();

        assertEquals(List.of("heightmap"), applied);
        assertEquals(State.READY, loader.getState());
        // the queued worker run and EDT delivery must not decode or apply a second time
        worker.runAll();
        edt.runAll();
        assertEquals(1, decodes.get());
        assertEquals(1, applied.size());
    }

    @Test
    public void awaitingWhenNothingIsLoadingDoesNothing() {
        loader.awaitAndApply();
        assertEquals(State.IDLE, loader.getState());
        request("map");
        worker.runAll();
        edt.runAll();
        loader.awaitAndApply();
        assertEquals(1, applied.size());
    }

    @Test
    public void awaitingAfterCancelDoesNothing() {
        request("map");
        loader.cancel();
        loader.awaitAndApply();
        assertTrue(applied.isEmpty());
    }
}
