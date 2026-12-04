package view;

import entity.Companion;
import interface_adapter.companion.CompanionController;
import interface_adapter.companion.CompanionViewModel;
import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Component;
import java.awt.Container;
import java.awt.Dimension;
import java.awt.Font;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.Image;
import java.awt.RenderingHints;
import java.io.IOException;
import java.net.URL;
import java.util.Locale;
import javax.imageio.ImageIO;
import javax.swing.BorderFactory;
import javax.swing.Box;
import javax.swing.BoxLayout;
import javax.swing.JButton;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JProgressBar;
import javax.swing.JTextArea;
import javax.swing.JTextField;
import javax.swing.SwingConstants;

/** Companion scene. The default room is drawn locally and can be replaced by an image. */
public final class CompanionPanel extends JPanel {
    private static final long serialVersionUID = 1L;
    private static final Color INK = new Color(93, 65, 53);
    private static final Color MUTED = new Color(119, 91, 75);
    private static final Color ACCENT = new Color(145, 161, 119);
    private final JPanel card = new RoundedCard();
    private JPanel focusHud;
    private JPanel musicOverlay;
    private JButton tasksButton;
    private JButton settingsButton;
    private JButton sessionsButton;
    private final JLabel name = new JLabel();
    private final JLabel userLabel = new JLabel();
    private final JLabel weatherLabel = new JLabel("Weather: not yet available");
    private final JLabel progress = new JLabel();
    private final JTextArea message = new DialogueBubble();
    private final JTextField nameInput = new JTextField(14);
    private final JProgressBar progressBar = new JProgressBar(0, 6);
    private final JPanel editPanel = new JPanel(new BorderLayout(8, 0));
    private final JButton editButton = new JButton("Set your name");
    private final JButton retryRewards = new JButton("Retry rewards");
    private final Image character;
    private final JButton lunaButton = new JButton();
    private Image sceneBackground;
    private CompanionController controller;

    public CompanionPanel() {
        super(null);
        setPreferredSize(new Dimension(1100, 700));
        setMinimumSize(new Dimension(900, 640));
        character = loadCharacter();

        card.setLayout(new BoxLayout(card, BoxLayout.Y_AXIS));
        card.setBorder(BorderFactory.createEmptyBorder(16, 18, 16, 18));

        weatherLabel.setForeground(MUTED);
        weatherLabel.setAlignmentX(LEFT_ALIGNMENT);
        weatherLabel.setFont(new Font(Font.SANS_SERIF, Font.PLAIN, 12));
        card.add(weatherLabel);
        card.add(Box.createVerticalStrut(7));
        name.setFont(new Font(Font.SANS_SERIF, Font.BOLD, 30));
        name.setForeground(INK);
        name.setAlignmentX(LEFT_ALIGNMENT);
        name.setText(Companion.CHARACTER_NAME.toUpperCase(Locale.ROOT));
        card.add(name);
        card.add(Box.createVerticalStrut(4));
        JLabel description = label("Your study companion", 14, Font.PLAIN, MUTED);
        description.setAlignmentX(LEFT_ALIGNMENT);
        card.add(description);
        card.add(Box.createVerticalStrut(7));
        userLabel.setFont(new Font(Font.SANS_SERIF, Font.PLAIN, 14));
        userLabel.setForeground(INK);
        userLabel.setAlignmentX(LEFT_ALIGNMENT);
        card.add(userLabel);
        card.add(Box.createVerticalStrut(7));
        progress.setFont(new Font(Font.SANS_SERIF, Font.PLAIN, 14));
        progress.setForeground(MUTED);
        progress.setAlignmentX(LEFT_ALIGNMENT);
        card.add(progress);
        card.add(Box.createVerticalStrut(10));

        progressBar.setAlignmentX(LEFT_ALIGNMENT);
        progressBar.setForeground(ACCENT);
        progressBar.setBackground(new Color(227, 216, 207));
        progressBar.setBorderPainted(false);
        progressBar.setPreferredSize(new Dimension(320, 10));
        progressBar.setMaximumSize(new Dimension(Integer.MAX_VALUE, 10));
        card.add(progressBar);
        card.add(Box.createVerticalStrut(6));

        message.setEditable(false);
        message.setFocusable(false);
        message.setLineWrap(true);
        message.setWrapStyleWord(true);
        message.setFont(new Font(Font.SANS_SERIF, Font.PLAIN, 16));
        message.setForeground(INK);
        message.setBackground(new Color(245, 236, 225));
        message.setBorder(BorderFactory.createEmptyBorder(14, 16, 14, 16));
        message.setName("luna-dialogue");
        add(message);
        card.add(Box.createVerticalStrut(4));

        lunaButton.setName("luna-interact");
        lunaButton.getAccessibleContext().setAccessibleName("Interact with Luna");
        lunaButton.setRequestFocusEnabled(false);
        lunaButton.setOpaque(false);
        lunaButton.setContentAreaFilled(false);
        lunaButton.setFocusPainted(false);
        // Keyboard focus gets an underline, not a frame around the cat.
        lunaButton.setBorder(BorderFactory.createMatteBorder(0, 0, 3, 0, new Color(99, 78, 68)));
        lunaButton.setBorderPainted(false);
        lunaButton.addFocusListener(new java.awt.event.FocusAdapter() {
            @Override
            public void focusGained(java.awt.event.FocusEvent event) {
                lunaButton.setBorderPainted(true);
            }

            @Override
            public void focusLost(java.awt.event.FocusEvent event) {
                lunaButton.setBorderPainted(false);
            }
        });
        lunaButton.addActionListener(event -> controller.interact());
        add(lunaButton);
        retryRewards.setVisible(false);
        retryRewards.setAlignmentX(LEFT_ALIGNMENT);
        card.add(retryRewards);
        card.add(Box.createVerticalStrut(5));

        editButton.setAlignmentX(LEFT_ALIGNMENT);
        editButton.addActionListener(event -> {
            editPanel.setVisible(!editPanel.isVisible());
            revalidate();
            repaint();
            if (editPanel.isVisible()) {
                nameInput.requestFocusInWindow();
            }
        });
        card.add(editButton);

        editPanel.setOpaque(false);
        editPanel.setAlignmentX(LEFT_ALIGNMENT);
        editPanel.setMaximumSize(new Dimension(Integer.MAX_VALUE, 38));
        JButton rename = new JButton("Save your name");
        rename.addActionListener(event -> controller.setUserName(nameInput.getText()));
        nameInput.addActionListener(event -> controller.setUserName(nameInput.getText()));
        nameInput.getAccessibleContext().setAccessibleName("Your name");
        editPanel.add(nameInput, BorderLayout.CENTER);
        editPanel.add(rename, BorderLayout.EAST);
        editPanel.setVisible(false);
        card.add(Box.createVerticalStrut(8));
        card.add(editPanel);

        styleControls(card);
        card.setName("luna-card");
        card.setPreferredSize(new Dimension(350, 460));
        add(card);
    }

    /** Adds the demo timer controls over the room without changing the background API. */
    public void setFocusOverlay(JPanel hud, JButton sessions) {
        if (focusHud != null) {
            remove(focusHud);
            remove(sessionsButton);
        }
        focusHud = hud;
        sessionsButton = sessions;
        styleControls(hud);
        styleButton(sessions);
        add(hud);
        add(sessions);
        revalidate();
        repaint();
    }

    /** Adds a compact music view over the shared room. */
    public void setMusicOverlay(JPanel music) {
        if (musicOverlay != null) {
            remove(musicOverlay);
        }
        musicOverlay = music;
        styleControls(music);
        add(music);
        revalidate();
        repaint();
    }

    public void setWeatherStatus(String status) {
        weatherLabel.setText(status);
        weatherLabel.setToolTipText(status);
    }

    public void setBottomActions(JButton tasks, JButton settings) {
        tasksButton = tasks;
        settingsButton = settings;
        styleButton(tasks);
        styleButton(settings);
        add(tasks);
        add(settings);
        revalidate();
    }

    @Override
    public void doLayout() {
        int margin = Math.max(20, Math.min(42, getWidth() / 28));
        int cardWidth = Math.min(260, getWidth() - 2 * margin);
        int cardHeight = Math.min(editPanel.isVisible() ? 320 : 275, getHeight() - 110);
        card.setBounds(margin, margin, cardWidth, cardHeight);
        int characterSize = Math.min(getWidth() * 22 / 100, getHeight() * 32 / 100);
        int characterX = getWidth() * 80 / 100 - characterSize / 2;
        int characterY = getHeight() * 84 / 100 - characterSize;
        lunaButton.setBounds(characterX, characterY, characterSize, characterSize);
        int bubbleX = Math.max(margin + cardWidth + 12, characterX - 230);
        int bubbleWidth = Math.max(80, Math.min(220, characterX - bubbleX - 10));
        message.setBounds(bubbleX, characterY + 4, bubbleWidth, 90);
        if (focusHud != null) {
            Dimension size = focusHud.getPreferredSize();
            focusHud.setBounds(getWidth() - margin - size.width, margin, size.width, size.height);
            sessionsButton.setBounds(margin, getHeight() - 92, 120, 32);
        }
        if (musicOverlay != null) {
            int left = tasksButton == null ? margin + cardWidth + 16 : margin + 135;
            int right = settingsButton == null ? margin : margin + 135;
            musicOverlay.setBounds(left, getHeight() - 100, getWidth() - left - right, 84);
        }
        if (tasksButton != null) {
            tasksButton.setBounds(margin, getHeight() - 52, 120, 32);
            settingsButton.setBounds(getWidth() - margin - 120, getHeight() - 52, 120, 32);
        }
    }

    private static void styleControls(Container parent) {
        for (Component child : parent.getComponents()) {
            if (child instanceof JButton) {
                styleButton((JButton) child);
            } else if (child instanceof Container) {
                styleControls((Container) child);
            }
        }
    }

    private static void styleButton(JButton button) {
        button.setOpaque(true);
        button.setBackground(new Color(225, 230, 207));
        button.setForeground(INK);
        button.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createLineBorder(new Color(155, 131, 112)),
                BorderFactory.createEmptyBorder(4, 8, 4, 8)));
    }

    private static JLabel label(String text, int size, int style, Color color) {
        JLabel result = new JLabel(text, SwingConstants.LEFT);
        result.setFont(new Font(Font.SANS_SERIF, style, size));
        result.setForeground(color);
        return result;
    }

    private Image loadCharacter() {
        URL resource = CompanionPanel.class.getResource("/art/luna.png");
        if (resource != null) {
            try {
                return ImageIO.read(resource);
            } catch (IOException e) {
                return null;
            }
        }
        return null;
    }

    /** On the EDT, supply a background image or null to restore the default room. */
    public void setSceneBackground(Image background) {
        sceneBackground = background;
        repaint();
    }

    public void setRewardRetryAction(Runnable retry) {
        retryRewards.addActionListener(event -> retry.run());
        retryRewards.setVisible(true);
    }

    public void setController(CompanionController controller) {
        this.controller = controller;
    }

    public void display(CompanionViewModel model) {
        userLabel.setText(model.userName == null ? "Studying with: set your name"
                : "Studying with: " + model.userName);
        editButton.setText(model.userName == null ? "Set your name" : "Edit your name");
        progress.setText(model.progress + " points  ·  " + model.stage);
        progressBar.setValue(Math.min(model.progress, 6));
        progressBar.setToolTipText(model.progress >= 6
                ? "Final temporary stage unlocked"
                : model.progress + " of 6 points towards the final temporary stage");
        message.setText(model.message);
    }

    @Override
    protected void paintComponent(Graphics graphics) {
        super.paintComponent(graphics);
        Graphics2D g = (Graphics2D) graphics.create();
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        int width = getWidth();
        int height = getHeight();
        if (sceneBackground == null) {
            StudyRoomBackdrop.DEFAULT.paint(g, width, height);
        } else {
            int sourceWidth = sceneBackground.getWidth(this);
            int sourceHeight = sceneBackground.getHeight(this);
            if (sourceWidth > 0 && sourceHeight > 0) {
                double scale = Math.max((double) width / sourceWidth, (double) height / sourceHeight);
                int imageWidth = (int) Math.round(sourceWidth * scale);
                int imageHeight = (int) Math.round(sourceHeight * scale);
                g.drawImage(sceneBackground, (width - imageWidth) / 2, (height - imageHeight) / 2,
                        imageWidth, imageHeight, this);
            } else {
                StudyRoomBackdrop.DEFAULT.paint(g, width, height);
                g.drawImage(sceneBackground, 0, 0, this);
            }
        }
        paintCharacter(g, width, height);
        g.dispose();
    }

    private void paintCharacter(Graphics2D g, int width, int height) {
        int size = Math.min(width * 22 / 100, height * 32 / 100);
        int x = width * 80 / 100 - size / 2;
        int y = height * 84 / 100 - size;
        if (character != null) {
            g.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BICUBIC);
            double scale = Math.min((double) size / character.getWidth(this),
                    (double) size / character.getHeight(this));
            int imageWidth = (int) Math.round(character.getWidth(this) * scale);
            int imageHeight = (int) Math.round(character.getHeight(this) * scale);
            g.drawImage(character, x + (size - imageWidth) / 2, y + size - imageHeight,
                    imageWidth, imageHeight, this);
        } else {
            g.setColor(INK);
            g.drawString("Character image unavailable", x, y + size / 2);
        }
    }

    private static final class DialogueBubble extends JTextArea {
        private static final long serialVersionUID = 1L;

        DialogueBubble() {
            super(3, 20);
            setOpaque(false);
        }

        @Override
        protected void paintComponent(Graphics graphics) {
            Graphics2D g = (Graphics2D) graphics.create();
            g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            g.setColor(new Color(251, 244, 232, 245));
            g.fillRoundRect(0, 0, getWidth(), getHeight(), 24, 24);
            g.setColor(new Color(180, 155, 137));
            g.drawRoundRect(0, 0, getWidth() - 1, getHeight() - 1, 24, 24);
            g.dispose();
            super.paintComponent(graphics);
        }
    }

    private static final class RoundedCard extends JPanel {
        private static final long serialVersionUID = 1L;

        RoundedCard() {
            setOpaque(false);
        }

        @Override
        protected void paintComponent(Graphics graphics) {
            Graphics2D g = (Graphics2D) graphics.create();
            g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            g.setColor(new Color(255, 251, 244, 242));
            g.fillRoundRect(0, 0, getWidth(), getHeight(), 28, 28);
            g.setColor(new Color(157, 124, 105));
            g.drawRoundRect(0, 0, getWidth() - 1, getHeight() - 1, 28, 28);
            g.dispose();
            super.paintComponent(graphics);
        }
    }
}
