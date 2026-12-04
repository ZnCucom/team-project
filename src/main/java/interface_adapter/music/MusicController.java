package interface_adapter.music;

import java.util.concurrent.CompletableFuture;
import java.util.concurrent.Executor;
import java.util.concurrent.atomic.AtomicBoolean;
import use_case.music.MusicInputBoundary;
import use_case.music.MusicInputData;

/** Queues music work; a slow audio load cannot build up timer refresh requests. */
public class MusicController {
    private final MusicInputBoundary interactor;
    private final Executor worker;
    private final AtomicBoolean refreshPending = new AtomicBoolean();

    public MusicController(MusicInputBoundary interactor) {
        this(interactor, Runnable::run);
    }

    public MusicController(MusicInputBoundary interactor, Executor worker) {
        this.interactor = interactor;
        this.worker = worker;
    }

    /** Pauses the actual WAV output on its audio worker, without toggling it back on. */
    public CompletableFuture<Void> pauseForPreview() {
        return CompletableFuture.runAsync(
                () -> interactor.execute(new MusicInputData(MusicInputData.Action.PAUSE, -1, null)), worker);
    }

    public void execute(MusicInputData.Action action, int index, String path) {
        MusicInputData input = new MusicInputData(action, index, path);
        if (action != MusicInputData.Action.REFRESH) {
            worker.execute(() -> interactor.execute(input));
        } else if (refreshPending.compareAndSet(false, true)) {
            worker.execute(() -> {
                try {
                    interactor.execute(input);
                } finally {
                    refreshPending.set(false);
                }
            });
        }
    }
}
