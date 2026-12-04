package data_access.itunes;

import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpServer;
import java.io.IOException;
import java.net.InetSocketAddress;
import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicReference;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import use_case.music.CatalogTrack;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ITunesCatalogTest {
    private static final String SONG = "https://music.apple.com/ca/album/late-night/123?i=456";
    private static final String LEGACY_SONG = "https://itunes.apple.com/ca/album/late-night/123?i=456";
    private final AtomicInteger requests = new AtomicInteger();
    private final AtomicInteger status = new AtomicInteger(200);
    private final AtomicReference<String> request = new AtomicReference<>();
    private final AtomicReference<String> authorization = new AtomicReference<>();
    private final AtomicReference<String> body = new AtomicReference<>("{\"resultCount\":0,\"results\":[]}");
    private HttpServer server;
    private ITunesCatalog catalog;

    @BeforeEach
    void startFakeCatalog() throws IOException {
        server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        server.createContext("/search", this::respond);
        server.start();
        catalog = new ITunesCatalog(URI.create("http://127.0.0.1:" + server.getAddress().getPort() + "/search"));
    }

    @AfterEach
    void stopFakeCatalog() {
        server.stop(0);
    }

    @Test
    void searchesSongsInCanadaWithAnEncodedQueryAndNoAuthentication() throws Exception {
        body.set("{\"results\":[" + track("song", SONG) + "]}");

        List<CatalogTrack> tracks = catalog.search(" Bossa + 雨 & jazz? ");

        assertEquals("GET /search?term=Bossa+%2B+%E9%9B%A8+%26+jazz%3F&country=CA&media=music&entity=song&limit=10",
                request.get());
        assertNull(authorization.get());
        assertEquals(1, requests.get());
        assertEquals(1, tracks.size());
        assertEquals("Late Night — Luna", tracks.get(0).toString());
        assertEquals(URI.create(SONG), tracks.get(0).getLink());
    }

    @Test
    void keepsOnlySongsWithSecureAppleLinks() throws Exception {
        body.set("{\"results\":[null," + String.join(",",
                track("song", LEGACY_SONG),
                track("album", SONG),
                track("song", "https://music.apple.com.example.net/album/123"),
                track("song", "http://music.apple.com/album/123"),
                track("song", "https://elsewhere.example@music.apple.com/album/123"),
                track("song", "https://music.apple.com:8080/album/123"),
                track("song", "not a link")) + "]}");

        List<CatalogTrack> tracks = catalog.search("night");

        assertEquals(1, tracks.size());
        assertEquals(URI.create(LEGACY_SONG), tracks.get(0).getLink());
    }

    @Test
    void acceptsApplePreviewStreamsButKeepsSongsWithoutPreviews() throws Exception {
        String preview = "https://audio-ssl.itunes.apple.com/itunes-assets/AudioPreview/example.m4a";
        String lookalike = "https://audio-ssl.itunes.apple.com.example.net/example.m4a";
        body.set("{\"results\":[" + trackWithPreview(preview) + "," + trackWithPreview(lookalike)
                + "," + track("song", SONG) + "]}");

        List<CatalogTrack> tracks = catalog.search("night");

        assertEquals(3, tracks.size());
        assertEquals(URI.create(preview), tracks.get(0).getPreviewUrl().orElseThrow());
        assertTrue(tracks.get(1).getPreviewUrl().isEmpty());
        assertTrue(tracks.get(2).getPreviewUrl().isEmpty());
    }

    @Test
    void skipsTheNetworkForBlankQueries() throws Exception {
        assertTrue(catalog.search("  ").isEmpty());
        assertEquals(0, requests.get());
    }

    @Test
    void distinguishesNoMatchesFromAnUnexpectedResponse() throws Exception {
        assertTrue(catalog.search("nothing").isEmpty());

        body.set("{\"results\":null}");
        IOException missingResults = assertThrows(IOException.class, () -> catalog.search("night"));
        assertTrue(missingResults.getMessage().contains("unexpected response"));

        body.set("{this is not JSON");
        IOException malformed = assertThrows(IOException.class, () -> catalog.search("night"));
        assertTrue(malformed.getMessage().contains("unexpected response"));
    }

    @Test
    void reportsRateLimitsAndServiceErrorsWithoutRetrying() {
        status.set(429);
        IOException limited = assertThrows(IOException.class, () -> catalog.search("night"));
        assertTrue(limited.getMessage().contains("Try again later."));
        assertEquals(1, requests.get());

        status.set(503);
        IOException unavailable = assertThrows(IOException.class, () -> catalog.search("night"));
        assertTrue(unavailable.getMessage().contains("HTTP 503"));
        assertEquals(2, requests.get());
    }

    private static String track(String kind, String url) {
        return "{\"kind\":\"" + kind + "\",\"trackName\":\"Late Night\",\"artistName\":\"Luna\","
                + "\"trackViewUrl\":\"" + url + "\"}";
    }

    private static String trackWithPreview(String url) {
        String song = track("song", SONG);
        return song.substring(0, song.length() - 1) + ",\"previewUrl\":\"" + url + "\"}";
    }

    private void respond(HttpExchange exchange) throws IOException {
        requests.incrementAndGet();
        request.set(exchange.getRequestMethod() + " " + exchange.getRequestURI().toASCIIString());
        authorization.set(exchange.getRequestHeaders().getFirst("Authorization"));
        byte[] bytes = body.get().getBytes(StandardCharsets.UTF_8);
        try {
            exchange.getResponseHeaders().set("Content-Type", "application/json");
            exchange.sendResponseHeaders(status.get(), bytes.length);
            exchange.getResponseBody().write(bytes);
        } finally {
            exchange.close();
        }
    }
}
