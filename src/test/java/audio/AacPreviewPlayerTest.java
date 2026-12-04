package audio;

import java.io.IOException;
import java.io.InputStream;
import java.lang.reflect.Proxy;
import java.net.URI;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;
import javax.sound.sampled.SourceDataLine;
import org.junit.jupiter.api.Test;
import use_case.music.PreviewPlayer;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class AacPreviewPlayerTest {
    private static final URI SOURCE = URI.create("https://audio-ssl.itunes.apple.com/example.m4a");

    @Test
    void stopsBlockedAudioAndNeverOpensTheNextLineBeforeTheFirstCloses() throws Exception {
        CountDownLatch firstWrite = new CountDownLatch(1);
        CountDownLatch firstClosing = new CountDownLatch(1);
        CountDownLatch allowFirstClose = new CountDownLatch(1);
        CountDownLatch firstClosed = new CountDownLatch(1);
        CountDownLatch secondWrite = new CountDownLatch(1);
        CountDownLatch secondClosed = new CountDownLatch(1);
        AtomicInteger opened = new AtomicInteger();
        AtomicInteger activeLines = new AtomicInteger();
        AtomicInteger maxLines = new AtomicInteger();
        try (AacPreviewPlayer player = new AacPreviewPlayer(uri -> openTone(), format -> {
            int index = opened.incrementAndGet();
            maxLines.accumulateAndGet(activeLines.incrementAndGet(), Math::max);
            CountDownLatch write = index == 1 ? firstWrite : secondWrite;
            CountDownLatch closed = index == 1 ? firstClosed : secondClosed;
            return fakeLine((proxy, method, arguments) -> {
                switch (method.getName()) {
                    case "write":
                        write.countDown();
                        waitForClose(closed);
                        return 0;
                    case "close":
                        if (index == 1) {
                            firstClosing.countDown();
                            waitForClose(allowFirstClose);
                        }
                        activeLines.decrementAndGet();
                        closed.countDown();
                        return null;
                    case "getMicrosecondPosition":
                        return 0L;
                    default:
                        return null;
                }
            });
        })) {
            try {
                Probe first = new Probe();
                PreviewPlayer.Control initial = player.start(SOURCE, first);
                assertTrue(firstWrite.await(5, TimeUnit.SECONDS));
                initial.stop();
                assertTrue(firstClosing.await(5, TimeUnit.SECONDS));

                Probe second = new Probe();
                PreviewPlayer.Control replay = player.start(SOURCE, second);
                assertEquals(1, opened.get());
                assertFalse(secondWrite.await(150, TimeUnit.MILLISECONDS));
                allowFirstClose.countDown();
                assertTrue(first.completed.await(5, TimeUnit.SECONDS));
                assertEquals(PreviewPlayer.Result.STOPPED, first.result);

                assertTrue(secondWrite.await(5, TimeUnit.SECONDS));
                replay.stop();
                assertTrue(second.completed.await(5, TimeUnit.SECONDS));
                assertEquals(PreviewPlayer.Result.STOPPED, second.result);
                assertEquals(2, opened.get());
                assertEquals(1, maxLines.get());
                assertEquals(0, activeLines.get());
            } finally {
                allowFirstClose.countDown();
            }
        }
    }

    @Test
    void reportsProgressFromTheAudioPositionAndCompletesAfterClosingTheLine() throws Exception {
        AtomicInteger frames = new AtomicInteger();
        CountDownLatch lineClosed = new CountDownLatch(1);
        try (AacPreviewPlayer player = new AacPreviewPlayer(uri -> openTone(), format ->
                fakeLine((proxy, method, arguments) -> {
                    switch (method.getName()) {
                        case "write":
                            int bytes = (int) arguments[2];
                            frames.addAndGet(bytes / format.getFrameSize());
                            return bytes;
                        case "getMicrosecondPosition":
                            return Math.round(frames.get() * 1000000.0 / format.getFrameRate());
                        case "close":
                            lineClosed.countDown();
                            return null;
                        default:
                            return null;
                    }
                }))) {
            Probe probe = new Probe();
            player.start(SOURCE, probe);
            assertTrue(probe.completed.await(5, TimeUnit.SECONDS));
            assertEquals(PreviewPlayer.Result.FINISHED, probe.result);
            assertEquals(0L, lineClosed.getCount());
            assertTrue(probe.duration > 0);
            assertTrue(probe.positions.stream().anyMatch(pos -> pos > 0 && pos < probe.duration));
            assertEquals(probe.duration, probe.positions.get(probe.positions.size() - 1));
        }
    }

    private static InputStream openTone() throws IOException {
        // A synthetic 440 Hz tone: AAC in M4A with the moov atom first, like a streaming preview.
        InputStream fixture = AacPreviewPlayerTest.class.getResourceAsStream("/music/preview-tone.m4a");
        if (fixture == null) {
            throw new IOException("AAC test tone is missing.");
        }
        return fixture;
    }

    private static SourceDataLine fakeLine(java.lang.reflect.InvocationHandler handler) {
        return (SourceDataLine) Proxy.newProxyInstance(AacPreviewPlayerTest.class.getClassLoader(),
                new Class<?>[] {SourceDataLine.class}, handler);
    }

    private static void waitForClose(CountDownLatch latch) {
        // Model an audio driver that ignores thread interrupts during write.
        long deadline = System.nanoTime() + TimeUnit.SECONDS.toNanos(5);
        while (latch.getCount() > 0 && System.nanoTime() < deadline) {
            try {
                latch.await(100, TimeUnit.MILLISECONDS);
            } catch (InterruptedException ignored) {
                // The regression must stop by closing the output, not by interrupting this call.
            }
        }
    }

    private static final class Probe implements PreviewPlayer.Listener {
        private final CountDownLatch completed = new CountDownLatch(1);
        private final List<Long> positions = new ArrayList<>();
        private long duration;
        private PreviewPlayer.Result result;

        @Override
        public void progress(long elapsed, long total) {
            positions.add(elapsed);
            duration = total;
        }

        @Override
        public void completed(PreviewPlayer.Result result) {
            this.result = result;
            completed.countDown();
        }
    }
}
