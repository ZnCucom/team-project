package app;

import audio.WavPlayer;
import data_access.CompanionFileStore;
import entity.FocusSession;
import interface_adapter.companion.CompanionController;
import interface_adapter.companion.CompanionPresenter;
import interface_adapter.music.MusicController;
import interface_adapter.music.MusicViewModel;
import interface_adapter.music.MusicVolumeControl;
import java.awt.Component;
import java.awt.Container;
import java.lang.reflect.Proxy;
import java.nio.file.Path;
import java.net.URL;
import entity.MusicTrack;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import javax.sound.sampled.Clip;
import javax.sound.sampled.FloatControl;
import javax.swing.JButton;
import javax.swing.SwingUtilities;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import use_case.companion.CompanionService;
import use_case.focus.FocusSessionRepository;
import use_case.focus.FocusTimerService;
import use_case.music.MusicInputData;
import use_case.music.MusicInteractor;
import use_case.music.MusicPlayer;
import use_case.music.PlaylistStorage;
import interface_adapter.music.MusicPresenter;
import view.MusicDock;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.Assertions.assertThrows;

class LoFiCompanionAppTest {
    @TempDir Path directory;

    @Test
    void applicationFocusAssemblyAwardsCompanion() throws Exception {
        List<FocusSession> saved = new ArrayList<>();
        FocusSessionRepository repository = new FocusSessionRepository() {
            public void saveSessions(List<FocusSession> sessions) {
                saved.clear();
                saved.addAll(sessions);
            }
            public List<FocusSession> loadSessions() { return new ArrayList<>(saved); }
        };
        CompanionService companion = new CompanionService(
                new CompanionFileStore(directory.resolve("companion")), bound -> 0);
        CountDownLatch displayed = new CountDownLatch(1);
        CompanionController controller = new CompanionController(companion,
                new CompanionPresenter(model -> displayed.countDown()));
        try {
            java.util.concurrent.atomic.AtomicLong clock = new java.util.concurrent.atomic.AtomicLong();
            FocusTimerService timer = LoFiCompanionApp.connectFocus(repository, controller, clock::get);
            timer.setDuration(1);
            timer.start();
            clock.set(TimeUnit.MINUTES.toNanos(1));
            timer.tick();
            assertTrue(displayed.await(5, TimeUnit.SECONDS));
            assertEquals(1, companion.getState().getProgress());
            assertTrue(companion.getState().getProcessedIds().contains(saved.get(0).getId()));
        } finally {
            controller.close();
        }
    }

    @Test
    void musicDockSendsControlsThroughExistingMusicController() throws Exception {
        List<MusicInputData.Action> actions = new ArrayList<>();
        MusicViewModel model = new MusicViewModel();
        MusicController controller = new MusicController(input -> {
            actions.add(input.getAction());
            model.update(List.of("Track"), 0, false, "Ready");
        });
        Clip clip = (Clip) Proxy.newProxyInstance(Clip.class.getClassLoader(),
                new Class<?>[] {Clip.class}, (object, method, args) -> {
                    if (method.getReturnType() == boolean.class) {
                        return false;
                    }
                    return null;
                });
        SwingUtilities.invokeAndWait(() -> {
            MusicDock dock = new MusicDock(controller, model, new MusicVolumeControl(new WavPlayer(clip)),
                    query -> List.of(), (source, listener) -> () -> { });
            try {
                button(dock, "Play").doClick();
                button(dock, "Next").doClick();
                button(dock, "Prev").doClick();
                assertEquals(List.of(MusicInputData.Action.LOAD, MusicInputData.Action.PLAY_PAUSE,
                        MusicInputData.Action.NEXT, MusicInputData.Action.PREVIOUS), actions);
            } finally {
                dock.close();
            }
        });
    }



    @Test
    void musicPresenterReportsThePlayingTrackWhenSelectionChanges() throws Exception {
        MusicViewModel model = new MusicViewModel();
        PlaylistStorage storage = new PlaylistStorage() {
            public List<String> loadPlaylist() { return List.of("BUILT_IN"); }
            public void savePlaylist(String selected, List<String> paths) { }
        };
        MusicPlayer player = new MusicPlayer() {
            private boolean playing;
            public void play(URL url) { playing = true; }
            public void restart() { playing = true; }
            public void pause() { playing = false; }
            public void resume() { playing = true; }
            public boolean isPlaying() { return playing; }
            public boolean isAtEnd() { return false; }
        };
        MusicInteractor interactor = new MusicInteractor(
                new MusicTrack("Built in", new URL("file:/built-in.wav"), null),
                storage, path -> new MusicTrack("Imported", new URL("file:/imported.wav"), path),
                player, new MusicPresenter(model));
        MusicController controller = new MusicController(interactor);
        controller.execute(MusicInputData.Action.LOAD, -1, null);
        controller.execute(MusicInputData.Action.PLAY_PAUSE, -1, null);
        controller.execute(MusicInputData.Action.ADD, -1, "imported.wav");
        assertEquals(1, model.getSelectedIndex());
        assertEquals(0, model.getLoadedIndex());
        assertTrue(model.isPlaying());

        controller.pauseForPreview().join();
        controller.pauseForPreview().join();
        org.junit.jupiter.api.Assertions.assertFalse(model.isPlaying());
    }

    @Test
    void volumeAdapterControlsTheActiveClipAndValidatesBounds() {
        FloatControl gain = new FloatControl(FloatControl.Type.MASTER_GAIN,
                -80.0f, 6.0f, 0.1f, 0, 0.0f, "dB") { };
        Clip clip = (Clip) Proxy.newProxyInstance(Clip.class.getClassLoader(),
                new Class<?>[] {Clip.class}, (object, method, args) -> {
                    if (method.getName().equals("isControlSupported")) {
                        return true;
                    }
                    if (method.getName().equals("getControl")) {
                        return gain;
                    }
                    if (method.getReturnType() == boolean.class) {
                        return false;
                    }
                    return null;
                });
        WavPlayer player = new WavPlayer(clip);
        MusicVolumeControl volume = new MusicVolumeControl(player);
        assertTrue(volume.setVolume(50));
        assertEquals(-6.02f, gain.getValue(), 0.1f);
        assertTrue(volume.setVolume(0));
        assertEquals(-80.0f, gain.getValue());
        assertThrows(IllegalArgumentException.class, () -> volume.setVolume(101));
        player.close();
    }

    private static JButton button(Container root, String text) {
        for (Component component : root.getComponents()) {
            if (component instanceof JButton && text.equals(((JButton) component).getText())) {
                return (JButton) component;
            }
            if (component instanceof Container) {
                JButton nested = buttonOrNull((Container) component, text);
                if (nested != null) {
                    return nested;
                }
            }
        }
        throw new AssertionError("Button not found: " + text);
    }

    private static JButton buttonOrNull(Container root, String text) {
        for (Component component : root.getComponents()) {
            if (component instanceof JButton && text.equals(((JButton) component).getText())) {
                return (JButton) component;
            }
            if (component instanceof Container) {
                JButton nested = buttonOrNull((Container) component, text);
                if (nested != null) {
                    return nested;
                }
            }
        }
        return null;
    }
}
