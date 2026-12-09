package edu.sbx;

import java.io.IOException;
import java.net.*;
import java.net.http.*;
import java.time.Duration;
import java.util.*;

// A narrow, trusted loopback teaching adapter. Never accepts an arbitrary forwarding URL.
// Not a general SSRF sanitizer, TLS/DNS policy, credential broker, or external egress boundary.
public final class FixedRouteClient {
    public enum Outcome { ALLOWED, DENIED_ROUTE, DENIED_REDIRECT, DENIED_RESPONSE, UNAVAILABLE }
    private final URI route;
    private final HttpClient http = HttpClient.newBuilder().proxy(ProxySelector.of(null))
        .connectTimeout(Duration.ofSeconds(2)).followRedirects(HttpClient.Redirect.NEVER).build();
    private final List<Outcome> audit = new ArrayList<>();
    public FixedRouteClient(URI trustedRoute) {
        if (!"http".equals(trustedRoute.getScheme()) || !"127.0.0.1".equals(trustedRoute.getHost())
            || trustedRoute.getPort() < 1 || !"/status".equals(trustedRoute.getRawPath())
            || trustedRoute.getRawUserInfo()!=null || trustedRoute.getRawQuery()!=null || trustedRoute.getRawFragment()!=null)
            throw new IllegalArgumentException("local fixture route required");
        this.route = trustedRoute;
    }
    private synchronized Outcome record(Outcome value) {
        if (audit.size() == 128) audit.removeFirst();
        audit.add(value);
        return value;
    }
    public synchronized List<Outcome> audit() {return List.copyOf(audit);}
    public Outcome read(String method, URI proposed) {
        if (!"GET".equals(method) || proposed == null || !route.toString().equals(proposed.toString()))
            return record(Outcome.DENIED_ROUTE);
        try {
            var request = HttpRequest.newBuilder(route).GET().timeout(Duration.ofSeconds(3)).build();
            // The fixture only emits fixed small responses; this discards the body and never
            // follows Location. Production requires its own overall deadline and size enforcement.
            var response = http.send(request,HttpResponse.BodyHandlers.discarding());
            if (response.statusCode() >= 300 && response.statusCode() < 400)
                return record(Outcome.DENIED_REDIRECT);
            return record(response.statusCode() == 200 ? Outcome.ALLOWED : Outcome.DENIED_RESPONSE);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            return record(Outcome.UNAVAILABLE);
        } catch (IOException e) {
            return record(Outcome.UNAVAILABLE);
        }
    }
}
