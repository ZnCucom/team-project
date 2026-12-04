package view;

import java.awt.Component;
import java.awt.Rectangle;
import java.util.List;
import javax.swing.JButton;
import javax.swing.JPanel;
import javax.swing.SwingUtilities;
import org.junit.jupiter.api.Test;
import use_case.focus.FocusTimerService;
import use_case.weather.WeatherScene;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class SceneLayoutTest {
    @Test
    void sceneControlsStayWithinBoundsAndDoNotOverlapAtSupportedSizes() throws Exception {
        SwingUtilities.invokeAndWait(() -> {
            CompanionPanel scene = new CompanionPanel();
            FocusHudPanel hud = new FocusHudPanel(new FocusTimerService(), 60000);
            JPanel music = new JPanel();
            JButton tasks = new JButton("Tasks");
            JButton settings = new JButton("Settings");
            scene.setFocusOverlay(hud, hud.getSessionsButton());
            scene.setMusicOverlay(music);
            scene.setBottomActions(tasks, settings);
            try {
                for (int[] size : new int[][] {{900, 640}, {1100, 700}, {1300, 800}}) {
                    scene.setSize(size[0], size[1]);
                    scene.doLayout();
                    Component luna = find(scene, "luna-interact");
                    Component bubble = find(scene, "luna-dialogue");
                    assertTrue(bubble.getX() + bubble.getWidth() <= luna.getX(), "Dialogue stays to the left of Luna");
                    List<Component> components = List.of(find(scene, "luna-card"), luna, bubble,
                            hud, hud.getSessionsButton(), music, tasks, settings);
                    Rectangle bounds = new Rectangle(0, 0, size[0], size[1]);
                    for (Component component : components) {
                        assertTrue(bounds.contains(component.getBounds()), component.getName());
                    }
                    List<Rectangle> positions = new java.util.ArrayList<>();
                    for (Component component : components) {
                        positions.add(component.getBounds());
                    }
                    WeatherBackgrounds backgrounds = new WeatherBackgrounds();
                    for (WeatherScene weather : WeatherScene.values()) {
                        scene.setSceneBackground(backgrounds.imageFor(weather));
                        scene.doLayout();
                        for (int index = 0; index < components.size(); index++) {
                            org.junit.jupiter.api.Assertions.assertEquals(
                                    positions.get(index), components.get(index).getBounds());
                        }
                    }
                    for (int i = 0; i < components.size(); i++) {
                        for (int j = i + 1; j < components.size(); j++) {
                            assertFalse(components.get(i).getBounds().intersects(components.get(j).getBounds()),
                                    "Overlapping scene controls");
                        }
                    }
                }
            } finally {
                hud.stopTimer();
            }
        });
    }

    private static Component find(CompanionPanel scene, String name) {
        for (Component component : scene.getComponents()) {
            if (name.equals(component.getName())) {
                return component;
            }
        }
        throw new AssertionError("Missing component " + name);
    }
}
