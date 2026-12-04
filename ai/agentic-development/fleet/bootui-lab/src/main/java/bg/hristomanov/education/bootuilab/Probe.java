package bg.hristomanov.education.bootuilab;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;

/** Local synthetic-only probe; no AI provider or client SDK. */
public final class Probe {
    private Probe() {}

    public static HttpResponse<String> get(int port, String path) throws Exception {
        return request(port, path, null);
    }

    public static HttpResponse<String> post(int port, String path, String json) throws Exception {
        return request(port, path, json);
    }

    private static HttpResponse<String> request(int port, String path, String json) throws Exception {
        if (port < 1 || port > 65535 || !path.startsWith("/") || path.startsWith("//")) {
            throw new IllegalArgumentException("Invalid local route");
        }
        URI target = URI.create("http://127.0.0.1:" + port + path);
        HttpRequest.Builder request = HttpRequest.newBuilder(target).timeout(Duration.ofSeconds(15))
                .header("Accept", "application/json");
        if (json == null) request.GET();
        else request.header("Content-Type", "application/json")
                .header("Origin", "http://127.0.0.1:" + port)
                .POST(HttpRequest.BodyPublishers.ofString(json));
        try (HttpClient client = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(5)).build()) {
            return client.send(request.build(), HttpResponse.BodyHandlers.ofString());
        }
    }
}
