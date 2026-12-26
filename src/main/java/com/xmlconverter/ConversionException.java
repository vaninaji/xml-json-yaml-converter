package com.xmlconverter;

/** Base unchecked exception for every conversion, parsing or validation failure. */
public class ConversionException extends RuntimeException {
    public ConversionException(String message) { super(message); }
    public ConversionException(String message, Throwable cause) { super(message, cause); }
}
