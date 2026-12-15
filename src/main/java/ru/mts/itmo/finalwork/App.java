package ru.mts.itmo.finalwork;

import com.fasterxml.jackson.databind.*;
import com.sun.net.httpserver.*;
import java.io.*;
import java.net.*;
import java.util.*;
import java.util.concurrent.*;

public final class App implements AutoCloseable {
    public static final ObjectMapper JSON = new ObjectMapper()
            .enable(DeserializationFeature.FAIL_ON_TRAILING_TOKENS)
            .disable(DeserializationFeature.ACCEPT_FLOAT_AS_INT)
            .disable(MapperFeature.ALLOW_COERCION_OF_SCALARS);

    public record CreateOrder(String title, Integer quantity) { }

    private final HttpServer server;
    private final ThreadPoolExecutor executor;
    private final Database database;
    private final OrderService service;

    public App(int port, String dbUrl) throws Exception {
        database = new Database(dbUrl);
        service = new OrderService(database);

        try {
            server = HttpServer.create(new InetSocketAddress("127.0.0.1", port), 64);
        } catch (Exception ex) {
            database.close();
            throw ex;
        }

        executor = new ThreadPoolExecutor(
                4, 4, 0, TimeUnit.MILLISECONDS,
                new ArrayBlockingQueue<>(64),
                new ThreadPoolExecutor.CallerRunsPolicy()
        );
        server.setExecutor(executor);
        server.createContext("/", this::handle);
        server.start();
    }

    public String baseUrl() {
        return "http://127.0.0.1:" + server.getAddress().getPort();
    }

    public Database database() {
        return database;
    }

    private void handle(HttpExchange exchange) throws IOException {
        try {
            String path = exchange.getRequestURI().getPath();
            String method = exchange.getRequestMethod();

            if (path.equals("/") && method.equals("GET")) {
                try (InputStream input = App.class.getResourceAsStream("/index.html")) {
                    if (input == null) throw new IllegalStateException("Missing UI resource");
                    byte[] data = input.readAllBytes();
                    exchange.getResponseHeaders().set("Content-Type", "text/html; charset=utf-8");
                    exchange.sendResponseHeaders(200, data.length);
                    exchange.getResponseBody().write(data);
                }
                return;
            }

            if (path.equals("/api/health") && method.equals("GET")) {
                send(exchange, 200, Map.of("status", "UP", "version", "1.0.0"));
                return;
            }

            if (!(path.equals("/api/orders") || path.startsWith("/api/orders/"))) {
                throw new OrderService.Problem(404, "NOT_FOUND", "Маршрут не найден");
            }

            String owner = user(exchange);

            if (path.equals("/api/orders")) {
                if (method.equals("GET")) {
                    send(exchange, 200, database.list(owner));
                    return;
                }

                if (method.equals("POST")) {
                    byte[] data = exchange.getRequestBody().readNBytes(16385);
                    if (data.length > 16384) {
                        throw new OrderService.Problem(413, "TOO_LARGE", "Слишком большой запрос");
                    }

                    CreateOrder request;
                    try {
                        JsonNode body = JSON.readTree(data);
                        if (body == null || !body.isObject() || !body.path("title").isTextual()
                                || !body.path("quantity").isIntegralNumber()
                                || !body.path("quantity").canConvertToInt()) {
                            throw new IllegalArgumentException("Неверные типы полей");
                        }
                        request = JSON.treeToValue(body, CreateOrder.class);
                    } catch (Exception ex) {
                        throw new IllegalArgumentException("Ожидается JSON: title — строка, quantity — целое число");
                    }

                    if (request == null) throw new IllegalArgumentException("Тело запроса обязательно");
                    send(exchange, 201, service.create(owner, request.title(), request.quantity()));
                    return;
                }

                throw new OrderService.Problem(405, "METHOD_NOT_ALLOWED", "Метод не поддерживается");
            }

            String[] parts = path.split("/");
            if (parts.length == 4 && method.equals("GET")) {
                send(exchange, 200, service.read(owner, parts[3]));
                return;
            }
            if (parts.length == 5 && parts[4].equals("cancel") && method.equals("POST")) {
                send(exchange, 200, service.cancel(owner, parts[3]));
                return;
            }

            throw new OrderService.Problem(404, "NOT_FOUND", "Маршрут не найден");
        } catch (OrderService.Problem ex) {
            send(exchange, ex.status, Map.of("code", ex.code, "message", ex.getMessage()));
        } catch (IllegalArgumentException ex) {
            send(exchange, 400, Map.of("code", "VALIDATION", "message", ex.getMessage()));
        } catch (Exception ex) {
            send(exchange, 500, Map.of("code", "INTERNAL", "message", "Внутренняя ошибка"));
        } finally {
            exchange.close();
        }
    }

    private String user(HttpExchange exchange) {
        String header = exchange.getRequestHeaders().getFirst("Authorization");
        if ("Bearer student-alice".equals(header)) return "alice";
        if ("Bearer student-bob".equals(header)) return "bob";
        throw new OrderService.Problem(401, "UNAUTHORIZED", "Выберите учебного пользователя");
    }

    private void send(HttpExchange exchange, int status, Object payload) throws IOException {
        byte[] bytes = JSON.writeValueAsBytes(payload);
        exchange.getResponseHeaders().set("Content-Type", "application/json; charset=utf-8");
        exchange.sendResponseHeaders(status, bytes.length);
        exchange.getResponseBody().write(bytes);
    }

    @Override
    public void close() throws Exception {
        server.stop(0);
        executor.shutdownNow();
        executor.awaitTermination(3, TimeUnit.SECONDS);
        database.close();
    }

    public static void main(String[] args) throws Exception {
        App app = new App(Integer.getInteger("app.port", 8080), "jdbc:h2:mem:workshop");
        Runtime.getRuntime().addShutdownHook(new Thread(() -> {
            try {
                app.close();
            } catch (Exception ignored) {
            }
        }));
        System.out.println("Учебное приложение: " + app.baseUrl() + " — данные сбрасываются после остановки.");
        new CountDownLatch(1).await();
    }
}
