package gtnhqol.ingameinfo.parser;

import com.google.gson.GsonBuilder;
import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import gtnhqol.ingameinfo.Alignment;
import gtnhqol.ingameinfo.InGameInfoXML;
import gtnhqol.ingameinfo.value.Value;
import java.io.IOException;
import java.math.BigInteger;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import javax.xml.parsers.DocumentBuilderFactory;
import javax.xml.transform.OutputKeys;
import javax.xml.transform.Transformer;
import javax.xml.transform.TransformerFactory;
import javax.xml.transform.dom.DOMSource;
import javax.xml.transform.stream.StreamResult;
import org.w3c.dom.Document;
import org.w3c.dom.Element;

/** Writes the loaded template as XML, JSON or text, by the file name ({@code /igi save}; InGame Info XML, printer/). */
public final class TemplatePrinter {

    private TemplatePrinter() {
    }

    public static boolean print(Path file, String name, Map<Alignment, List<List<Value>>> format) {
        try {
            if (name.endsWith(".xml")) {
                xml(file, format);
            } else if (name.endsWith(".json")) {
                Files.writeString(file, json(format), StandardCharsets.UTF_8);
            } else if (name.endsWith(".txt")) {
                Files.writeString(file, text(format), StandardCharsets.UTF_8);
            } else {
                return false;
            }
            return true;
        } catch (Exception e) {
            InGameInfoXML.LOGGER.error("Could not save {}", file, e);
            return false;
        }
    }

    private static String anchor(Alignment alignment) {
        return alignment.name().toLowerCase(Locale.ENGLISH);
    }

    // ---- XML ----

    private static void xml(Path file, Map<Alignment, List<List<Value>>> format) throws Exception {
        Document document = DocumentBuilderFactory.newInstance().newDocumentBuilder().newDocument();
        Element config = document.createElement("config");
        for (Alignment alignment : Alignment.values()) {
            List<List<Value>> lines = format.get(alignment);
            if (lines == null) continue;
            Element element = document.createElement("lines");
            element.setAttribute("at", anchor(alignment));
            for (List<Value> line : lines) {
                Element lineElement = document.createElement("line");
                xmlValues(document, lineElement, line);
                if (lineElement.hasChildNodes()) element.appendChild(lineElement);
            }
            if (element.hasChildNodes()) config.appendChild(element);
        }
        document.appendChild(config);
        Transformer transformer = TransformerFactory.newInstance().newTransformer();
        transformer.setOutputProperty(OutputKeys.INDENT, "yes");
        transformer.setOutputProperty("{http://xml.apache.org/xslt}indent-amount", "4");
        try (var out = Files.newOutputStream(file)) {
            transformer.transform(new DOMSource(document), new StreamResult(out));
        }
    }

    private static void xmlValues(Document document, Element parent, List<Value> values) {
        for (Value value : values) {
            Element element = document.createElement(value.getType());
            element.setTextContent(value.getRawValue(false));
            if (!value.values.isEmpty()) xmlValues(document, element, value.values);
            parent.appendChild(element);
        }
    }

    // ---- JSON ----

    private static String json(Map<Alignment, List<List<Value>>> format) {
        JsonObject root = new JsonObject();
        for (Alignment alignment : Alignment.values()) {
            List<List<Value>> lines = format.get(alignment);
            if (lines == null) continue;
            JsonArray array = new JsonArray();
            for (List<Value> line : lines) {
                JsonArray lineArray = jsonValues(line);
                if (lineArray.size() > 0) array.add(lineArray);
            }
            if (array.size() > 0) root.add(anchor(alignment), array);
        }
        return new GsonBuilder().setPrettyPrinting().create().toJson(root);
    }

    private static JsonArray jsonValues(List<Value> values) {
        JsonArray array = new JsonArray();
        for (Value value : values) {
            JsonObject object = new JsonObject();
            if (!value.values.isEmpty()) {
                object.add(value.getType(), jsonValues(value.values));
            } else {
                String raw = value.getRawValue(false);
                if (raw.matches("^-?\\d+$")) {
                    object.addProperty(value.getType(), new BigInteger(raw));
                } else if (raw.matches("^-?\\d+(\\.\\d+)?$")) {
                    object.addProperty(value.getType(), Double.valueOf(raw));
                } else {
                    object.addProperty(value.getType(), raw);
                }
            }
            array.add(object);
        }
        return array;
    }

    // ---- text ----

    private static String text(Map<Alignment, List<List<Value>>> format) throws IOException {
        StringBuilder out = new StringBuilder();
        for (Alignment alignment : Alignment.values()) {
            List<List<Value>> lines = format.get(alignment);
            if (lines == null) continue;
            out.append('<').append(anchor(alignment)).append('>');
            for (List<Value> line : lines) {
                for (Value value : line) textValue(out, value);
                out.append('\n');
            }
        }
        return out.toString();
    }

    private static void textValue(StringBuilder out, Value value) {
        int size = value.values.size();
        String type = value.getType();
        if (!value.isValidSize()) {
            InGameInfoXML.LOGGER.error("Invalid size {} for value type {}!", size, type);
            return;
        }
        if (value.isSimple()) {
            String raw = value.getRawValue(true);
            out.append(type.equals("var") ? "<" + raw + ">" : raw);
            return;
        }
        out.append('<').append(type).append('[');
        textValue(out, value.values.get(0));
        if (type.equals("if")) {
            out.append('[');
            textValue(out, value.values.get(1));
            if (size == 3) {
                out.append('/');
                textValue(out, value.values.get(2));
            }
            out.append(']');
        } else if (type.equals("min") || type.equals("max")) {
            out.append('/');
            textValue(out, value.values.get(1));
            if (size == 4) {
                out.append('[');
                textValue(out, value.values.get(2));
                out.append('/');
                textValue(out, value.values.get(3));
                out.append(']');
            }
        } else {
            for (int i = 1; i < size; i++) {
                out.append('/');
                textValue(out, value.values.get(i));
            }
        }
        out.append("]>");
    }
}
