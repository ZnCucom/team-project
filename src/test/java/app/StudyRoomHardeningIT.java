package app;

import java.awt.Component;
import java.awt.Container;
import java.awt.GraphicsEnvironment;
import java.awt.Window;
import data_access.CompanionFileStore;
import data_access.weather.PropertiesWeatherCityStore;
import entity.Companion;
import entity.WeatherCity;
import java.util.Collections;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.concurrent.Callable;
import java.util.concurrent.FutureTask;
import java.util.concurrent.TimeUnit;
import javax.sound.sampled.LineUnavailableException;
import javax.swing.JButton;
import javax.swing.JCheckBox;
import javax.swing.JFrame;
import javax.swing.JPanel;
import javax.swing.JDialog;
import javax.swing.JTextField;
import javax.swing.SwingUtilities;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import view.CompanionPanel;
import view.FocusHudPanel;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Opt-in real windows with disposable files and a deterministic audio-device failure. */
class StudyRoomHardeningIT {
    @TempDir
    private Path home;

    @Test
    void noAudioDoesNotBlockTheRoomAndTasksSurviveAReopen() throws Exception {
        JFrame first = openWithoutAudio();
        onSwing(() -> {
            assertNotNull(find(first, CompanionPanel.class, null));
            assertNotNull(find(first, FocusHudPanel.class, null));
            assertNotNull(find(first, JButton.class, "search-online"));
            return null;
        });
        JDialog taskDialog = openTasks(first);
        addTask(taskDialog, "Read CSC207");
        JCheckBox checkbox = waitFor(() -> find(taskDialog, JCheckBox.class, "task-completed"));
        onSwing(() -> {
            checkbox.doClick(0);
            return null;
        });
        waitFor(() -> {
            JCheckBox completed = find(taskDialog, JCheckBox.class, "task-completed");
            return completed != null && completed.isSelected() && completed.isEnabled() ? completed : null;
        });
        onSwing(() -> {
            first.dispose();
            return null;
        });

        JFrame reopened = openWithoutAudio();
        JDialog reopenedTasks = openTasks(reopened);
        JCheckBox restored = waitFor(() -> find(reopenedTasks, JCheckBox.class, "task-completed"));
        onSwing(() -> {
            assertEquals("Read CSC207", restored.getText());
            assertTrue(restored.isSelected());
            return null;
        });
    }

    @Test
    void corruptLocalFilesAreKeptAndOtherControlsStillLoad() throws Exception {
        Path directory = Files.createDirectory(home.resolve(".lofi-companion"));
        Path tasks = directory.resolve("tasks.json");
        Path focus = directory.resolve("focus_sessions.txt");
        Path companion = directory.resolve("companion.properties");
        Files.writeString(tasks, "broken tasks");
        Files.writeString(focus, "broken focus history");
        Files.writeString(companion, "version=broken");
        JFrame frame = openWithoutAudio();
        onSwing(() -> {
            JPanel warnings = find(frame, JPanel.class, "startup-warnings");
            assertNotNull(warnings);
            assertEquals(3, warnings.getComponentCount());
            assertNotNull(find(frame, FocusHudPanel.class, null));
            return null;
        });
        JDialog taskDialog = openTasks(frame);
        addTask(taskDialog, "Temporary task");
        waitFor(() -> find(taskDialog, JCheckBox.class, "task-completed"));
        assertEquals("broken tasks", Files.readString(tasks));
        assertEquals("broken focus history", Files.readString(focus));
        assertEquals("version=broken", Files.readString(companion));
    }

    @AfterEach
    void closeWindows() throws Exception {
        onSwing(() -> {
            for (Window window : Window.getWindows()) {
                if (window.isDisplayable()) {
                    window.dispose();
                }
            }
            return null;
        });
    }

    private JFrame openWithoutAudio() throws Exception {
        assertFalse(GraphicsEnvironment.isHeadless(), "A desktop is required.");
        Path directory = home.resolve(".lofi-companion");
        Files.createDirectories(directory);
        Path companion = directory.resolve("companion.properties");
        if (Files.notExists(companion)) {
            new CompanionFileStore(companion).save(new Companion("Test", 0, Collections.emptySet()));
        }
        Path city = directory.resolve("weather-city.properties");
        if (Files.notExists(city)) {
            new PropertiesWeatherCityStore(city).save(new WeatherCity("Test City", "", "", 0, 0));
        }
        LoFiCompanionApp.launch(home, source -> {
            throw new LineUnavailableException("test audio device unavailable");
        });
        return waitFor(() -> {
            for (Window window : Window.getWindows()) {
                if (window instanceof JFrame && window.isShowing()
                        && "Lo-Fi Companion".equals(((JFrame) window).getTitle())
                        && find(window, JPanel.class, "music-unavailable") != null) {
                    return (JFrame) window;
                }
            }
            return null;
        });
    }

    private static JDialog openTasks(JFrame frame) throws Exception {
        SwingUtilities.invokeLater(() -> find(frame, JButton.class, "open-tasks").doClick(0));
        return waitFor(() -> {
            for (Window window : Window.getWindows()) {
                if (window instanceof JDialog && window.isShowing()
                        && find(window, JTextField.class, "task-input") != null) {
                    return (JDialog) window;
                }
            }
            return null;
        });
    }

    private static void addTask(Component frame, String title) throws Exception {
        JButton add = waitFor(() -> {
            JButton button = find(frame, JButton.class, "task-add");
            return button != null && button.isEnabled() ? button : null;
        });
        onSwing(() -> {
            find(frame, JTextField.class, "task-input").setText(title);
            add.doClick(0);
            return null;
        });
    }

    private static <T> T waitFor(Callable<T> query) throws Exception {
        long limit = System.nanoTime() + TimeUnit.SECONDS.toNanos(10);
        while (System.nanoTime() < limit) {
            T result = onSwing(query);
            if (result != null) {
                return result;
            }
            Thread.sleep(40);
        }
        throw new AssertionError("Timed out waiting for the study-room control.");
    }

    private static <T> T onSwing(Callable<T> query) throws Exception {
        FutureTask<T> task = new FutureTask<>(query);
        SwingUtilities.invokeAndWait(task);
        return task.get();
    }

    private static <T extends Component> T find(Component root, Class<T> kind, String name) {
        if (kind.isInstance(root) && (name == null || name.equals(root.getName()))) {
            return kind.cast(root);
        }
        if (root instanceof Container) {
            for (Component child : ((Container) root).getComponents()) {
                T result = find(child, kind, name);
                if (result != null) {
                    return result;
                }
            }
        }
        return null;
    }
}
