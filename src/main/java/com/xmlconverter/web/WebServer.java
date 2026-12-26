package com.xmlconverter.web;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpServer;
import com.xmlconverter.ConversionException;
import com.xmlconverter.converter.FormatConverter;
import com.xmlconverter.validator.XmlValidationException;
import com.xmlconverter.validator.XsdValidator;

import java.io.IOException;
import java.io.InputStream;
import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Map;

/** Tiny local web server: serves the UI and POST /api/convert (JDK HttpServer, no extra deps). */
public final class WebServer {

    private static final ObjectMapper MAPPER = new ObjectMapper();
    private static final int MAX_BODY = 5 * 1024 * 1024;

    private WebServer() {}

    public static void start(int port) throws IOException {
        HttpServer server = HttpServer.create(new InetSocketAddress(InetAddress.getLoopbackAddress(), port), 0);
        server.createContext("/", WebServer::page);
        server.createContext("/api/convert", WebServer::convert);
        server.start();
        System.out.println("Web UI ready: http://localhost:" + port + "  (Ctrl+C to stop)");
    }

    private static void page(HttpExchange ex) throws IOException {
        if (!ex.getRequestURI().getPath().equals("/")) {
            send(ex, 404, "text/plain; charset=utf-8", "Not found");
            return;
        }
        try (InputStream in = WebServer.class.getResourceAsStream("/web/index.html")) {
            send(ex, 200, "text/html; charset=utf-8", new String(in.readAllBytes(), StandardCharsets.UTF_8));
        }
    }

    private static void convert(HttpExchange ex) throws IOException {
        if (!ex.getRequestMethod().equals("POST")) {
            send(ex, 405, "application/json", json(Map.of("ok", false, "errors", List.of("POST only"))));
            return;
        }
        try {
            byte[] body = ex.getRequestBody().readNBytes(MAX_BODY + 1);
            if (body.length > MAX_BODY) throw new ConversionException("Input too large (max 5 MB)");
            JsonNode req = MAPPER.readTree(body);
            String from = req.path("from").asText(), to = req.path("to").asText();
            String input = req.path("input").asText(), xsd = req.path("xsd").asText("");

            FormatConverter conv = new FormatConverter(xsd.isBlank() ? null : XsdValidator.fromString(xsd));
            String out = switch (from + ">" + to) {
                case "xml>json" -> conv.xmlToJson(input);
                case "xml>yaml" -> conv.xmlToYaml(input);
                case "json>xml" -> conv.jsonToXml(input);
                case "yaml>xml" -> conv.yamlToXml(input);
                default -> throw new ConversionException("Unsupported conversion " + from + " -> " + to);
            };
            send(ex, 200, "application/json", json(Map.of("ok", true, "output", out)));
        } catch (XmlValidationException e) {
            send(ex, 200, "application/json", json(Map.of("ok", false, "errors", e.getErrors())));
        } catch (ConversionException e) {
            send(ex, 200, "application/json", json(Map.of("ok", false, "errors", List.of(e.getMessage()))));
        } catch (Exception e) {
            send(ex, 400, "application/json", json(Map.of("ok", false, "errors", List.of("Bad request: " + e.getMessage()))));
        }
    }

    private static String json(Object o) throws IOException { return MAPPER.writeValueAsString(o); }

    private static void send(HttpExchange ex, int code, String type, String body) throws IOException {
        byte[] b = body.getBytes(StandardCharsets.UTF_8);
        ex.getResponseHeaders().set("Content-Type", type);
        ex.sendResponseHeaders(code, b.length);
        try (var os = ex.getResponseBody()) { os.write(b); }
    }
}
