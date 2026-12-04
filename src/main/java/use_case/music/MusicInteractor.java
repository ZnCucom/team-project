package use_case.music;

import entity.MusicTrack;
import java.io.IOException;
import java.util.ArrayList;
import java.util.List;

/** Coordinates playlist state, persistence, and playback without Swing. */
public class MusicInteractor implements MusicInputBoundary {
  private final PlaylistStorage storage;
  private final MusicFileAccess files;
  private final MusicPlayer player;
  private final MusicOutputBoundary presenter;
  private final List<MusicTrack> tracks = new ArrayList<>();
  private final List<String> importedPaths = new ArrayList<>();
  private int selected = 0;
  private MusicTrack loaded;
  private boolean canSave = true;
  private boolean playlistLoaded;
  private String storageWarning = "";
  private String message = "Select a track and press Play.";

  public MusicInteractor(MusicTrack builtIn, PlaylistStorage storage,
                         MusicFileAccess files, MusicPlayer player,
                         MusicOutputBoundary presenter) {
    this.storage = storage;
    this.files = files;
    this.player = player;
    this.presenter = presenter;
    tracks.add(builtIn);
    loaded = builtIn;
  }

  @Override
  public void execute(MusicInputData input) {
    switch (input.getAction()) {
      case LOAD:
        if (!playlistLoaded) {
          playlistLoaded = true;
          load();
        }
        break;
      case ADD:
        add(input.getPath());
        break;
      case SELECT:
        select(input.getIndex());
        break;
      case PLAY_PAUSE:
        playPause();
        break;
      case PAUSE:
        pause();
        break;
      case PREVIOUS:
        move(-1);
        break;
      case NEXT:
        move(1);
        break;
      case REFRESH:
        break;
      default:
        throw new IllegalArgumentException("Unknown action");
    }
    presenter.present(new MusicOutputData(tracks, selected, tracks.indexOf(loaded),
        player.isPlaying(), message, storageWarning));
  }

  private void load() {
    try {
      List<String> lines = storage.loadPlaylist();
      if (lines.isEmpty()) {
        throw new IOException("Missing selection");
      }
      int missing = 0;
      for (int i = 1; i < lines.size(); i++) {
        String path = lines.get(i);
        importedPaths.add(path);
        try {
          MusicTrack track = files.read(path);
          tracks.add(track);
          if (track.getPath().equals(lines.get(0))) {
            selected = tracks.size() - 1;
          }
        } catch (IOException e) {
          missing++;
        }
      }
      if (missing > 0) {
        message = missing + " saved file(s) could not be found or opened.";
      }
    } catch (IOException e) {
      canSave = false;
      storageWarning = "Could not load saved playlist; saving is disabled.";
    }
  }

  private void add(String path) {
    if (path == null) {
      return;
    }
    try {
      MusicTrack track = files.read(path);
      importedPaths.add(track.getPath());
      tracks.add(track);
      selected = tracks.size() - 1;
      message = "Added: " + track.getName();
      save();
    } catch (IOException e) {
      message = "Could not open: " + path;
    }
  }

  private void select(int index) {
    if (index >= 0 && index < tracks.size() && index != selected) {
      selected = index;
      save();
    }
  }

  private void save() {
    if (!canSave) {
      return;
    }
    try {
      MusicTrack track = tracks.get(selected);
      storage.savePlaylist(track.isBuiltIn() ? "BUILT_IN" : track.getPath(), importedPaths);
      storageWarning = "";
    } catch (IOException e) {
      storageWarning = "Playlist was not saved; changes are temporary.";
    }
  }

  private void pause() {
    if (loaded != null && player.isPlaying()) {
      player.pause();
      message = "Paused: " + loaded.getName();
    }
  }

  private void playPause() {
    MusicTrack track = tracks.get(selected);
    try {
      if (track != loaded || player.isAtEnd()) {
        player.play(track.getSource());
        loaded = track;
      } else if (player.isPlaying()) {
        player.pause();
        message = "Paused: " + track.getName();
        return;
      } else {
        player.resume();
      }
      message = "Playing: " + track.getName();
    } catch (IOException e) {
      message = "Could not play: " + track.getName();
    }
  }

  private void move(int offset) {
    int next = selected + offset;
    if (next < 0 || next >= tracks.size()) {
      return;
    }
    selected = next;
    save();
    MusicTrack track = tracks.get(selected);
    if (track == loaded) {
      player.restart();
      message = "Playing: " + track.getName();
    } else {
      playPause();
    }
  }
}
