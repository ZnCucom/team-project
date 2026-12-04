package use_case.music;

import java.net.URI;

/** Starts one preview without blocking the caller. Completion follows resource release. */
@FunctionalInterface
public interface PreviewPlayer {
    Control start(URI source, Listener listener);

    @FunctionalInterface
    interface Control {
        void stop();
    }

    interface Listener {
        void progress(long elapsedMillis, long durationMillis);

        void completed(Result result);
    }

    enum Result { FINISHED, STOPPED, FAILED }
}
