# XML ⇄ JSON ⇄ YAML Converter

![CI](https://github.com/vaninaji/xml-json-yaml-converter/actions/workflows/ci.yml/badge.svg)
![Java](https://img.shields.io/badge/Java-17+-orange)
![Maven](https://img.shields.io/badge/build-Maven-blue)
![License](https://img.shields.io/badge/license-MIT-green)

A Java application that converts **XML ↔ JSON** and **XML ↔ YAML**, validating documents against an **XSD schema** before and after conversion. Use it from the command line, through a local web interface, or over a small REST API.



## Features

- **Four conversion directions:** XML → JSON, JSON → XML, XML → YAML, YAML → XML
- **XSD validation** of the input XML and of the XML generated from JSON or YAML
- **Precise error reports:** `line 7, column 22: reason`
- **Generic mapping:** attributes, nested elements and repeated elements (arrays) are preserved
- **Reversible:** a round trip gives equivalent content
- **Secure parsing:** DOCTYPE declarations are rejected, which prevents XXE attacks
- **Three interfaces:** CLI, local web UI and REST API, all sharing the same converter classes
- **Tested:** 28 JUnit tests covering every direction, round trips, invalid input and the API

## Quick start

Requirements: **Java 17+** and **Maven 3.8+**.

```bash
git clone https://github.com/vaninaji/xml-json-yaml-converter.git
cd xml-json-yaml-converter
mvn clean package          # runs the tests and builds target/converter.jar
```

### Command line

```bash
# XML -> JSON, validated against an XSD
java -jar target/converter.jar --in samples/books.xml --out out.json --xsd samples/books.xsd

# JSON -> XML, generated XML is validated too
java -jar target/converter.jar --in out.json --out back.xml --xsd samples/books.xsd

# XML <-> YAML (no validation)
java -jar target/converter.jar --in samples/books.xml --out out.yaml
java -jar target/converter.jar --in out.yaml --out back.xml
```

The direction is deduced from the file extensions (`.xml`, `.json`, `.yaml` / `.yml`). `--xsd` is optional.

| Exit code | Meaning |
|---|---|
| 0 | Success |
| 1 | Conversion or validation error |
| 2 | Bad arguments |

### Web interface

```bash
java -jar target/converter.jar --serve          # http://localhost:8080
java -jar target/converter.jar --serve 9090     # custom port
```

Pick a direction, paste your input, optionally paste an XSD, and click **CONVERT**. The server only listens on `localhost`.

## Example

**XML**
```xml
<library name="City Library">
  <book id="b2" available="false">
    <title>Design Patterns</title>
    <author>Erich Gamma</author>
    <author>Richard Helm</author>
    <price currency="USD">45.00</price>
  </book>
</library>
```

**JSON**
```json
{
  "library": {
    "@name": "City Library",
    "book": {
      "@id": "b2",
      "@available": "false",
      "title": "Design Patterns",
      "author": ["Erich Gamma", "Richard Helm"],
      "price": { "@currency": "USD", "#text": "45.00" }
    }
  }
}
```

**YAML**
```yaml
library:
  "@name": "City Library"
  book:
    "@id": "b2"
    "@available": "false"
    title: "Design Patterns"
    author:
    - "Erich Gamma"
    - "Richard Helm"
    price:
      "@currency": "USD"
      "#text": "45.00"
```

More samples, including the XSD, are in [`samples/`](samples).

## Mapping rules

| XML | JSON / YAML |
|---|---|
| Attribute `id="b1"` | Key `"@id": "b1"` |
| Text in an element that has attributes | Key `"#text"` |
| Repeated sibling elements | Array |
| Leaf element `<a>x</a>` | `"a": "x"` |
| Root element | The single top-level key |

All values stay **strings**, so `37.50` and `007` survive a round trip unchanged. The XSD is what gives them their types.

## REST API

| Method | Path | Body | Success | Errors |
|---|---|---|---|---|
| GET | `/api/health` | none | `200 {"status":"ok"}` | none |
| POST | `/api/convert` | `{"from","to","input","xsd?"}` | `200 {"ok":true,"output":"..."}` | `400 {"ok":false,"errors":[...]}` |
| POST | `/api/validate` | `{"input","xsd"}` | `200 {"valid":true\|false,"errors":[...]}` | `400` bad request or invalid XSD |

`from` and `to` are `xml`, `json` or `yaml` (XML on one side). Other status codes: `404` unknown path, `405` wrong method, `413` body larger than 5 MB.

```bash
curl -X POST http://localhost:8080/api/convert \
  -H "Content-Type: application/json" \
  -d '{"from":"xml","to":"json","input":"<a id=\"1\">hi</a>"}'
```

## Project structure

```
src/main/java/com/xmlconverter/
├── ConversionException.java        shared unchecked exception
├── parser/XmlParser.java           DOM parsing and serialization (XXE-safe)
├── validator/                      XSD validation with line/column errors
├── converter/
│   ├── TreeMapper.java             DOM <-> neutral Map/List tree
│   └── FormatConverter.java        Jackson JSON/YAML + validation hooks
├── cli/Main.java                   command-line entry point
└── web/WebServer.java              local web server and REST API
src/main/resources/web/index.html   web UI (single file)
src/test/java/...                   JUnit 5 tests
samples/                            sample XML, JSON, YAML and XSD
```

## How it works

```
XML ──validate──► DOM ──► Map/List tree ──► Jackson ──► JSON / YAML
JSON / YAML ──► Jackson ──► Map/List tree ──► DOM ──► XML ──validate──
```

Going through a neutral tree keeps the mapping rules in one place (`TreeMapper`) and lets JSON and YAML share the same code path.

## Tech stack

Java 17 · Maven · JAXP (DOM parser and `javax.xml.validation`) · Jackson (`databind`, `dataformat-yaml`) · JUnit 5 · JDK `HttpServer`

## Running the tests

```bash
mvn test
```

## Known limitations

- Mixed content (text interleaved with elements) keeps the text but not its position.
- Comments and processing instructions are dropped; DOCTYPE declarations are rejected.
- XML namespaces are kept as plain prefixed names and `xmlns` attributes, without namespace-aware processing.
- Attribute order in generated XML is alphabetical. This does not change the meaning of the document.
- A round trip guarantees equivalent content, not identical formatting.

## Roadmap

- Open and save files from the web UI
- JSON ↔ YAML conversion
- Namespace-aware mapping
- Docker image



## Author

Built by **Jamila Laafaoui** as an XML course project, Master WISD (FSDM Fès).