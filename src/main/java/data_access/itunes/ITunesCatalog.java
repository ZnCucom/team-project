package data_access.itunes;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonParseException;
import com.google.gson.Strictness;
import java.io.IOException;
import java.net.URI;
import java.net.URLEncoder;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import use_case.music.CatalogTrack;
import use_case.music.MusicCatalog;

/** Looks up public song metadata in the Canadian iTunes storefront without credentials. */
public final class ITunesCatalog implements MusicCatalog {
    private static final URI SEARCH_ENDPOINT = URI.create("https://itunes.apple.com/search");
    private static final Duration TIMEOUT = Duration.ofSeconds(8);
    private static final Gson JSON = new GsonBuilder().setStrictness(Strictness.STRICT).create();
    private static final String INVALID_RESPONSE = "iTunes Search returned an unexpected response.";
    private final URI endpoint;
    private HttpClient client;

    public ITunesCatalog() {
        this(SEARCH_ENDPOINT);
    }

    ITunesCatalog(URI endpoint) {
        this.endpoint = endpoint;
    }

    @Override
    public List<CatalogTrack> search(String query) throws IOException, InterruptedException {
        String term = query.strip();
        if (term.isEmpty()) {
            return List.of();
        }
        String encoded = URLEncoder.encode(term, StandardCharsets.UTF_8);
        URI url = URI.create(endpoint + "?term=" + encoded + "&country=CA&media=music&entity=song&limit=10");
        HttpRequest request = HttpRequest.newBuilder(url).timeout(TIMEOUT)
                .header("Accept", "application/json").GET().build();
        HttpResponse<String> response = send(request);
        if (response.statusCode() == 429) {
            throw new IOException("iTunes Search is receiving too many requests. Try again later.");
        }
        if (response.statusCode() != 200) {
            throw new IOException("iTunes Search is unavailable (HTTP " + response.statusCode() + ").");
        }
        return parse(response.body());
    }

    private synchronized HttpClient client() {
        if (client == null) {
            client = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(5)).build();
        }
        return client;
    }

    private HttpResponse<String> send(HttpRequest request) throws IOException, InterruptedException {
        try {
            return client().send(request, HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8));
        } catch (IOException failure) {
            throw new IOException("Could not connect to iTunes Search. Check your connection and try again.", failure);
        }
    }

    private static List<CatalogTrack> parse(String body) throws IOException {
        SearchResponse response;
        try {
            response = JSON.fromJson(body, SearchResponse.class);
        } catch (JsonParseException failed) {
            throw new IOException(INVALID_RESPONSE, failed);
        }
        if (response == null || response.results == null) {
            throw new IOException(INVALID_RESPONSE);
        }

        List<CatalogTrack> matches = new ArrayList<>();
        for (Track track : response.results) {
            if (track != null && "song".equals(track.kind) && track.trackName != null
                    && !track.trackName.isBlank() && track.artistName != null && !track.artistName.isBlank()) {
                URI link = appleLink(track.trackViewUrl, "music.apple.com", "itunes.apple.com");
                if (link != null) {
                    URI previewUrl = appleLink(track.previewUrl, "audio-ssl.itunes.apple.com", "audio.itunes.apple.com");
                    matches.add(new CatalogTrack(track.trackName, track.artistName, link, previewUrl));
                }
            }
        }
        return matches;
    }

    private static URI appleLink(String value, String hostA, String hostB) {
        if (value == null) {
            return null;
        }
        try {
            URI link = URI.create(value);
            String host = link.getHost();
            if ("https".equalsIgnoreCase(link.getScheme()) && link.getUserInfo() == null
                    && (link.getPort() == -1 || link.getPort() == 443)
                    && (hostA.equalsIgnoreCase(host) || hostB.equalsIgnoreCase(host))) {
                return link;
            }
        } catch (IllegalArgumentException ignored) {
            // Keep malformed links out of the list.
        }
        return null;
    }

    private static final class SearchResponse {
        private List<Track> results;
    }

    private static final class Track {
        private String kind;
        private String trackName;
        private String artistName;
        private String trackViewUrl;
        private String previewUrl;
    }
}
