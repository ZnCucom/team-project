package audio;

import data_access.itunes.ITunesCatalog;
import java.lang.reflect.Proxy;
import java.net.URI;
import java.util.Optional;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicReference;
import javax.sound.sampled.SourceDataLine;
import org.junit.jupiter.api.Test;
import use_case.music.CatalogTrack;
import use_case.music.PreviewPlayer;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Opt-in: decodes part of an Apple preview into a silent test output. */
class ITunesPreviewIT {
    @Test
    void streamsRealAacPreviewAndClosesAudioOutputWhenStopped() throws Exception {
        URI source = new ITunesCatalog().search("Daft Punk").stream()
                .map(CatalogTrack::getPreviewUrl).flatMap(Optional::stream).findFirst().orElseThrow();
        AtomicInteger samples = new AtomicInteger();
        AtomicBoolean nonZero = new AtomicBoolean();
        AtomicBoolean durationReported = new AtomicBoolean();
        CountDownLatch audioReady = new CountDownLatch(1);
        CountDownLatch audioClosed = new CountDownLatch(1);
        CountDownLatch completed = new CountDownLatch(1);
        AtomicReference<PreviewPlayer.Result> result = new AtomicReference<>();
        try (AacPreviewPlayer player = new AacPreviewPlayer(format ->
                (SourceDataLine) Proxy.newProxyInstance(getClass().getClassLoader(),
                        new Class<?>[] {SourceDataLine.class}, (proxy, method, args) -> {
                            switch (method.getName()) {
                                case "write":
                                    byte[] pcm = (byte[]) args[0];
                                    int length = (int) args[2];
                                    for (int index = 0; index < length; index++) {
                                        if (pcm[index] != 0) {
                                            nonZero.set(true);
                                            break;
                                        }
                                    }
                                    if (samples.addAndGet(length) >= 50000) {
                                        audioReady.countDown();
                                        audioClosed.await(5, TimeUnit.SECONDS);
                                    }
                                    return length;
                                case "getMicrosecondPosition":
                                    return 0L;
                                case "close":
                                    audioClosed.countDown();
                                    return null;
                                default:
                                    return null;
                            }
                        }))) {
            PreviewPlayer.Control control = player.start(source, new PreviewPlayer.Listener() {
                @Override
                public void progress(long elapsed, long duration) {
                    durationReported.set(duration > 0);
                }

                @Override
                public void completed(PreviewPlayer.Result outcome) {
                    result.set(outcome);
                    completed.countDown();
                }
            });
            assertTrue(audioReady.await(10, TimeUnit.SECONDS));
            control.stop();
            assertTrue(completed.await(5, TimeUnit.SECONDS));
            assertEquals(PreviewPlayer.Result.STOPPED, result.get());
            assertEquals(0L, audioClosed.getCount());
            assertTrue(nonZero.get());
            assertTrue(durationReported.get());
        }
    }
}
