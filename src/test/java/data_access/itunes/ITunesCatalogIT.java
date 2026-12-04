package data_access.itunes;

import java.util.List;
import org.junit.jupiter.api.Test;
import use_case.music.CatalogTrack;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Opt-in smoke test through the production adapter and the public iTunes API. */
class ITunesCatalogIT {
    @Test
    void searchesTheCanadianStorefrontWithoutCredentials() throws Exception {
        List<CatalogTrack> tracks = new ITunesCatalog().search("Daft Punk");

        assertTrue(tracks.stream().anyMatch(track -> track.toString().contains("Daft Punk")));
        assertTrue(tracks.size() <= 10);
    }
}
