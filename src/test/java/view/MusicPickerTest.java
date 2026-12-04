package view;

import java.awt.Component;
import java.awt.Container;
import java.io.IOException;
import java.net.URI;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicReference;
import javax.swing.JButton;
import javax.swing.JList;
import javax.swing.JProgressBar;
import javax.swing.JTextArea;
import javax.swing.JTextField;
import javax.swing.SwingUtilities;
import org.junit.jupiter.api.Test;
import use_case.music.CatalogTrack;
import use_case.music.PreviewPlayer;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class MusicPickerTest {
    @Test
    void keepsLocalSelectionSeparateAndSearchesFromEnterWithoutBlockingSwing() throws Exception {
        CatalogTrack song = new CatalogTrack("Late Night", "Luna",
                URI.create("https://music.apple.com/ca/album/late-night/123?i=456"));
        List<Integer> selected = new ArrayList<>();
        AtomicReference<String> searched = new AtomicReference<>();
        CountDownLatch entered = new CountDownLatch(1);
        CountDownLatch release = new CountDownLatch(1);
        CountDownLatch finished = new CountDownLatch(1);
        AtomicReference<MusicPicker> view = new AtomicReference<>();
        try {
            SwingUtilities.invokeAndWait(() -> {
                MusicPicker picker = new MusicPicker(List.of("demo.wav", "rain.wav"), 0, selected::add,
                        path -> { }, query -> {
                            assertFalse(SwingUtilities.isEventDispatchThread());
                            searched.set(query);
                            entered.countDown();
                            if (!release.await(5, TimeUnit.SECONDS)) {
                                throw new IOException("Test did not release search.");
                            }
                            return List.of(song);
                        }, (source, listener) -> () -> { }, () -> CompletableFuture.completedFuture(null));
                view.set(picker);
                assertEquals("Local WAV", picker.getTitleAt(0));
                assertEquals("iTunes Search", picker.getTitleAt(1));
                JList<?> local = named(picker, "local-wav-list", JList.class);
                local.setSelectedIndex(1);
                named(picker, "local-wav-select", JButton.class).doClick(0);
                picker.setSelectedIndex(1);
                JButton search = named(picker, "catalog-search", JButton.class);
                search.addPropertyChangeListener("enabled", event -> {
                    if (Boolean.TRUE.equals(event.getNewValue())) {
                        finished.countDown();
                    }
                });
                JTextField query = named(picker, "catalog-query", JTextField.class);
                query.setText("  late night  ");
                query.postActionEvent();
                assertFalse(search.isEnabled());
                assertFalse(named(picker, "catalog-preview", JButton.class).isEnabled());
            });

            assertTrue(entered.await(5, TimeUnit.SECONDS));
            release.countDown();
            assertTrue(finished.await(5, TimeUnit.SECONDS));
            assertEquals("late night", searched.get());
            SwingUtilities.invokeAndWait(() -> {
                MusicPicker picker = view.get();
                JList<?> results = named(picker, "catalog-results", JList.class);
                assertEquals(song, results.getSelectedValue());
                assertFalse(named(picker, "catalog-preview", JButton.class).isEnabled());
                assertNull(find(picker, "catalog-open"));
                assertEquals(List.of(1), selected);
            });
        } finally {
            release.countDown();
            if (view.get() != null) {
                SwingUtilities.invokeAndWait(view.get()::close);
            }
        }
    }

    @Test
    void reportsBlankNoMatchAndNetworkFailureWithoutEnablingPreview() throws Exception {
        AtomicReference<MusicPicker> view = new AtomicReference<>();
        AtomicInteger requests = new AtomicInteger();
        SwingUtilities.invokeAndWait(() -> view.set(new MusicPicker(List.of(), -1, index -> { }, path -> { }, term -> {
            requests.incrementAndGet();
            if ("offline".equals(term)) {
                throw new IOException("Could not connect to iTunes Search.");
            }
            return List.of();
        }, (source, listener) -> () -> { }, () -> CompletableFuture.completedFuture(null))));
        MusicPicker picker = view.get();
        try {
            SwingUtilities.invokeAndWait(() -> {
                named(picker, "catalog-search", JButton.class).doClick(0);
                assertEquals(0, requests.get());
                assertTrue(named(picker, "catalog-status", JTextArea.class).getText().startsWith("Enter a song"));
            });

            searchAndCheck(picker, "no match", "No songs matched.");
            searchAndCheck(picker, "offline", "Could not connect to iTunes Search.");
            assertEquals(2, requests.get());
        } finally {
            SwingUtilities.invokeAndWait(picker::close);
        }
    }

    @Test
    void progressFollowsPlaybackAndStopWaitsForTheAudioWorker() throws Exception {
        URI songPage = URI.create("https://music.apple.com/ca/album/late-night/123?i=456");
        URI previewUrl = URI.create("https://audio-ssl.itunes.apple.com/itunes-assets/AudioPreview/late-night.m4a");
        CatalogTrack song = new CatalogTrack("Late Night", "Luna", songPage, previewUrl);
        CatalogTrack unavailable = new CatalogTrack("No preview", "Luna", songPage);
        AtomicReference<MusicPicker> view = new AtomicReference<>();
        AtomicReference<URI> played = new AtomicReference<>();
        AtomicReference<PreviewPlayer.Listener> events = new AtomicReference<>();
        AtomicInteger starts = new AtomicInteger();
        AtomicInteger stops = new AtomicInteger();
        CountDownLatch listReady = new CountDownLatch(1);
        CountDownLatch playing = new CountDownLatch(1);
        CompletableFuture<Void> wavPaused = new CompletableFuture<>();
        try {
            SwingUtilities.invokeAndWait(() -> {
                MusicPicker picker = new MusicPicker(List.of(), -1, index -> { }, path -> { },
                        term -> List.of(song, unavailable), (source, listener) -> {
                            played.set(source);
                            events.set(listener);
                            starts.incrementAndGet();
                            playing.countDown();
                            return stops::incrementAndGet;
                        }, () -> wavPaused);
                view.set(picker);
                picker.setSelectedIndex(1);
                JButton play = named(picker, "catalog-preview", JButton.class);
                play.addPropertyChangeListener("enabled", event -> {
                    if (Boolean.TRUE.equals(event.getNewValue())) {
                        listReady.countDown();
                    }
                });
                assertFalse(play.isEnabled());
                assertNull(find(picker, "catalog-open"));
                JTextField query = named(picker, "catalog-query", JTextField.class);
                query.setText("late night");
                query.postActionEvent();
            });
            assertTrue(listReady.await(5, TimeUnit.SECONDS));
            MusicPicker picker = view.get();
            SwingUtilities.invokeAndWait(() -> {
                named(picker, "catalog-preview", JButton.class).doClick(0);
                assertTrue(named(picker, "catalog-preview-progress", JProgressBar.class).isIndeterminate());
                named(picker, "catalog-stop-preview", JButton.class).doClick(0);
            });
            wavPaused.complete(null);
            SwingUtilities.invokeAndWait(() -> {
                assertEquals(0, starts.get(), "Stop during preparation must cancel the future play");
                named(picker, "catalog-preview", JButton.class).doClick(0);
            });
            assertTrue(playing.await(5, TimeUnit.SECONDS));
            assertEquals(previewUrl, played.get());
            PreviewPlayer.Listener listener = events.get();
            listener.progress(3000, 9000);
            SwingUtilities.invokeAndWait(() -> {
                JButton play = named(picker, "catalog-preview", JButton.class);
                JButton stop = named(picker, "catalog-stop-preview", JButton.class);
                JProgressBar bar = named(picker, "catalog-preview-progress", JProgressBar.class);
                assertEquals("0:03 / 0:09", bar.getString());
                assertTrue(bar.getValue() > 0);
                assertFalse(play.isEnabled());
                assertTrue(stop.isEnabled());

                stop.doClick(0);
                assertEquals(1, stops.get());
                assertEquals(0, bar.getValue());
                assertFalse(stop.isEnabled());
                assertFalse(play.isEnabled(), "Do not accept replay while the old audio is closing");
                play.doClick(0);
                assertEquals(1, starts.get());
            });
            listener.progress(8000, 9000);
            SwingUtilities.invokeAndWait(() ->
                    assertEquals(0, named(picker, "catalog-preview-progress", JProgressBar.class).getValue()));
            listener.completed(PreviewPlayer.Result.STOPPED);
            SwingUtilities.invokeAndWait(() -> {
                JButton play = named(picker, "catalog-preview", JButton.class);
                JTextArea status = named(picker, "catalog-status", JTextArea.class);
                assertTrue(play.isEnabled());
                assertEquals("Preview stopped.", status.getText());
                named(picker, "catalog-results", JList.class).setSelectedIndex(1);
                assertFalse(play.isEnabled());
                assertEquals("No preview is available for this song.", status.getText());
            });
        } finally {
            if (view.get() != null) {
                SwingUtilities.invokeAndWait(view.get()::close);
            }
        }
    }

    private static void searchAndCheck(MusicPicker picker, String term, String expected) throws Exception {
        CountDownLatch done = new CountDownLatch(1);
        SwingUtilities.invokeAndWait(() -> {
            JButton search = named(picker, "catalog-search", JButton.class);
            search.addPropertyChangeListener("enabled", event -> {
                if (Boolean.TRUE.equals(event.getNewValue())) {
                    done.countDown();
                }
            });
            named(picker, "catalog-query", JTextField.class).setText(term);
            search.doClick(0);
        });
        assertTrue(done.await(5, TimeUnit.SECONDS));
        SwingUtilities.invokeAndWait(() -> {
            assertTrue(named(picker, "catalog-status", JTextArea.class).getText().startsWith(expected));
            assertFalse(named(picker, "catalog-preview", JButton.class).isEnabled());
            assertEquals(0, named(picker, "catalog-results", JList.class).getModel().getSize());
        });
    }

    private static <T extends Component> T named(Container root, String name, Class<T> type) {
        Component component = find(root, name);
        assertNotNull(component, name);
        return type.cast(component);
    }

    private static Component find(Container root, String name) {
        for (Component child : root.getComponents()) {
            if (name.equals(child.getName())) {
                return child;
            }
            if (child instanceof Container) {
                Component match = find((Container) child, name);
                if (match != null) {
                    return match;
                }
            }
        }
        return null;
    }
}
