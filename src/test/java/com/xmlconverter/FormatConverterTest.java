package com.xmlconverter;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.xmlconverter.converter.FormatConverter;
import com.xmlconverter.validator.XmlValidationException;
import com.xmlconverter.validator.XsdValidator;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import java.nio.file.Files;
import java.nio.file.Path;

import static org.junit.jupiter.api.Assertions.*;

class FormatConverterTest {

    static final Path DIR = Path.of("samples");
    static final ObjectMapper JSON = new ObjectMapper();
    static String xml, jsonText, yamlText;
    static FormatConverter conv;

    @BeforeAll
    static void load() throws Exception {
        xml = Files.readString(DIR.resolve("books.xml"));
        jsonText = Files.readString(DIR.resolve("books.json"));
        yamlText = Files.readString(DIR.resolve("books.yaml"));
        conv = new FormatConverter(new XsdValidator(DIR.resolve("books.xsd")));
    }

    // ---- four directions ----
    @Test void xmlToJson() throws Exception {
        assertEquals(JSON.readTree(jsonText), JSON.readTree(conv.xmlToJson(xml)));
    }

    @Test void jsonToXml() {
        String out = conv.jsonToXml(jsonText);
        assertTrue(out.contains("id=\"b1\""));
        assertTrue(out.contains("<author>Richard Helm</author>"));
    }

    @Test void xmlToYaml() throws Exception {
        String out = conv.xmlToYaml(xml);
        assertEquals(new ObjectMapper(new com.fasterxml.jackson.dataformat.yaml.YAMLFactory()).readTree(yamlText),
                     new ObjectMapper(new com.fasterxml.jackson.dataformat.yaml.YAMLFactory()).readTree(out));
    }

    @Test void yamlToXml() {
        String out = conv.yamlToXml(yamlText);
        assertTrue(out.contains("<price currency=\"USD\">45.00</price>"));
    }

    // ---- round trips ----
    @Test void roundTripJson() throws Exception {
        String back = conv.jsonToXml(conv.xmlToJson(xml));
        assertEquals(JSON.readTree(conv.xmlToJson(xml)), JSON.readTree(conv.xmlToJson(back)));
    }

    @Test void roundTripYaml() {
        String back = conv.yamlToXml(conv.xmlToYaml(xml));
        assertEquals(conv.xmlToYaml(xml), conv.xmlToYaml(back));
    }

    // ---- invalid input ----
    @Test void malformedXml() {
        ConversionException e = assertThrows(ConversionException.class,
                () -> new FormatConverter().xmlToJson("<a><b></a>"));
        assertTrue(e.getMessage().contains("line"));
    }

    @Test void xsdViolationHasLineAndColumn() {
        String bad = xml.replace("37.50", "abc");
        XmlValidationException e = assertThrows(XmlValidationException.class, () -> conv.xmlToJson(bad));
        assertTrue(e.getErrors().get(0).matches("line \\d+, column \\d+: .*"));
    }

    @Test void missingRequiredAttribute() {
        String bad = xml.replace(" name=\"City Library\"", "");
        assertThrows(XmlValidationException.class, () -> conv.xmlToYaml(bad));
    }

    @Test void generatedXmlIsValidatedAgainstXsd() {
        String badJson = jsonText.replace("\"2008\"", "\"not-a-year\"");
        assertThrows(XmlValidationException.class, () -> conv.jsonToXml(badJson));
    }

    @Test void malformedJsonAndYaml() {
        assertThrows(ConversionException.class, () -> conv.jsonToXml("{ not json"));
        assertThrows(ConversionException.class, () -> conv.yamlToXml("a: [1, 2"));
    }

    @Test void invalidXmlElementNameInJson() {
        assertThrows(ConversionException.class, () -> new FormatConverter().jsonToXml("{\"1bad name\": \"x\"}"));
    }

    @Test void invalidXsdFile() {
        assertThrows(ConversionException.class, () -> new XsdValidator(DIR.resolve("books.xml")));
    }
}
