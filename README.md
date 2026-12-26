# XML Format Converter

Java 17 CLI: XML <-> JSON and XML <-> YAML, with XSD validation (before and after conversion).

## Build
    mvn clean package        # runs tests, produces target/converter.jar

## Use
    java -jar target/converter.jar --in samples/books.xml  --out out.json  --xsd samples/books.xsd
    java -jar target/converter.jar --in out.json           --out back.xml  --xsd samples/books.xsd
    java -jar target/converter.jar --in samples/books.xml  --out out.yaml
    java -jar target/converter.jar --in out.yaml           --out back.xml

Direction comes from the file extensions (`.xml`, `.json`, `.yaml`/`.yml`). `--xsd` is optional.
Exit code: 0 OK, 1 conversion/validation error, 2 bad arguments.

## Mapping rules
| XML                         | JSON / YAML                          |
|-----------------------------|--------------------------------------|
| attribute `id="b1"`         | key `"@id": "b1"`                    |
| text in element with attrs  | key `"#text"`                        |
| repeated sibling elements   | array                                |
| leaf element `<a>x</a>`     | `"a": "x"`                           |
| root element                | the single top-level key             |

Values stay strings, so `37.50` and `007` survive round trips unchanged.

## Packages
`parser` (DOM parse/serialize, XXE-safe) · `validator` (JAXP XSD, line/column errors) ·
`converter` (tree mapping + Jackson) · `cli`

## Limits
- Mixed content (text interleaved with elements) keeps the text but not its position.
- Comments, processing instructions and DOCTYPE are dropped / rejected.
- Round trip guarantees equivalent content, not byte-identical formatting.

## Web UI
    java -jar target/converter.jar --serve          # http://localhost:8080
    java -jar target/converter.jar --serve 9090     # custom port

Paste input, pick a direction, optionally paste an XSD, click CONVERT.
The server binds to localhost only and reuses the same converter/validator classes as the CLI.
Endpoint: `POST /api/convert` with `{"from":"xml","to":"json","input":"...","xsd":"..."}`
-> `{"ok":true,"output":"..."}` or `{"ok":false,"errors":["line 7, column 22: ..."]}`.
