package view;

import interface_adapter.music.MusicController;
import interface_adapter.music.MusicViewModel;
import interface_adapter.music.MusicVolumeControl;
import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Component;
import java.awt.Dialog;
import java.awt.Dimension;
import java.awt.Font;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.util.concurrent.CompletableFuture;
import javax.swing.BorderFactory;
import javax.swing.Box;
import javax.swing.BoxLayout;
import javax.swing.JButton;
import javax.swing.JDialog;
import javax.swing.JLabel;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.JSlider;
import javax.swing.SwingUtilities;
import javax.swing.Timer;
import javax.swing.WindowConstants;
import use_case.music.MusicCatalog;
import use_case.music.MusicInputData;
import use_case.music.PreviewPlayer;

/** Compact Swing view over the existing music controller and view model. */
public final class MusicDock extends JPanel implements AutoCloseable {
    private static final long serialVersionUID = 1L;
    private final MusicController controller;
    private final MusicViewModel model;
    private final MusicVolumeControl volumeControl;
    private final MusicCatalog catalog;
    private final PreviewPlayer previewPlayer;
    private final JLabel track = new JLabel();
    private final JLabel status = new JLabel();
    private final JButton play = new JButton("Play");
    private final JButton playlist = new JButton("Playlist");
    private final JSlider volume = new JSlider(0, 100, 100);
    private final Timer refreshTimer;

    public MusicDock(MusicController controller, MusicViewModel model, MusicVolumeControl volumeControl,
                     MusicCatalog catalog, PreviewPlayer previewPlayer) {
        this.controller = controller;
        this.model = model;
        this.volumeControl = volumeControl;
        this.catalog = catalog;
        this.previewPlayer = previewPlayer;
        setOpaque(false);
        setLayout(new BorderLayout(8, 3));
        setBorder(BorderFactory.createEmptyBorder(8, 12, 8, 12));
        JPanel labels = new JPanel();
        labels.setOpaque(false);
        labels.setLayout(new BoxLayout(labels, BoxLayout.Y_AXIS));
        track.setFont(new Font(Font.SANS_SERIF, Font.BOLD, 13));
        track.setForeground(new Color(93, 65, 53));
        status.setFont(new Font(Font.SANS_SERIF, Font.PLAIN, 11));
        status.setForeground(new Color(90, 72, 72));
        labels.add(track);
        labels.add(status);
        add(labels, BorderLayout.NORTH);

        JPanel controls = new JPanel();
        controls.setOpaque(false);
        controls.setLayout(new BoxLayout(controls, BoxLayout.X_AXIS));
        JButton previous = new JButton("Prev");
        JButton next = new JButton("Next");
        previous.addActionListener(event -> send(MusicInputData.Action.PREVIOUS, -1, null));
        play.addActionListener(event -> send(MusicInputData.Action.PLAY_PAUSE, -1, null));
        next.addActionListener(event -> send(MusicInputData.Action.NEXT, -1, null));
        playlist.addActionListener(event -> showPlaylist());
        controls.add(previous);
        controls.add(play);
        controls.add(next);
        controls.add(playlist);
        controls.add(Box.createHorizontalStrut(6));
        controls.add(new JLabel("Volume"));
        volume.setOpaque(false);
        volume.setPreferredSize(new Dimension(85, 26));
        volume.setMaximumSize(new Dimension(110, 28));
        volume.setToolTipText("Volume");
        volume.addChangeListener(event -> {
            if (!volume.getValueIsAdjusting()) {
                volumeControl.requestVolume(volume.getValue(), this::volumeAvailability);
            }
        });
        controls.add(volume);
        add(controls, BorderLayout.CENTER);
        model.setListener(this::refresh);
        send(MusicInputData.Action.LOAD, -1, null);
        refreshTimer = new Timer(250, event -> send(MusicInputData.Action.REFRESH, -1, null));
        refreshTimer.start();
        volumeControl.requestVolume(100, this::volumeAvailability);
    }

    private void volumeAvailability(boolean available) {
        volume.setEnabled(available);
        volume.setToolTipText(available ? "Volume" : "Volume is unavailable for this audio device");
    }

    private void showPlaylist() {
        JDialog dialog = new JDialog(SwingUtilities.getWindowAncestor(this), "Choose music",
                Dialog.ModalityType.DOCUMENT_MODAL);
        MusicPicker picker = new MusicPicker(model.getTracks(), model.getSelectedIndex(), index -> {
            send(MusicInputData.Action.SELECT, index, null);
            dialog.dispose();
        }, path -> {
            send(MusicInputData.Action.ADD, -1, path);
            dialog.dispose();
        }, catalog, previewPlayer, controller::pauseForPreview);
        dialog.setDefaultCloseOperation(WindowConstants.DISPOSE_ON_CLOSE);
        dialog.setContentPane(picker);
        dialog.pack();
        dialog.setLocationRelativeTo(this);
        try {
            dialog.setVisible(true);
        } finally {
            picker.close();
            dialog.dispose();
        }
    }

    /** Keeps catalog search available even if the local WAV player failed to start. */
    public static void openOnlineSearch(Component parent, MusicCatalog catalog, PreviewPlayer previewPlayer) {
        try (CatalogSearchPanel panel = new CatalogSearchPanel(catalog, previewPlayer, () -> CompletableFuture.completedFuture(null))) {
            JOptionPane.showMessageDialog(parent, panel, "iTunes Search", JOptionPane.PLAIN_MESSAGE);
        }
    }


    private void send(MusicInputData.Action action, int index, String path) {
        controller.execute(action, index, path);
    }

    private void refresh() {
        int current = model.getLoadedIndex();
        if (!model.isPlaying()) {
            current = model.getSelectedIndex();
        }
        track.setText(current >= 0 && current < model.getTracks().size()
                ? model.getTracks().get(current) : "No track selected");
        play.setText(model.isPlaying() ? "Pause" : "Play");
        status.setText(model.displayMessage());
        track.setToolTipText(track.getText());
        status.setToolTipText(status.getText());
    }

    @Override
    public void close() {
        refreshTimer.stop();
        model.setListener(null);
    }

    @Override
    protected void paintComponent(Graphics graphics) {
        Graphics2D g = (Graphics2D) graphics.create();
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        g.setColor(new Color(255, 251, 244, 245));
        g.fillRoundRect(0, 0, getWidth(), getHeight(), 24, 24);
        g.setColor(new Color(157, 124, 105));
        g.drawRoundRect(0, 0, getWidth() - 1, getHeight() - 1, 24, 24);
        g.dispose();
        super.paintComponent(graphics);
    }
}
