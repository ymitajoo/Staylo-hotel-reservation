package com.hotel.web;

import com.hotel.domain.Guest;
import com.hotel.observer.NotificationFeed;
import com.hotel.service.BookingService;
import com.hotel.service.GuestService;
import com.hotel.service.RoomService;
import com.hotel.repository.FeatureRepository;
import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpServer;

import java.io.IOException;
import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.net.URI;
import java.net.URLDecoder;
import java.nio.charset.StandardCharsets;
import java.security.SecureRandom;
import java.util.ArrayList;
import java.util.Base64;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Function;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Small web server on the JDK's HttpServer: routing, form parsing and cookie sessions.
 * The pages themselves live in Site. Listens on localhost only and handles one request at a time,
 * which is what the single shared SQLite connection needs.
 */
public final class WebServer {

    /** One request. "user" is the signed-in account or null. */
    record Req(String method, String path, String url, Map<String, List<String>> params,
               List<String> vars, Guest user, String sid) {
        String raw(String key) { List<String> v = params.get(key); return v == null || v.isEmpty() ? "" : v.get(0); }
        String get(String key) { return raw(key).trim(); }
        String need(String key) {
            String v = get(key);
            if (v.isEmpty()) throw new IllegalArgumentException("Field '" + key + "' is required");
            return v;
        }
        List<String> all(String key) { return params.getOrDefault(key, List.of()); }
        long id(int index) { return Long.parseLong(vars.get(index)); }
        Req with(List<String> pathVars) { return new Req(method, path, url, params, pathVars, user, sid); }
    }

    record Res(int status, String type, byte[] body, String location, String cookie) {
        static Res html(int status, String html) { return of(status, "text/html; charset=utf-8", html.getBytes(StandardCharsets.UTF_8)); }
        static Res css(byte[] bytes) { return of(200, "text/css; charset=utf-8", bytes); }
        static Res jpeg(byte[] bytes) { return of(200, "image/jpeg", bytes); }
        /** Post/Redirect/Get: after a form submit the browser is sent to a normal page. */
        static Res redirect(String url) { return new Res(303, "text/plain", new byte[0], url, null); }
        private static Res of(int status, String type, byte[] body) { return new Res(status, type, body, null, null); }
        Res withCookie(String cookie) { return new Res(status, type, body, location, cookie); }
    }

    private record Route(String method, Pattern pattern, Function<Req, Res> handler) { }

    private static final SecureRandom RANDOM = new SecureRandom();

    private final HttpServer server;
    private final GuestService users;
    private final Site site;
    private final List<Route> routes = new ArrayList<>();
    private final Map<String, Long> sessions = new ConcurrentHashMap<>();

    public WebServer(int port, GuestService users, RoomService rooms, BookingService bookings,
                     NotificationFeed feed, FeatureRepository features) throws IOException {
        this.users = users;
        this.server = HttpServer.create(new InetSocketAddress(InetAddress.getLoopbackAddress(), port), 0);
        server.createContext("/", this::handle);
        this.site = new Site(this, users, rooms, bookings, feed, features);
    }

    public void start() { server.start(); }

    public void stop() { server.stop(0); }

    /** Actual port (useful when started with port 0 in tests). */
    public int getPort() { return server.getAddress().getPort(); }

    void get(String pathPattern, Function<Req, Res> handler) { routes.add(new Route("GET", Pattern.compile(pathPattern), handler)); }

    void post(String pathPattern, Function<Req, Res> handler) { routes.add(new Route("POST", Pattern.compile(pathPattern), handler)); }

    /** Signs a user in; returns the Set-Cookie value. */
    String startSession(long userId) {
        byte[] bytes = new byte[24];
        RANDOM.nextBytes(bytes);
        String sid = Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
        sessions.put(sid, userId);
        return "sid=" + sid + "; Path=/; HttpOnly; SameSite=Lax";
    }

    /** Signs a user out; returns the Set-Cookie value that deletes the cookie. */
    String endSession(String sid) {
        if (sid != null) sessions.remove(sid);
        return "sid=; Path=/; Max-Age=0";
    }

    private void handle(HttpExchange ex) throws IOException {
        try (ex) {
            URI uri = ex.getRequestURI();
            Map<String, List<String>> params = new HashMap<>(parse(uri.getRawQuery()));
            if (ex.getRequestMethod().equals("POST")) {
                params.putAll(parse(new String(ex.getRequestBody().readAllBytes(), StandardCharsets.UTF_8)));
            }
            String sid = sessionId(ex.getRequestHeaders().getFirst("Cookie"));
            Long userId = sid == null ? null : sessions.get(sid);
            Guest user = userId == null ? null : users.find(userId).orElse(null);
            String url = uri.getRawPath() + (uri.getRawQuery() == null ? "" : "?" + uri.getRawQuery());
            Req req = new Req(ex.getRequestMethod(), uri.getPath(), url, params, List.of(), user, sid);

            Res res = null;
            try {
                for (Route route : routes) {
                    Matcher m = route.pattern().matcher(req.path());
                    if (route.method().equals(req.method()) && m.matches()) {
                        List<String> vars = new ArrayList<>();
                        for (int i = 1; i <= m.groupCount(); i++) vars.add(m.group(i));
                        res = route.handler().apply(req.with(vars));
                        break;
                    }
                }
                if (res == null) res = site.error(req, 404, "We could not find that page.");
            } catch (RuntimeException e) {
                res = site.error(req, 500, String.valueOf(e.getMessage()));
            }
            send(ex, res);
        }
    }

    private static void send(HttpExchange ex, Res res) throws IOException {
        ex.getResponseHeaders().set("Content-Type", res.type());
        ex.getResponseHeaders().set("X-Content-Type-Options", "nosniff");
        if (res.location() != null) ex.getResponseHeaders().set("Location", res.location());
        if (res.cookie() != null) ex.getResponseHeaders().add("Set-Cookie", res.cookie());
        if (res.body().length == 0) {
            ex.sendResponseHeaders(res.status(), -1);
        } else {
            ex.sendResponseHeaders(res.status(), res.body().length);
            ex.getResponseBody().write(res.body());
        }
    }

    private static String sessionId(String cookieHeader) {
        if (cookieHeader == null) return null;
        for (String part : cookieHeader.split(";")) {
            if (part.trim().startsWith("sid=")) return part.trim().substring(4);
        }
        return null;
    }

    /** Parses "a=1&b=x%20y" (query string or form body) into a multi-valued map. */
    private static Map<String, List<String>> parse(String raw) {
        Map<String, List<String>> result = new HashMap<>();
        if (raw == null || raw.isEmpty()) return result;
        for (String pair : raw.split("&")) {
            int eq = pair.indexOf('=');
            String key = URLDecoder.decode(eq < 0 ? pair : pair.substring(0, eq), StandardCharsets.UTF_8);
            String value = eq < 0 ? "" : URLDecoder.decode(pair.substring(eq + 1), StandardCharsets.UTF_8);
            result.computeIfAbsent(key, k -> new ArrayList<>()).add(value);
        }
        return result;
    }
}
