package audio;

import java.io.BufferedInputStream;
import java.io.FilterInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.net.HttpURLConnection;
import java.net.URI;
import java.util.List;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicReference;
import javax.sound.sampled.AudioFormat;
import javax.sound.sampled.AudioSystem;
import javax.sound.sampled.LineUnavailableException;
import javax.sound.sampled.SourceDataLine;
import net.sourceforge.jaad.aac.Decoder;
import net.sourceforge.jaad.aac.SampleBuffer;
import net.sourceforge.jaad.mp4.MP4Container;
import net.sourceforge.jaad.mp4.api.AudioTrack;
import net.sourceforge.jaad.mp4.api.Movie;
import net.sourceforge.jaad.mp4.api.Track;
import use_case.music.PreviewPlayer;

/** Streams and decodes one AAC preview at a time, without saving an audio file. */
public final class AacPreviewPlayer implements PreviewPlayer, AutoCloseable {
    @FunctionalInterface
    interface AudioOutput {
        SourceDataLine open(AudioFormat format) throws LineUnavailableException;
    }

    @FunctionalInterface
    interface PreviewSource {
        InputStream open(URI uri) throws IOException;
    }

    private final AudioOutput output;
    private final PreviewSource source;
    private final ExecutorService playbackWorker = worker("lofi-preview");
    private final ExecutorService stopWorker = worker("lofi-preview-stop");
    private Session active;
    private boolean closed;

    public AacPreviewPlayer() {
        this(AacPreviewPlayer::openStream, AacPreviewPlayer::openOutput);
    }

    AacPreviewPlayer(AudioOutput output) {
        this(AacPreviewPlayer::openStream, output);
    }

    AacPreviewPlayer(PreviewSource source, AudioOutput output) {
        this.source = source;
        this.output = output;
    }

    @Override
    public synchronized Control start(URI uri, Listener listener) {
        if (closed) {
            listener.completed(Result.FAILED);
            return () -> { };
        }
        if (active != null) {
            active.stop();
        }
        Session session = new Session(uri, listener);
        active = session;
        playbackWorker.execute(session::run);
        return session;
    }

    @Override
    public synchronized void close() {
        if (!closed) {
            closed = true;
            if (active != null) {
                active.stop();
            }
            playbackWorker.shutdown();
            stopWorker.shutdown();
        }
    }

    private final class Session implements Control {
        private final URI uri;
        private final Listener listener;
        private final AtomicBoolean stopped = new AtomicBoolean();
        private final AtomicReference<InputStream> input = new AtomicReference<>();
        private SourceDataLine line;

        Session(URI uri, Listener listener) {
            this.uri = uri;
            this.listener = listener;
        }

        private void run() {
            Result outcome = Result.FINISHED;
            try {
                if (!stopped.get()) {
                    InputStream stream = source.open(uri);
                    input.set(stream);
                    if (!stopped.get()) {
                        decode(new BufferedInputStream(stream));
                    }
                }
            } catch (IOException | LineUnavailableException | RuntimeException failure) {
                outcome = Result.FAILED;
            } finally {
                try {
                    closeLine();
                } finally {
                    closeStream();
                    Result result = stopped.getAndSet(true) ? Result.STOPPED : outcome;
                    synchronized (AacPreviewPlayer.this) {
                        if (active == this) {
                            active = null;
                        }
                    }
                    listener.completed(result);
                }
            }
        }

        private void decode(InputStream stream) throws IOException, LineUnavailableException {
            Movie movie = new MP4Container(stream).getMovie();
            List<Track> tracks = movie.getTracks(AudioTrack.AudioCodec.AAC);
            if (tracks.isEmpty()) {
                throw new IOException("This preview does not contain supported audio.");
            }
            long duration = Math.max(0, Math.round(movie.getDuration() * 1000));
            Track track = tracks.get(0);
            Decoder decoder = new Decoder(track.getDecoderSpecificInfo());
            SampleBuffer samples = new SampleBuffer();
            samples.setBigEndian(false);
            SourceDataLine audio = null;
            long lastProgress = 0;
            while (!stopped.get() && track.hasMoreFrames()) {
                decoder.decodeFrame(track.readNextFrame().getData(), samples);
                byte[] pcm = samples.getData();
                if (pcm == null || pcm.length == 0 || stopped.get()) {
                    continue;
                }
                if (audio == null) {
                    AudioFormat format = new AudioFormat(samples.getSampleRate(), samples.getBitsPerSample(),
                            samples.getChannels(), true, samples.isBigEndian());
                    audio = startLine(format);
                    if (audio == null) {
                        return;
                    }
                    listener.progress(0, duration);
                }
                audio.write(pcm, 0, pcm.length);
                long elapsed = audio.getMicrosecondPosition() / 1000;
                if (!stopped.get() && elapsed - lastProgress >= 100) {
                    listener.progress(elapsed, duration);
                    lastProgress = elapsed;
                }
            }

            if (stopped.get()) {
                return;
            }
            if (audio == null) {
                throw new IOException("This preview contains no playable audio.");
            }
            audio.drain();
            if (!stopped.get()) {
                long end = duration > 0 ? duration : audio.getMicrosecondPosition() / 1000;
                listener.progress(end, duration);
            }
        }

        private synchronized SourceDataLine startLine(AudioFormat format) throws LineUnavailableException {
            if (stopped.get()) {
                return null;
            }
            line = output.open(format);
            if (stopped.get()) {
                return null;
            }
            line.start();
            return line;
        }

        @Override
        public void stop() {
            synchronized (AacPreviewPlayer.this) {
                if (stopped.compareAndSet(false, true)) {
                    // Close the line from outside the player so a blocked write or drain can return.
                    stopWorker.execute(() -> {
                        try {
                            closeLine();
                        } finally {
                            closeStream();
                        }
                    });
                }
            }
        }

        private synchronized void closeLine() {
            if (line != null) {
                SourceDataLine audio = line;
                line = null;
                try {
                    audio.stop();
                    audio.flush();
                } finally {
                    audio.close();
                }
            }
        }

        private void closeStream() {
            InputStream stream = input.getAndSet(null);
            if (stream != null) {
                try {
                    stream.close();
                } catch (IOException ignored) {
                    // Playback has ended; the audio line has already been released.
                }
            }
        }
    }

    private static ExecutorService worker(String name) {
        return Executors.newSingleThreadExecutor(action -> {
            Thread thread = new Thread(action, name);
            thread.setDaemon(true);
            return thread;
        });
    }

    private static InputStream openStream(URI source) throws IOException {
        if (!"https".equalsIgnoreCase(source.getScheme())) {
            throw new IOException("The preview is not available over HTTPS.");
        }
        HttpURLConnection connection = (HttpURLConnection) source.toURL().openConnection();
        connection.setConnectTimeout(5000);
        connection.setReadTimeout(5000);
        connection.setUseCaches(false);
        connection.setInstanceFollowRedirects(false);
        try {
            if (connection.getResponseCode() != HttpURLConnection.HTTP_OK) {
                throw new IOException("This preview is temporarily unavailable.");
            }
            return new FilterInputStream(connection.getInputStream()) {
                @Override
                public void close() throws IOException {
                    try {
                        super.close();
                    } finally {
                        connection.disconnect();
                    }
                }
            };
        } catch (IOException failure) {
            connection.disconnect();
            throw failure;
        }
    }

    private static SourceDataLine openOutput(AudioFormat format) throws LineUnavailableException {
        SourceDataLine line = AudioSystem.getSourceDataLine(format);
        int buffer = (int) (format.getSampleRate() / 5) * format.getFrameSize();
        line.open(format, buffer);
        return line;
    }
}
