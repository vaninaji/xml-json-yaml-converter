package com.xmlconverter.cli;

import com.xmlconverter.ConversionException;
import com.xmlconverter.converter.FormatConverter;
import com.xmlconverter.validator.XsdValidator;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;

/** Usage: java -jar converter.jar --in file.xml --out file.json [--xsd schema.xsd] */
public class Main {

    public static void main(String[] args) throws IOException {
        if (args.length > 0 && args[0].equals("--serve")) {
            int port = args.length > 1 ? Integer.parseInt(args[1]) : 8080;
            com.xmlconverter.web.WebServer.start(port);
            return;
        }
        System.exit(run(args));
    }

    static int run(String[] args) {
        String in = null, out = null, xsd = null;
        for (int i = 0; i < args.length; i++) {
            switch (args[i]) {
                case "--in" -> in = next(args, ++i);
                case "--out" -> out = next(args, ++i);
                case "--xsd" -> xsd = next(args, ++i);
                case "-h", "--help" -> { usage(); return 0; }
                default -> { System.err.println("Unknown option: " + args[i]); usage(); return 2; }
            }
        }
        if (in == null || out == null) { usage(); return 2; }

        try {
            FormatConverter conv = new FormatConverter(xsd == null ? null : new XsdValidator(Path.of(xsd)));
            String src = Files.readString(Path.of(in), StandardCharsets.UTF_8);
            String from = ext(in), to = ext(out);
            String result = switch (from + ">" + to) {
                case "xml>json" -> conv.xmlToJson(src);
                case "xml>yaml" -> conv.xmlToYaml(src);
                case "json>xml" -> conv.jsonToXml(src);
                case "yaml>xml" -> conv.yamlToXml(src);
                default -> throw new ConversionException(
                        "Unsupported conversion " + from + " -> " + to
                        + " (supported: xml<->json, xml<->yaml)");
            };
            Files.writeString(Path.of(out), result, StandardCharsets.UTF_8);
            System.out.println("OK: " + in + " -> " + out + (xsd != null ? " (XSD validated)" : ""));
            return 0;
        } catch (ConversionException e) {
            System.err.println("ERROR: " + e.getMessage());
            return 1;
        } catch (IOException e) {
            System.err.println("I/O ERROR: " + e.getMessage());
            return 1;
        }
    }

    private static String next(String[] a, int i) {
        if (i >= a.length) throw new ConversionException("Missing value after " + a[i - 1]);
        return a[i];
    }

    private static String ext(String file) {
        int dot = file.lastIndexOf('.');
        String e = dot < 0 ? "" : file.substring(dot + 1).toLowerCase();
        return e.equals("yml") ? "yaml" : e;
    }

    private static void usage() {
        System.out.println("""
                Usage: java -jar converter.jar --in <file> --out <file> [--xsd <schema.xsd>]
                  Direction is deduced from file extensions:
                  xml->json, json->xml, xml->yaml (or yml), yaml->xml
                  --xsd  validate XML input (and generated XML) against the schema
                Web UI: java -jar converter.jar --serve [port]   (default 8080)""");
    }
}
