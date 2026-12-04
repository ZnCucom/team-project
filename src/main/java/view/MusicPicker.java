package view;

import java.awt.BorderLayout;
import java.awt.Dimension;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.util.List;
import java.util.concurrent.CompletionStage;
import java.util.function.Consumer;
import java.util.function.IntConsumer;
import java.util.function.Supplier;
import javax.swing.BorderFactory;
import javax.swing.JButton;
import javax.swing.JFileChooser;
import javax.swing.JList;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JTabbedPane;
import javax.swing.ListSelectionModel;
import javax.swing.filechooser.FileNameExtensionFilter;
import use_case.music.MusicCatalog;
import use_case.music.PreviewPlayer;

/** Keeps the local playlist and online song results in separate tabs. */
final class MusicPicker extends JTabbedPane implements AutoCloseable {
    private static final long serialVersionUID = 1L;
    private final CatalogSearchPanel onlineSearch;

    MusicPicker(List<String> tracks, int selection, IntConsumer select, Consumer<String> importWav,
                MusicCatalog catalog, PreviewPlayer player, Supplier<CompletionStage<Void>> beforePreview) {
        onlineSearch = new CatalogSearchPanel(catalog, player, beforePreview);
        addTab("Local WAV", localPlaylist(tracks, selection, select, importWav));
        addTab("iTunes Search", onlineSearch);
        addChangeListener(event -> {
            if (getSelectedComponent() != onlineSearch) {
                onlineSearch.stopPreview();
            }
        });
    }

    private static JPanel localPlaylist(List<String> tracks, int selection, IntConsumer select,
                                        Consumer<String> importWav) {
        JPanel panel = new JPanel(new BorderLayout(8, 8));
        panel.setBorder(BorderFactory.createEmptyBorder(12, 12, 12, 12));
        JList<String> local = new JList<>(tracks.toArray(new String[0]));
        local.setName("local-wav-list");
        local.getAccessibleContext().setAccessibleName("Local WAV playlist");
        local.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
        if (selection >= 0 && selection < tracks.size()) {
            local.setSelectedIndex(selection);
        }
        JScrollPane scroll = new JScrollPane(local);
        scroll.setPreferredSize(new Dimension(510, 180));
        panel.add(scroll, BorderLayout.CENTER);

        JButton choose = new JButton("Select WAV");
        choose.setName("local-wav-select");
        choose.setEnabled(!local.isSelectionEmpty());
        choose.addActionListener(event -> select.accept(local.getSelectedIndex()));
        local.addListSelectionListener(event -> choose.setEnabled(!local.isSelectionEmpty()));
        local.addMouseListener(new MouseAdapter() {
            @Override
            public void mouseClicked(MouseEvent event) {
                int index = local.locationToIndex(event.getPoint());
                if (event.getClickCount() == 2 && index >= 0
                        && local.getCellBounds(index, index).contains(event.getPoint())) {
                    select.accept(index);
                }
            }
        });
        JButton add = new JButton("Add local WAV…");
        add.addActionListener(event -> {
            JFileChooser chooser = new JFileChooser();
            chooser.setFileFilter(new FileNameExtensionFilter("WAV audio (*.wav)", "wav"));
            chooser.setAcceptAllFileFilterUsed(false);
            if (chooser.showOpenDialog(panel) == JFileChooser.APPROVE_OPTION) {
                importWav.accept(chooser.getSelectedFile().getAbsolutePath());
            }
        });
        JPanel controls = new JPanel(new BorderLayout(8, 0));
        controls.add(add, BorderLayout.WEST);
        controls.add(choose, BorderLayout.EAST);
        panel.add(controls, BorderLayout.SOUTH);
        return panel;
    }

    @Override
    public void close() {
        onlineSearch.close();
    }
}
