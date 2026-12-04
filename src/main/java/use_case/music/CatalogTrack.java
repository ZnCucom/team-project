package use_case.music;

import java.net.URI;
import java.util.Optional;

/** A search result and its link to the original music service. */
public final class CatalogTrack {
    private final String title;
    private final String artists;
    private final URI link;
    private final URI previewUrl;

    public CatalogTrack(String title, String artists, URI link) {
        this(title, artists, link, null);
    }

    public CatalogTrack(String title, String artists, URI link, URI previewUrl) {
        this.title = title;
        this.artists = artists;
        this.link = link;
        this.previewUrl = previewUrl;
    }

    public Optional<URI> getPreviewUrl() {
        return Optional.ofNullable(previewUrl);
    }

    public URI getLink() {
        return link;
    }

    @Override
    public String toString() {
        return artists.isEmpty() ? title : title + " — " + artists;
    }
}
