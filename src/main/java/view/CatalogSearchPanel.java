package view;

import java.awt.BorderLayout;
import java.awt.Desktop;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.io.IOException;
import java.net.URI;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.CompletionStage;
import java.util.concurrent.ExecutionException;
import java.util.function.Supplier;
import javax.swing.BorderFactory;
import javax.swing.DefaultListCellRenderer;
import javax.swing.DefaultListModel;
import javax.swing.JEditorPane;
import javax.swing.JButton;
import javax.swing.JLabel;
import javax.swing.JList;
import javax.swing.JPanel;
import javax.swing.JProgressBar;
import javax.swing.JScrollPane;
import javax.swing.JTextArea;
import javax.swing.JTextField;
import javax.swing.ListSelectionModel;
import javax.swing.SwingUtilities;
import javax.swing.SwingWorker;
import javax.swing.event.HyperlinkEvent;
import use_case.music.CatalogTrack;
import use_case.music.MusicCatalog;
import use_case.music.PreviewPlayer;

/** Search and promotional preview controls, separate from the local WAV playlist. */
final class CatalogSearchPanel extends JPanel implements AutoCloseable {
    private static final long serialVersionUID = 1L;
    private final MusicCatalog catalog;
    private final PreviewPlayer player;
    private final Supplier<CompletionStage<Void>> beforePreview;
    private final JTextField query = new JTextField(23);
    private final JButton searchButton = new JButton("Search");
    private final JTextArea status = new JTextArea("Enter a song or artist name.", 2, 1);
    private final DefaultListModel<CatalogTrack> matches = new DefaultListModel<>();
    private final JList<CatalogTrack> results = new JList<>(matches);
    private final JButton play = new JButton("Play");
    private final JButton stop = new JButton("Stop");
    private final JProgressBar progress = new JProgressBar(0, 1000);
    private SwingWorker<List<CatalogTrack>, Void> pending;
    private PreviewPlayer.Control playback;
    private long generation;
    private long duration;
    private boolean preparing;
    private boolean stopping;
    private boolean closed;

    CatalogSearchPanel(MusicCatalog catalog, PreviewPlayer player, Supplier<CompletionStage<Void>> beforePreview) {
        this.catalog = catalog;
        this.player = player;
        this.beforePreview = beforePreview;
        setLayout(new BorderLayout(8, 8));
        setBorder(BorderFactory.createEmptyBorder(12, 12, 12, 12));

        JPanel searchBar = new JPanel(new BorderLayout(10, 0));
        searchBar.add(new JLabel("iTunes Search"), BorderLayout.WEST);
        query.setName("catalog-query");
        query.getAccessibleContext().setAccessibleName("Song or artist name");
        query.addActionListener(event -> search());
        searchBar.add(query, BorderLayout.CENTER);
        searchButton.setName("catalog-search");
        searchButton.addActionListener(event -> search());
        searchBar.add(searchButton, BorderLayout.EAST);
        add(searchBar, BorderLayout.NORTH);

        results.setName("catalog-results");
        results.getAccessibleContext().setAccessibleName("Online song results");
        results.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
        DefaultListCellRenderer renderer = new DefaultListCellRenderer();
        renderer.putClientProperty("html.disable", Boolean.TRUE);
        results.setCellRenderer(renderer);
        results.addListSelectionListener(event -> {
            if (!event.getValueIsAdjusting()) {
                selectionChanged();
            }
        });
        JScrollPane resultScroll = new JScrollPane(results);
        resultScroll.setPreferredSize(new Dimension(510, 180));
        add(resultScroll, BorderLayout.CENTER);
        add(previewControls(), BorderLayout.SOUTH);
    }

    private JPanel previewControls() {
        JPanel footer = new JPanel(new BorderLayout(0, 4));
        status.setName("catalog-status");
        status.setEditable(false);
        status.setFocusable(false);
        status.setOpaque(false);
        status.setLineWrap(true);
        status.setWrapStyleWord(true);
        footer.add(status, BorderLayout.NORTH);

        JPanel buttons = new JPanel(new FlowLayout(FlowLayout.LEADING, 6, 0));
        play.setName("catalog-preview");
        play.addActionListener(event -> playSelected());
        stop.setName("catalog-stop-preview");
        stop.addActionListener(event -> stopPreview());
        buttons.add(play);
        buttons.add(stop);

        JPanel transport = new JPanel(new BorderLayout(8, 0));
        transport.add(buttons, BorderLayout.WEST);
        progress.setName("catalog-preview-progress");
        progress.getAccessibleContext().setAccessibleName("Preview playback progress");
        progress.setStringPainted(true);
        showProgress(0, 0);
        transport.add(progress, BorderLayout.CENTER);
        footer.add(transport, BorderLayout.CENTER);
        footer.add(sourceNote(), BorderLayout.SOUTH);
        updatePlaybackButtons();
        return footer;
    }

    /** Apple requires a nearby store link for promotional previews, separate from playback controls. */
    private JEditorPane sourceNote() {
        String artwork = CatalogSearchPanel.class.getResource("/music/itunes-store-badge.png").toExternalForm();
        String html = "<html><body><table cellspacing='3'><tr><td>Previews provided courtesy of iTunes.</td>"
                + "<td><a href='#song'><img src='" + artwork
                + "' height='30' width='103' alt='iTunes Store'></a></td></tr></table></body></html>";
        JEditorPane source = new JEditorPane("text/html", html);
        source.setName("catalog-source");
        source.getAccessibleContext().setAccessibleName("iTunes preview source");
        source.setEditable(false);
        source.setOpaque(false);
        source.setPreferredSize(new Dimension(450, 38));
        source.addHyperlinkListener(event -> {
            if (event.getEventType() == HyperlinkEvent.EventType.ACTIVATED) {
                openSelected();
            }
        });
        return source;
    }

    private void selectionChanged() {
        stopPreview();
        showProgress(0, 0);
        CatalogTrack track = results.getSelectedValue();
        if (track != null) {
            status.setText(track.getPreviewUrl().isPresent()
                    ? "Click Play to listen to the preview." : "No preview is available for this song.");
        }
    }

    private void updatePlaybackButtons() {
        CatalogTrack track = results.getSelectedValue();
        play.setEnabled(!preparing && playback == null && track != null && track.getPreviewUrl().isPresent());
        stop.setEnabled(preparing || (playback != null && !stopping));
    }

    private void playSelected() {
        CatalogTrack track = results.getSelectedValue();
        URI source = track == null ? null : track.getPreviewUrl().orElse(null);
        if (preparing || playback != null || source == null) {
            return;
        }

        preparing = true;
        long attempt = ++generation;
        showProgress(0, 0);
        progress.setIndeterminate(true);
        progress.setString("Loading…");
        status.setText("Loading preview…");
        updatePlaybackButtons();

        beforePreview.get().whenComplete((unused, failure) -> SwingUtilities.invokeLater(() -> {
            if (closed || attempt != generation) {
                return;
            }
            preparing = false;
            if (failure != null) {
                playbackCompleted(PreviewPlayer.Result.FAILED);
            } else {
                startPreview(source, attempt);
            }
        }));
    }

    private void startPreview(URI source, long attempt) {
        playback = player.start(source, new PreviewPlayer.Listener() {
            @Override
            public void progress(long elapsed, long total) {
                SwingUtilities.invokeLater(() -> {
                    if (!closed && attempt == generation && !stopping) {
                        status.setText("Playing preview…");
                        showProgress(elapsed, total);
                    }
                });
            }

            @Override
            public void completed(PreviewPlayer.Result result) {
                SwingUtilities.invokeLater(() -> {
                    if (!closed && attempt == generation) {
                        playbackCompleted(result);
                    }
                });
            }
        });
        updatePlaybackButtons();
    }

    private void playbackCompleted(PreviewPlayer.Result result) {
        playback = null;
        stopping = false;
        if (result == PreviewPlayer.Result.FINISHED) {
            status.setText("Preview finished.");
        } else {
            showProgress(0, duration);
            if (pending == null) {
                CatalogTrack selected = results.getSelectedValue();
                if (selected != null && selected.getPreviewUrl().isEmpty()) {
                    status.setText("No preview is available for this song.");
                } else if (result == PreviewPlayer.Result.STOPPED) {
                    status.setText("Preview stopped.");
                } else {
                    status.setText("Could not play this preview. Check your connection and audio output.");
                }
            }
        }
        updatePlaybackButtons();
    }

    void stopPreview() {
        if (preparing) {
            preparing = false;
            generation++;
            showProgress(0, duration);
            status.setText("Preview stopped.");
        } else if (playback != null && !stopping) {
            stopping = true;
            showProgress(0, duration);
            status.setText("Stopping preview…");
            playback.stop();
        }
        updatePlaybackButtons();
    }

    private void showProgress(long elapsed, long total) {
        duration = total;
        long visibleElapsed = total > 0 ? Math.min(elapsed, total) : elapsed;
        progress.setIndeterminate(false);
        progress.setValue(total > 0 ? (int) Math.round(1000.0 * visibleElapsed / total) : 0);
        progress.setString(formatTime(visibleElapsed) + " / " + (total > 0 ? formatTime(total) : "--:--"));
    }

    private static String formatTime(long millis) {
        long seconds = Math.max(0, millis) / 1000;
        return String.format(Locale.ROOT, "%d:%02d", seconds / 60, seconds % 60);
    }

    private void search() {
        if (pending != null) {
            return;
        }
        stopPreview();
        String term = query.getText().strip();
        matches.clear();
        if (term.isEmpty()) {
            status.setText("Enter a song or artist name.");
            return;
        }

        query.setEnabled(false);
        searchButton.setEnabled(false);
        status.setText("Searching iTunes…");
        pending = new SwingWorker<>() {
            @Override
            protected List<CatalogTrack> doInBackground() throws IOException, InterruptedException {
                return catalog.search(term);
            }

            @Override
            protected void done() {
                if (pending != this) {
                    return;
                }
                pending = null;
                try {
                    List<CatalogTrack> tracks = get();
                    matches.addAll(tracks);
                    if (tracks.isEmpty()) {
                        status.setText("No songs matched. Try a different song or artist.");
                    } else {
                        results.setSelectedIndex(0);
                    }
                } catch (ExecutionException failed) {
                    Throwable cause = failed.getCause();
                    status.setText(cause instanceof IOException ? cause.getMessage() : "Online song search failed.");
                } catch (InterruptedException interrupted) {
                    Thread.currentThread().interrupt();
                    status.setText("Online song search was interrupted.");
                } finally {
                    query.setEnabled(true);
                    searchButton.setEnabled(true);
                }
            }
        };
        pending.execute();
    }

    private void openSelected() {
        CatalogTrack track = results.getSelectedValue();
        if (track == null) {
            return;
        }
        URI link = track.getLink();
        try {
            Desktop.getDesktop().browse(link);
        } catch (IOException | UnsupportedOperationException | SecurityException failed) {
            status.setText("Could not open the song page. Open this link in your browser: " + link);
        }
    }

    @Override
    public void close() {
        closed = true;
        stopPreview();
        if (pending != null) {
            SwingWorker<List<CatalogTrack>, Void> search = pending;
            pending = null;
            search.cancel(true);
        }
    }
}
