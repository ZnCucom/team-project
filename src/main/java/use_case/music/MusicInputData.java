package use_case.music;

/** One user request and its optional track index or file path. */
public class MusicInputData {
  public enum Action { LOAD, ADD, SELECT, PLAY_PAUSE, PAUSE, PREVIOUS, NEXT, REFRESH }

  private final Action action;
  private final int index;
  private final String path;

  public MusicInputData(Action action, int index, String path) {
    this.action = action;
    this.index = index;
    this.path = path;
  }

  public Action getAction() {
    return action;
  }

  public int getIndex() {
    return index;
  }

  public String getPath() {
    return path;
  }
}
