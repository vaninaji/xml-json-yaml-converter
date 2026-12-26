package com.xmlconverter.validator;

import com.xmlconverter.ConversionException;
import java.util.List;

/** Thrown when XML does not conform to the XSD. Carries every error found. */
public class XmlValidationException extends ConversionException {
    private final List<String> errors;

    public XmlValidationException(List<String> errors) {
        super("XSD validation failed:\n  " + String.join("\n  ", errors));
        this.errors = List.copyOf(errors);
    }

    public List<String> getErrors() { return errors; }
}
