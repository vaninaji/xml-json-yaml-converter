package com.xmlconverter.converter;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.SerializationFeature;
import com.fasterxml.jackson.dataformat.yaml.YAMLFactory;
import com.fasterxml.jackson.dataformat.yaml.YAMLGenerator;
import com.xmlconverter.ConversionException;
import com.xmlconverter.parser.XmlParser;
import com.xmlconverter.validator.XsdValidator;
import org.w3c.dom.Document;

/**
 * XML <-> JSON and XML <-> YAML.
 * If an {@link XsdValidator} is supplied, XML is validated before it is read
 * and after it is generated.
 */
public class FormatConverter {

    private final XsdValidator validator; // may be null
    private final ObjectMapper json = new ObjectMapper().enable(SerializationFeature.INDENT_OUTPUT);
    private final ObjectMapper yaml = new ObjectMapper(
            new YAMLFactory().disable(YAMLGenerator.Feature.WRITE_DOC_START_MARKER));

    public FormatConverter() { this(null); }

    public FormatConverter(XsdValidator validator) { this.validator = validator; }

    public String xmlToJson(String xml) { return write(json, xmlToTree(xml)); }

    public String xmlToYaml(String xml) { return write(yaml, xmlToTree(xml)); }

    public String jsonToXml(String jsonText) { return treeToXml(read(json, jsonText)); }

    public String yamlToXml(String yamlText) { return treeToXml(read(yaml, yamlText)); }

    // ---------- internals ----------
    private Object xmlToTree(String xml) {
        if (validator != null) validator.validate(xml);
        Document doc = XmlParser.parse(xml);
        return TreeMapper.toTree(doc);
    }

    private String treeToXml(Object tree) {
        String xml = XmlParser.serialize(TreeMapper.toDocument(tree));
        if (validator != null) validator.validate(xml);
        return xml;
    }

    private static String write(ObjectMapper m, Object tree) {
        try {
            return m.writeValueAsString(tree);
        } catch (JsonProcessingException e) {
            throw new ConversionException("Cannot write output: " + e.getOriginalMessage(), e);
        }
    }

    private static Object read(ObjectMapper m, String text) {
        try {
            return m.readValue(text, Object.class);
        } catch (JsonProcessingException e) {
            throw new ConversionException("Malformed input: " + e.getOriginalMessage(), e);
        }
    }
}
