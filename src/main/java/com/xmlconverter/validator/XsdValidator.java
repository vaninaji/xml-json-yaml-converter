package com.xmlconverter.validator;

import com.xmlconverter.ConversionException;
import org.xml.sax.ErrorHandler;
import org.xml.sax.SAXException;
import org.xml.sax.SAXParseException;

import javax.xml.XMLConstants;
import javax.xml.transform.stream.StreamSource;
import javax.xml.validation.Schema;
import javax.xml.validation.SchemaFactory;
import javax.xml.validation.Validator;
import java.io.File;
import java.io.IOException;
import java.io.StringReader;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

/** Validates XML text against an XSD and reports line, column and reason. */
public final class XsdValidator {

    private final Schema schema;

    public XsdValidator(Path xsdFile) {
        try {
            SchemaFactory sf = SchemaFactory.newInstance(XMLConstants.W3C_XML_SCHEMA_NS_URI);
            sf.setFeature(XMLConstants.FEATURE_SECURE_PROCESSING, true);
            this.schema = sf.newSchema(new File(xsdFile.toString()));
        } catch (SAXException e) {
            throw new ConversionException("Invalid XSD '" + xsdFile + "': " + e.getMessage(), e);
        }
    }

    private XsdValidator(Schema schema) { this.schema = schema; }

    /** Build a validator from XSD text (used by the web UI). */
    public static XsdValidator fromString(String xsd) {
        try {
            SchemaFactory sf = SchemaFactory.newInstance(XMLConstants.W3C_XML_SCHEMA_NS_URI);
            sf.setFeature(XMLConstants.FEATURE_SECURE_PROCESSING, true);
            return new XsdValidator(sf.newSchema(new StreamSource(new StringReader(xsd))));
        } catch (SAXException e) {
            throw new ConversionException("Invalid XSD: " + e.getMessage(), e);
        }
    }

    /** @throws XmlValidationException if the document is invalid */
    public void validate(String xml) {
        List<String> errors = new ArrayList<>();
        Validator v = schema.newValidator();
        v.setErrorHandler(new ErrorHandler() {
            public void warning(SAXParseException e) { /* ignore */ }
            public void error(SAXParseException e) { errors.add(format(e)); }
            public void fatalError(SAXParseException e) throws SAXException {
                errors.add(format(e));
                throw e;
            }
        });
        try {
            v.validate(new StreamSource(new StringReader(xml)));
        } catch (SAXException e) {
            // already recorded by the error handler
        } catch (IOException e) {
            throw new ConversionException("I/O error during validation: " + e.getMessage(), e);
        }
        if (!errors.isEmpty()) throw new XmlValidationException(errors);
    }

    private static String format(SAXParseException e) {
        return "line " + e.getLineNumber() + ", column " + e.getColumnNumber() + ": " + e.getMessage();
    }
}
