import com.sun.net.httpserver.*;
import java.io.*;
import java.net.*;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;

class SeatException extends Exception {
    SeatException(String message) { super(message); }
}

abstract class Movie {
    private final String title;
    private final boolean[] booked = new boolean[80]; // 8 rows x 10 seats

    Movie(String title) { this.title = title; }
    abstract int price();
    String getTitle() { return title; }

    synchronized void book(int seat) throws SeatException {
        if (seat < 1 || seat > booked.length)
            throw new SeatException("Invalid seat selection.");
        if (booked[seat - 1])
            throw new SeatException("That seat is already booked.");
        booked[seat - 1] = true;
    }

    synchronized void cancel(int seat) {
        if (seat >= 1 && seat <= booked.length) booked[seat - 1] = false;
    }

    synchronized String seatsJson() {
        StringJoiner result = new StringJoiner(",", "[", "]");
        for (boolean value : booked) result.add(Boolean.toString(value));
        return result.toString();
    }
}

class RegularMovie extends Movie {
    RegularMovie(String title) { super(title); }
    @Override int price() { return 200; }
}

class ImaxMovie extends Movie {
    ImaxMovie(String title) { super(title); }
    @Override int price() { return 450; }
}

class Ticket {
    final String name;
    final Movie movie;
    final int seat;
    Ticket(String name, Movie movie, int seat) {
        this.name = name; this.movie = movie; this.seat = seat;
    }
}

public class MovieServer {
    private static final int PORT = 8082;
    private static final int ROWS = 8;
    private static final int COLS = 10;

    private static final Movie[] movies = {
        new RegularMovie("Movie 1"),
        new ImaxMovie("Movie 2")
    };
    private static final Deque<Ticket> tickets = new ArrayDeque<>();
    private static final Map<String, String> sessions = new ConcurrentHashMap<>();
    // Demo accounts are stored in memory and reset when the server restarts.
    private static final Map<String, String> users = new ConcurrentHashMap<>();

    private static void initializeUsers() {
        users.put("admin", "movie123");
    }

    public static void main(String[] args) throws IOException {
        initializeUsers();
        HttpServer server = HttpServer.create(new InetSocketAddress("localhost", PORT), 0);
        server.createContext("/", MovieServer::handle);
        server.start();
        System.out.println("Movie Ticket Booking server started.");
        System.out.println("Open http://localhost:" + PORT);
        System.out.println("Demo login: admin / movie123");
        System.out.println("Keep this terminal open while using the website.");
    }

    private static void handle(HttpExchange ex) throws IOException {
        String path = ex.getRequestURI().getPath();
        String method = ex.getRequestMethod();
        try {
            if (path.equals("/") && method.equalsIgnoreCase("GET")) {
                sendFile(ex, "login.html");
            } else if (path.equals("/signup") && method.equalsIgnoreCase("GET")) {
                sendFile(ex, "signup.html");
            } else if (path.equals("/signup") && method.equalsIgnoreCase("POST")) {
                signup(ex);
            } else if (path.equals("/login") && method.equalsIgnoreCase("POST")) {
                login(ex);
            } else if (path.equals("/logout") && method.equalsIgnoreCase("POST")) {
                logout(ex);
            } else if (path.equals("/home") && method.equalsIgnoreCase("GET")) {
                if (!authenticated(ex)) { redirect(ex, "/"); return; }
                sendFile(ex, "index.html");
            } else if (path.startsWith("/api/")) {
                if (!authenticated(ex)) {
                    json(ex, 401, "{\"error\":\"Please log in first.\"}");
                    return;
                }
                api(ex, path, method);
            } else {
                sendText(ex, 404, "Not found");
            }
        } catch (SeatException e) {
            json(ex, 400, "{\"error\":" + quote(e.getMessage()) + "}");
        } catch (NumberFormatException e) {
            json(ex, 400, "{\"error\":\"Please select a movie and a seat.\"}");
        } catch (Exception e) {
            e.printStackTrace();
            json(ex, 500, "{\"error\":\"Server error. Check the terminal.\"}");
        } finally {
            ex.close();
        }
    }

    private static void login(HttpExchange ex) throws IOException {
        Map<String, String> f = form(ex);
        String username = f.getOrDefault("username", "").trim();
        String password = f.getOrDefault("password", "");
        if (users.containsKey(username) && users.get(username).equals(password)) {
            String token = UUID.randomUUID().toString();
            sessions.put(token, username);
            ex.getResponseHeaders().add("Set-Cookie",
                "MOVIE_SESSION=" + token + "; Path=/; HttpOnly; SameSite=Strict");
            redirect(ex, "/home");
        } else {
            sendText(ex, 401, "Invalid username or password. Go back and try again.");
        }
    }

    private static void signup(HttpExchange ex) throws IOException {
        Map<String, String> f = form(ex);
        String username = f.getOrDefault("username", "").trim();
        String password = f.getOrDefault("password", "");
        String confirm = f.getOrDefault("confirmPassword", "");

        if (!username.matches("[A-Za-z0-9_]{3,20}")) {
            sendText(ex, 400, "Username must be 3-20 characters and use only letters, numbers, or underscores.");
            return;
        }
        if (password.length() < 6) {
            sendText(ex, 400, "Password must contain at least 6 characters.");
            return;
        }
        if (!password.equals(confirm)) {
            sendText(ex, 400, "Passwords do not match. Please go back and try again.");
            return;
        }
        if (users.putIfAbsent(username, password) != null) {
            sendText(ex, 409, "That username is already taken. Please choose another.");
            return;
        }

        String token = UUID.randomUUID().toString();
        sessions.put(token, username);
        ex.getResponseHeaders().add("Set-Cookie",
            "MOVIE_SESSION=" + token + "; Path=/; HttpOnly; SameSite=Strict");
        redirect(ex, "/home");
    }

    private static void logout(HttpExchange ex) throws IOException {
        String token = sessionToken(ex);
        if (token != null) sessions.remove(token);
        ex.getResponseHeaders().add("Set-Cookie",
            "MOVIE_SESSION=; Path=/; Max-Age=0; HttpOnly; SameSite=Strict");
        redirect(ex, "/");
    }

    private static boolean authenticated(HttpExchange ex) {
        String token = sessionToken(ex);
        return token != null && sessions.containsKey(token);
    }

    private static String sessionToken(HttpExchange ex) {
        List<String> cookies = ex.getRequestHeaders().get("Cookie");
        if (cookies == null) return null;
        for (String header : cookies) {
            for (String item : header.split(";")) {
                String[] pair = item.trim().split("=", 2);
                if (pair.length == 2 && pair[0].equals("MOVIE_SESSION")) return pair[1];
            }
        }
        return null;
    }

    private static void api(HttpExchange ex, String path, String method) throws IOException, SeatException {
        if (path.equals("/api/state") && method.equalsIgnoreCase("GET")) {
            json(ex, 200, state());
        } else if (path.equals("/api/book") && method.equalsIgnoreCase("POST")) {
            Map<String, String> f = form(ex);
            int movieIndex = Integer.parseInt(f.getOrDefault("movie", ""));
            int seat = Integer.parseInt(f.getOrDefault("seat", ""));
            String name = f.getOrDefault("name", "").trim();
            if (name.isEmpty()) throw new SeatException("Enter your name.");
            if (movieIndex < 0 || movieIndex >= movies.length) throw new SeatException("Invalid movie.");
            synchronized (tickets) {
                Movie selected = movies[movieIndex];
                selected.book(seat);
                tickets.push(new Ticket(name, selected, seat));
            }
            json(ex, 200, state());
        } else if (path.equals("/api/cancel") && method.equalsIgnoreCase("POST")) {
            synchronized (tickets) {
                if (tickets.isEmpty()) throw new SeatException("There is no booking to cancel.");
                Ticket ticket = tickets.pop();
                ticket.movie.cancel(ticket.seat);
            }
            json(ex, 200, state());
        } else {
            json(ex, 404, "{\"error\":\"API endpoint not found.\"}");
        }
    }

    private static Map<String, String> form(HttpExchange ex) throws IOException {
        Map<String, String> map = new HashMap<>();
        String body = new String(ex.getRequestBody().readAllBytes(), StandardCharsets.UTF_8);
        for (String pair : body.split("&")) {
            String[] kv = pair.split("=", 2);
            if (kv.length == 2) {
                map.put(URLDecoder.decode(kv[0], StandardCharsets.UTF_8),
                        URLDecoder.decode(kv[1], StandardCharsets.UTF_8));
            }
        }
        return map;
    }

    private static String state() {
        StringBuilder m = new StringBuilder("[");
        for (int i = 0; i < movies.length; i++) {
            if (i > 0) m.append(",");
            Movie x = movies[i];
            m.append("{\"title\":").append(quote(x.getTitle()))
             .append(",\"price\":").append(x.price())
             .append(",\"seats\":").append(x.seatsJson()).append("}");
        }
        StringBuilder t = new StringBuilder("[");
        synchronized (tickets) {
            int i = 0;
            for (Ticket x : tickets) {
                if (i++ > 0) t.append(",");
                t.append("{\"name\":").append(quote(x.name))
                 .append(",\"movie\":").append(quote(x.movie.getTitle()))
                 .append(",\"seat\":").append(x.seat)
                 .append(",\"price\":").append(x.movie.price()).append("}");
            }
        }
        return "{\"movies\":" + m + "],\"tickets\":" + t + "]}";
    }

    private static String quote(String s) {
        StringBuilder b = new StringBuilder("\"");
        for (char c : s.toCharArray()) {
            if (c == '"' || c == '\\') b.append('\\').append(c);
            else if (c < 32) b.append(' ');
            else b.append(c);
        }
        return b.append('"').toString();
    }

    private static void sendFile(HttpExchange ex, String filename) throws IOException {
        Path path = Path.of(filename);
        if (!Files.exists(path)) {
            sendText(ex, 500, filename + " was not found. Keep it beside MovieServer.java.");
            return;
        }
        send(ex, 200, "text/html", Files.readAllBytes(path));
    }

    private static void redirect(HttpExchange ex, String location) throws IOException {
        ex.getResponseHeaders().set("Location", location);
        ex.sendResponseHeaders(303, -1);
    }

    private static void json(HttpExchange ex, int code, String body) throws IOException {
        send(ex, code, "application/json", body.getBytes(StandardCharsets.UTF_8));
    }

    private static void sendText(HttpExchange ex, int code, String body) throws IOException {
        send(ex, code, "text/plain", body.getBytes(StandardCharsets.UTF_8));
    }

    private static void send(HttpExchange ex, int code, String type, byte[] body) throws IOException {
        ex.getResponseHeaders().set("Content-Type", type + "; charset=utf-8");
        ex.sendResponseHeaders(code, body.length);
        try (OutputStream out = ex.getResponseBody()) { out.write(body); }
    }
}
