package com.trackit.bankaccountservice.connection;

import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpServer;

import java.io.IOException;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.KeyPair;
import java.security.KeyPairGenerator;
import java.security.NoSuchAlgorithmException;
import java.util.ArrayList;
import java.util.Base64;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/** Stands in for api.enablebanking.com: answers what a test put in, and remembers what was asked. */
class FakeEnableBanking implements AutoCloseable {

    record Request(String method, String path, String query, String authorization, String body) {
    }

    final KeyPair keys;
    final Path keyFile;
    final List<Request> requests = new ArrayList<>();
    /** Answers by "METHOD path", or "METHOD path?query" for one query */
    final Map<String, Answer> answers = new HashMap<>();
    private final HttpServer server;

    record Answer(int status, String body) {
    }

    FakeEnableBanking() throws IOException, NoSuchAlgorithmException {
        KeyPairGenerator generator = KeyPairGenerator.getInstance("RSA");
        generator.initialize(2048);
        keys = generator.generateKeyPair();
        keyFile = Files.createTempFile("enable-banking", ".pem");
        Files.writeString(keyFile, "-----BEGIN PRIVATE KEY-----\n"
                + Base64.getMimeEncoder().encodeToString(keys.getPrivate().getEncoded())
                + "\n-----END PRIVATE KEY-----\n");
        server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        server.createContext("/", this::handle);
        server.start();
    }

    String url() {
        return "http://127.0.0.1:" + server.getAddress().getPort();
    }

    void answer(String request, String body) {
        answers.put(request, new Answer(200, body));
    }

    void refuse(String request, int status, String body) {
        answers.put(request, new Answer(status, body));
    }

    private void handle(HttpExchange exchange) throws IOException {
        String path = exchange.getRequestURI().getPath();
        String query = exchange.getRequestURI().getRawQuery();
        String body = new String(exchange.getRequestBody().readAllBytes(), StandardCharsets.UTF_8);
        String method = exchange.getRequestMethod();
        requests.add(new Request(method, path, query, exchange.getRequestHeaders().getFirst("Authorization"), body));
        Answer answer = answers.getOrDefault(method + " " + path + "?" + query, answers.get(method + " " + path));
        if (answer == null) answer = new Answer(404, "{\"message\":\"Not found\",\"error\":\"NOT_FOUND\"}");
        byte[] bytes = answer.body().getBytes(StandardCharsets.UTF_8);
        exchange.getResponseHeaders().add("Content-Type", "application/json");
        exchange.sendResponseHeaders(answer.status(), bytes.length == 0 ? -1 : bytes.length);
        if (bytes.length > 0) exchange.getResponseBody().write(bytes);
        exchange.close();
    }

    @Override
    public void close() throws IOException {
        server.stop(0);
        Files.deleteIfExists(keyFile);
    }
}
