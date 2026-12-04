package use_case.music;

import java.io.IOException;
import java.util.List;

/** Searchable song metadata, separate from the local WAV player. */
@FunctionalInterface
public interface MusicCatalog {
    List<CatalogTrack> search(String query) throws IOException, InterruptedException;
}
