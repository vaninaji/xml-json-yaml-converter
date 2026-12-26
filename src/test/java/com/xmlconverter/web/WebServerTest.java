package com.xmlconverter.web;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.sun.net.httpserver.HttpServer;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

class WebServerTest {

    static final ObjectMapper M = new ObjectMapper();
    static final HttpClient HTTP = HttpClient.newHttpClient();
    static HttpServer server;
    static String base, xml, xsd;

    @BeforeAll
    static void up() throws Exception {
        server = WebServer.start(0);
        base = "http://localhost:" + server.getAddress().getPort();
        xml = Files.readString(Path.of("samples/books.xml"));
        xsd = Files.readString(Path.of("samples/books.xsd"));
    }

    @AfterAll
    static void down() { server.stop(0); }

    private record Res(int status, JsonNode body) {}

    private static Res post(String path, Object body) throws Exception {
        return post(path, M.writeValueAsString(body));
    }

    private static Res post(String path, String raw) throws Exception {
        HttpResponse<String> r = HTTP.send(HttpRequest.newBuilder(URI.create(base + path))
                .header("Content-Type", "application/json")
                .POST(HttpRequest.BodyPublishers.ofString(raw)).build(), HttpResponse.BodyHandlers.ofString());
        return new Res(r.statusCode(), M.readTree(r.body()));
    }

    private static Res get(String path) throws Exception {
        HttpResponse<String> r = HTTP.send(HttpRequest.newBuilder(URI.create(base + path)).GET().build(),
                HttpResponse.BodyHandlers.ofString());
        return new Res(r.statusCode(), r.body().startsWith("{") ? M.readTree(r.body()) : null);
    }

    @Test void health() throws Exception {
        Res r = get("/api/health");
        assertEquals(200, r.status());
        assertEquals("ok", r.body().get("status").asText());
    }

    @Test void convertOk() throws Exception {
        Res r = post("/api/convert", Map.of("from", "xml", "to", "json", "input", xml, "xsd", xsd));
        assertEquals(200, r.status());
        assertTrue(r.body().get("ok").asBoolean());
        assertTrue(r.body().get("output").asText().contains("\"@id\""));
    }

    @Test void convertXsdViolationIs400WithLineColumn() throws Exception {
        Res r = post("/api/convert", Map.of("from", "xml", "to", "yaml", "input", xml.replace("37.50", "abc"), "xsd", xsd));
        assertEquals(400, r.status());
        assertFalse(r.body().get("ok").asBoolean());
        assertTrue(r.body().get("errors").get(0).asText().matches("line \\d+, column \\d+: .*"));
    }

    @Test void convertMalformedInputIs400() throws Exception {
        assertEquals(400, post("/api/convert", Map.of("from", "json", "to", "xml", "input", "{ nope")).status());
    }

    @Test void convertUnsupportedDirectionIs400() throws Exception {
        assertEquals(400, post("/api/convert", Map.of("from", "json", "to", "yaml", "input", "{}")).status());
    }

    @Test void convertMissingInputIs400() throws Exception {
        assertEquals(400, post("/api/convert", Map.of("from", "xml", "to", "json")).status());
    }

    @Test void badRequestBodyIs400() throws Exception {
        assertEquals(400, post("/api/convert", "not json at all").status());
    }

    @Test void validateValid() throws Exception {
        Res r = post("/api/validate", Map.of("input", xml, "xsd", xsd));
        assertEquals(200, r.status());
        assertTrue(r.body().get("valid").asBoolean());
    }

    @Test void validateInvalidReportsErrors() throws Exception {
        Res r = post("/api/validate", Map.of("input", xml.replace("37.50", "abc"), "xsd", xsd));
        assertEquals(200, r.status());
        assertFalse(r.body().get("valid").asBoolean());
        assertTrue(r.body().get("errors").size() > 0);
    }

    @Test void validateMalformedXmlIsReportedNotCrashed() throws Exception {
        Res r = post("/api/validate", Map.of("input", "<a><b></a>", "xsd", xsd));
        assertEquals(200, r.status());
        assertFalse(r.body().get("valid").asBoolean());
    }

    @Test void validateMissingXsdIs400() throws Exception {
        assertEquals(400, post("/api/validate", Map.of("input", xml)).status());
    }

    @Test void validateBrokenXsdIs400() throws Exception {
        assertEquals(400, post("/api/validate", Map.of("input", xml, "xsd", "<not-a-schema/>")).status());
    }

    @Test void wrongMethodIs405() throws Exception {
        assertEquals(405, get("/api/convert").status());
        assertEquals(405, get("/api/validate").status());
    }

    @Test void unknownPathIs404() throws Exception {
        assertEquals(404, get("/nothing-here").status());
    }

    @Test void tooLargeIs413() throws Exception {
        String big = "{\"from\":\"xml\",\"to\":\"json\",\"input\":\"" + "a".repeat(5 * 1024 * 1024 + 10) + "\"}";
        assertEquals(413, post("/api/convert", big).status());
    }
}