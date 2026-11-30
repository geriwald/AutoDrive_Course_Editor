package AutoDriveEditor.Classes.Util_Classes;

import java.util.concurrent.Callable;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.Executor;
import java.util.concurrent.FutureTask;
import java.util.function.Consumer;

/**
 * Decodes one resource at a time on a worker and applies the result on the EDT.
 * A newer request or cancel() makes any older result stale, so it is never applied.
 * awaitAndApply() lets an action that needs the result now finish the pending load
 * on the calling (EDT) thread instead of using a missing value.
 */
public final class AsyncLoader<T> {

    public enum State { IDLE, LOADING, READY, FAILED }

    private final Executor worker;
    private final Executor edt;

    private int generation;
    private State state = State.IDLE;
    private FutureTask<T> task;
    private Consumer<T> onReady;
    private Consumer<Exception> onFailure;

    public AsyncLoader(Executor worker, Executor edt) {
        this.worker = worker;
        this.edt = edt;
    }

    public synchronized State getState() { return state; }

    public synchronized void request(Callable<T> decode, Consumer<T> onReady, Consumer<Exception> onFailure) {
        int gen = ++generation;
        FutureTask<T> newTask = new FutureTask<>(decode);
        this.task = newTask;
        this.onReady = onReady;
        this.onFailure = onFailure;
        this.state = State.LOADING;
        worker.execute(() -> {
            newTask.run();
            edt.execute(() -> deliver(gen));
        });
    }

    public synchronized void cancel() {
        generation++;
        task = null;
        state = State.IDLE;
    }

    /** Finish a pending load now and apply it. Call on the thread that applies results. */
    public void awaitAndApply() {
        FutureTask<T> pending;
        int gen;
        synchronized (this) {
            if (state != State.LOADING) return;
            pending = task;
            gen = generation;
        }
        // runs the decode here if the worker has not started it, otherwise waits for it
        pending.run();
        try {
            pending.get();
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            return;
        } catch (ExecutionException ignored) {
            // reported by deliver()
        }
        deliver(gen);
    }

    private void deliver(int gen) {
        FutureTask<T> done;
        Consumer<T> ready;
        Consumer<Exception> failed;
        synchronized (this) {
            if (gen != generation || state != State.LOADING) return;
            done = task;
            ready = onReady;
            failed = onFailure;
        }
        T result;
        try {
            result = done.get();
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            return;
        } catch (ExecutionException e) {
            synchronized (this) { state = State.FAILED; }
            Throwable cause = e.getCause();
            failed.accept(cause instanceof Exception ? (Exception) cause : new Exception(cause));
            return;
        }
        synchronized (this) { state = State.READY; }
        ready.accept(result);
    }
}
