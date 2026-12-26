package com.xmlconverter.converter;

import com.xmlconverter.ConversionException;
import com.xmlconverter.parser.XmlParser;
import org.w3c.dom.*;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Maps a DOM tree to a neutral Map/List/String tree and back.
 * <pre>
 *  attribute      -> key "@name"
 *  text + attrs   -> key "#text"
 *  repeated child -> JSON/YAML array
 *  leaf element   -> plain string
 * </pre>
 */
final class TreeMapper {

    private TreeMapper() {}

    // ---------- XML -> tree ----------
    static Map<String, Object> toTree(Document doc) {
        Element root = doc.getDocumentElement();
        Map<String, Object> tree = new LinkedHashMap<>();
        tree.put(root.getNodeName(), elementToValue(root));
        return tree;
    }

    @SuppressWarnings("unchecked")
    private static Object elementToValue(Element e) {
        Map<String, Object> map = new LinkedHashMap<>();
        NamedNodeMap attrs = e.getAttributes();
        for (int i = 0; i < attrs.getLength(); i++) {
            Node a = attrs.item(i);
            map.put("@" + a.getNodeName(), a.getNodeValue());
        }
        StringBuilder text = new StringBuilder();
        NodeList kids = e.getChildNodes();
        for (int i = 0; i < kids.getLength(); i++) {
            Node k = kids.item(i);
            if (k instanceof Element child) {
                String name = child.getNodeName();
                Object value = elementToValue(child);
                Object existing = map.get(name);
                if (existing == null && !map.containsKey(name)) {
                    map.put(name, value);
                } else if (existing instanceof List<?>) {
                    ((List<Object>) existing).add(value);
                } else {
                    List<Object> list = new ArrayList<>();
                    list.add(existing);
                    list.add(value);
                    map.put(name, list);
                }
            } else if (k instanceof Text || k instanceof CDATASection) {
                text.append(k.getNodeValue());
            }
        }
        String t = text.toString().trim();
        if (map.isEmpty()) return t;
        if (!t.isEmpty()) map.put("#text", t);
        return map;
    }

    // ---------- tree -> XML ----------
    static Document toDocument(Object tree) {
        if (!(tree instanceof Map<?, ?> m) || m.size() != 1) {
            throw new ConversionException("Input must be an object with exactly one root key");
        }
        Map.Entry<?, ?> root = m.entrySet().iterator().next();
        if (root.getValue() instanceof List<?>) {
            throw new ConversionException("The root element cannot be an array");
        }
        Document doc = XmlParser.newDocument();
        try {
            append(doc, doc, String.valueOf(root.getKey()), root.getValue());
        } catch (DOMException e) {
            throw new ConversionException("Invalid XML name or value: " + e.getMessage(), e);
        }
        return doc;
    }

    private static void append(Document doc, Node parent, String name, Object value) {
        if (value instanceof List<?> list) {
            for (Object item : list) append(doc, parent, name, item);
            return;
        }
        Element el = doc.createElement(name);
        parent.appendChild(el);
        if (value instanceof Map<?, ?> map) {
            for (Map.Entry<?, ?> en : map.entrySet()) {
                String key = String.valueOf(en.getKey());
                Object v = en.getValue();
                if (key.startsWith("@")) {
                    el.setAttribute(key.substring(1), str(v));
                } else if (key.equals("#text")) {
                    el.appendChild(doc.createTextNode(str(v)));
                } else {
                    append(doc, el, key, v);
                }
            }
        } else if (value != null) {
            el.setTextContent(str(value));
        }
    }

    private static String str(Object v) { return v == null ? "" : String.valueOf(v); }
}
