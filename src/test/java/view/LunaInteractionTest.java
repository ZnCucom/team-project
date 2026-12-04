package view;

import data_access.CompanionFileStore;
import interface_adapter.companion.CompanionController;
import interface_adapter.companion.CompanionPresenter;
import java.awt.Component;
import java.awt.Container;
import java.awt.Graphics2D;
import java.awt.Insets;
import java.awt.image.BufferedImage;
import java.nio.file.Path;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicReference;
import javax.imageio.ImageIO;
import javax.swing.JButton;
import javax.swing.JTextArea;
import javax.swing.SwingUtilities;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import use_case.companion.CompanionService;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

class LunaInteractionTest {
    @TempDir Path directory;

    @Test
    void clickingLunaShowsDialogueWithoutFramingTheCatOrAwardingProgress() throws Exception {
        BufferedImage image = ImageIO.read(getClass().getResource("/art/luna.png"));
        assertTrue(image.getColorModel().hasAlpha());
        assertEquals(0, (image.getRGB(0, 0) >>> 24) & 255);
        assertTrue(((image.getRGB(image.getWidth() / 2, image.getHeight() / 2) >>> 24) & 255) > 240);
        CompanionService service = new CompanionService(
                new CompanionFileStore(directory.resolve("companion")), bound -> 0);
        CountDownLatch shown = new CountDownLatch(1);
        AtomicReference<CompanionPanel> room = new AtomicReference<>();
        CompanionController controller = new CompanionController(service, new CompanionPresenter(model -> {
            room.get().display(model);
            shown.countDown();
        }));
        try {
            SwingUtilities.invokeAndWait(() -> {
                CompanionPanel panel = new CompanionPanel();
                panel.setController(controller);
                panel.setSize(1100, 700);
                panel.doLayout();
                room.set(panel);
                JButton luna = (JButton) find(panel, "luna-interact");
                assertNotNull(luna);
                assertTrue(luna.isFocusable());
                assertFalse(luna.isRequestFocusEnabled());
                assertFalse(luna.isFocusPainted());
                assertEquals(new Insets(0, 0, 3, 0), luna.getBorder().getBorderInsets(luna));
                assertFalse(luna.isBorderPainted());
                assertNull(luna.getToolTipText());
                assertEquals("Interact with Luna", luna.getAccessibleContext().getAccessibleName());
                luna.doClick(0);
            });
            assertTrue(shown.await(5, TimeUnit.SECONDS));
            SwingUtilities.invokeAndWait(() -> {
                JTextArea feedback = (JTextArea) find(room.get(), "luna-dialogue");
                assertNotNull(feedback);
                assertEquals("Hello, friend!", feedback.getText());
                assertSame(room.get(), feedback.getParent());
                BufferedImage bubble = new BufferedImage(feedback.getWidth(), feedback.getHeight(),
                        BufferedImage.TYPE_INT_ARGB);
                Graphics2D graphics = bubble.createGraphics();
                try {
                    feedback.paint(graphics);
                } finally {
                    graphics.dispose();
                }
                assertTrue((bubble.getRGB(bubble.getWidth() / 2, 6) >>> 24) > 0, "The dialogue background is visible");
            });
            assertEquals(0, service.getState().getProgress());
            assertTrue(service.getState().getProcessedIds().isEmpty());
        } finally {
            controller.close();
        }
    }

    private static Component find(Container parent, String name) {
        for (Component child : parent.getComponents()) {
            if (name.equals(child.getName())) {
                return child;
            }
            if (child instanceof Container) {
                Component result = find((Container) child, name);
                if (result != null) {
                    return result;
                }
            }
        }
        return null;
    }
}
