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

/**
 * Local web server (JDK HttpServer, no extra dependencies).
 * <pre>
 *  GET  /               web UI
 *  GET  /api/health     {"status":"ok"}
 *  POST /api/convert    {from,to,input,xsd?}  -> 200 {ok:true,output} | 400 {ok:false,errors}
 *  POST /api/validate   {input,xsd}           -> 200 {valid,errors}   | 400 {ok:false,errors}
 * </pre>
 * Status codes: 400 invalid input / bad request, 404 unknown path,
 * 405 wrong method, 413 body larger than 5 MB.
 */
public final class WebServer {

    private static final ObjectMapper MAPPER = new ObjectMapper();
    private static final int MAX_BODY = 5 * 1024 * 1024;
    private static final String JSON = "application/json; charset=utf-8";

    private WebServer() {}

    /** Starts the server on localhost. Use port 0 for a free port (tests). */
    public static HttpServer start(int port) throws IOException {
        HttpServer server = HttpServer.create(new InetSocketAddress(InetAddress.getLoopbackAddress(), port), 0);
        server.createContext("/", WebServer::page);
        server.createContext("/api/health", WebServer::health);
        server.createContext("/api/convert", WebServer::convert);
        server.createContext("/api/validate", WebServer::validate);
        server.start();
        System.out.println("Web UI ready: http://localhost:" + server.getAddress().getPort() + "  (Ctrl+C to stop)");
        return server;
    }

    // ---------- handlers ----------
    private static void page(HttpExchange ex) throws IOException {
        if (!ex.getRequestURI().getPath().equals("/")) {
            error(ex, 404, "Not found");
            return;
        }
        if (!ex.getRequestMethod().equals("GET")) {
            error(ex, 405, "Method not allowed");
            return;
        }
        try (InputStream in = WebServer.class.getResourceAsStream("/web/index.html")) {
            send(ex, 200, "text/html; charset=utf-8", new String(in.readAllBytes(), StandardCharsets.UTF_8));
        }
    }

    private static void health(HttpExchange ex) throws IOException {
        if (!ex.getRequestMethod().equals("GET")) {
            error(ex, 405, "Method not allowed");
            return;
        }
        send(ex, 200, JSON, json(Map.of("status", "ok")));
    }

    private static void convert(HttpExchange ex) throws IOException {
        JsonNode req = readRequest(ex);
        if (req == null) return;
        String from = req.path("from").asText(), to = req.path("to").asText();
        String input = req.path("input").asText(""), xsd = req.path("xsd").asText("");
        if (input.isBlank()) {
            error(ex, 400, "Field 'input' is required");
            return;
        }
        try {
            FormatConverter conv = new FormatConverter(xsd.isBlank() ? null : XsdValidator.fromString(xsd));
            String out = switch (from + ">" + to) {
                case "xml>json" -> conv.xmlToJson(input);
                case "xml>yaml" -> conv.xmlToYaml(input);
                case "json>xml" -> conv.jsonToXml(input);
                case "yaml>xml" -> conv.yamlToXml(input);
                default -> throw new ConversionException(
                        "Unsupported conversion '" + from + "' -> '" + to + "'");
            };
            send(ex, 200, JSON, json(Map.of("ok", true, "output", out)));
        } catch (XmlValidationException e) {
            errors(ex, 400, e.getErrors());
        } catch (ConversionException e) {
            error(ex, 400, e.getMessage());
        }
    }

    private static void validate(HttpExchange ex) throws IOException {
        JsonNode req = readRequest(ex);
        if (req == null) return;
        String input = req.path("input").asText(""), xsd = req.path("xsd").asText("");
        if (input.isBlank() || xsd.isBlank()) {
            error(ex, 400, "Fields 'input' and 'xsd' are required");
            return;
        }
        try {
            XsdValidator.fromString(xsd).validate(input);
            send(ex, 200, JSON, json(Map.of("valid", true, "errors", List.of())));
        } catch (XmlValidationException e) {
            send(ex, 200, JSON, json(Map.of("valid", false, "errors", e.getErrors())));
        } catch (ConversionException e) {   // the XSD itself is invalid
            error(ex, 400, e.getMessage());
        }
    }

    // ---------- helpers ----------
    /** Checks method and size, parses the JSON body. Sends the error and returns null on failure. */
    private static JsonNode readRequest(HttpExchange ex) throws IOException {
        if (!ex.getRequestMethod().equals("POST")) {
            error(ex, 405, "Use POST");
            return null;
        }
        byte[] body = ex.getRequestBody().readNBytes(MAX_BODY + 1);
        if (body.length > MAX_BODY) {
            error(ex, 413, "Request body too large (max 5 MB)");
            return null;
        }
        try {
            JsonNode node = MAPPER.readTree(body);
            if (node == null || !node.isObject()) throw new IOException("not an object");
            return node;
        } catch (IOException e) {
            error(ex, 400, "Request body must be a JSON object");
            return null;
        }
    }

    private static void error(HttpExchange ex, int code, String message) throws IOException {
        errors(ex, code, List.of(message));
    }

    private static void errors(HttpExchange ex, int code, List<String> messages) throws IOException {
        send(ex, code, JSON, json(Map.of("ok", false, "errors", messages)));
    }

    private static String json(Object o) throws IOException { return MAPPER.writeValueAsString(o); }

    private static void send(HttpExchange ex, int code, String type, String body) throws IOException {
        byte[] b = body.getBytes(StandardCharsets.UTF_8);
        ex.getResponseHeaders().set("Content-Type", type);
        ex.sendResponseHeaders(code, b.length);
        try (var os = ex.getResponseBody()) { os.write(b); }
    }
}