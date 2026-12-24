package gtnhqol.ingameinfo.parser;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import gtnhqol.ingameinfo.Alignment;
import gtnhqol.ingameinfo.InGameInfoXML;
import gtnhqol.ingameinfo.value.Value;
import gtnhqol.ingameinfo.value.Values;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.Reader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Queue;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import javax.xml.parsers.DocumentBuilderFactory;
import org.w3c.dom.Document;
import org.w3c.dom.Element;
import org.w3c.dom.Node;
import org.w3c.dom.NodeList;

/** Reads a template in XML, JSON or the text syntax (InGame Info XML, parser/). */
public final class TemplateParser {

    private TemplateParser() {
    }

    /** Fills {@code format} from the stream; {@code extension} picks the syntax. False if it is broken. */
    public static boolean parse(InputStream in, String extension, Map<Alignment, List<List<Value>>> format) {
        try {
            return switch (extension) {
                case ".json" -> json(in, format);
                case ".txt" -> new Text().parse(new String(in.readAllBytes(), StandardCharsets.UTF_8), format);
                default -> xml(in, format);
            };
        } catch (Exception | StackOverflowError e) {
            // the .txt patterns, 1.7.10's, run out of stack on thousands of characters in a row
            InGameInfoXML.LOGGER.error("Could not read the {} template", extension, e);
            return false;
        }
    }

    // ---- XML ----

    private static boolean xml(InputStream in, Map<Alignment, List<List<Value>>> format) throws Exception {
        DocumentBuilderFactory factory = DocumentBuilderFactory.newInstance();
        factory.setFeature("http://apache.org/xml/features/disallow-doctype-decl", true);
        Document document = factory.newDocumentBuilder().parse(in);
        document.getDocumentElement().normalize();
        for (Element lines : children(document.getDocumentElement())) {
            if (!lines.getNodeName().equalsIgnoreCase("lines")) continue;
            Alignment alignment = Alignment.parse(lines.getAttribute("at"));
            if (alignment == null) continue;
            List<List<Value>> list = new ArrayList<>();
            for (Element line : children(lines)) {
                if (line.getNodeName().equalsIgnoreCase("line")) list.add(xmlValues(line));
            }
            format.put(alignment, list);
        }
        return true;
    }

    private static List<Element> children(Element element) {
        List<Element> result = new ArrayList<>();
        NodeList nodes = element.getChildNodes();
        for (int i = 0; i < nodes.getLength(); i++) {
            if (nodes.item(i).getNodeType() == Node.ELEMENT_NODE) result.add((Element) nodes.item(i));
        }
        return result;
    }

    private static List<Value> xmlValues(Element element) {
        List<Value> values = new ArrayList<>();
        for (Element child : children(element)) {
            String type = child.getNodeName().equalsIgnoreCase("value") ? child.getAttribute("type") : child.getNodeName();
            Value value = Values.create(type);
            if (!value.isValid()) continue;
            if (value.isSimple()) {
                value.setRawValue(child.getTextContent(), false);
            } else {
                value.values.addAll(xmlValues(child));
            }
            values.add(value);
        }
        return values;
    }

    // ---- JSON ----

    private static boolean json(InputStream in, Map<Alignment, List<List<Value>>> format) throws IOException {
        try (Reader reader = new InputStreamReader(in, StandardCharsets.UTF_8)) {
            JsonElement root = JsonParser.parseReader(reader);
            if (!root.isJsonObject()) return false;
            for (Map.Entry<String, JsonElement> entry : root.getAsJsonObject().entrySet()) {
                Alignment alignment = Alignment.parse(entry.getKey());
                if (alignment == null) continue;
                List<List<Value>> list = new ArrayList<>();
                for (JsonElement line : entry.getValue().getAsJsonArray()) {
                    if (line.isJsonArray()) list.add(jsonValues(line.getAsJsonArray()));
                }
                format.put(alignment, list);
            }
        }
        return true;
    }

    private static List<Value> jsonValues(com.google.gson.JsonArray array) {
        List<Value> values = new ArrayList<>();
        for (JsonElement element : array) {
            if (!element.isJsonObject()) continue;
            JsonObject object = element.getAsJsonObject();
            for (Map.Entry<String, JsonElement> entry : object.entrySet()) {
                Value value = Values.create(entry.getKey());
                if (!value.isValid()) continue;
                if (value.isSimple()) {
                    value.setRawValue(entry.getValue().getAsString(), false);
                } else if (entry.getValue().isJsonArray()) {
                    value.values.addAll(jsonValues(entry.getValue().getAsJsonArray()));
                }
                values.add(value);
            }
        }
        return values;
    }

    // ---- text ----

    private enum Type {
        FUNC_HEAD("<"),
        FUNC_TAIL(">"),
        ARGS_HEAD("\\["),
        ARGS_SEPARATOR("/"),
        ARGS_TAIL("\\]"),
        NEWLINE("\\n+"),
        STRING("(\\\\[<>\\[/\\]\\\\]|[^<>\\[/\\]\\n])+"),
        EOF("$");

        final Pattern pattern;

        Type(String regex) {
            pattern = Pattern.compile("^" + regex);
        }
    }

    private record Token(Type type, String text) {
    }

    private static final class AlignmentChange extends Exception {
        final Alignment alignment;
        final boolean valid;

        AlignmentChange(Alignment alignment, boolean valid) {
            super(null, null, false, false);
            this.alignment = alignment;
            this.valid = valid;
        }
    }

    /** The recursive descent parser of the text syntax. */
    private static final class Text {
        private final Queue<Token> tokens = new ArrayDeque<>();
        private Token token;
        private int level;
        private Alignment alignment = Alignment.TOPLEFT;

        boolean parse(String content, Map<Alignment, List<List<Value>>> format) {
            tokenize(content.replace("\r\n", "\n").trim());
            next();
            boolean ok = section(format);
            while (ok && section(format)) {
                // further anchors
            }
            return ok && token.type == Type.EOF;
        }

        private void tokenize(String text) {
            while (!text.isEmpty()) {
                Token found = null;
                for (Type type : Type.values()) {
                    if (type == Type.EOF) continue;
                    Matcher matcher = type.pattern.matcher(text);
                    if (matcher.find()) {
                        found = new Token(type, matcher.group());
                        break;
                    }
                }
                if (found == null) throw new IllegalArgumentException("Invalid token: " + text);
                tokens.add(found);
                text = text.substring(found.text.length());
            }
            tokens.add(new Token(Type.EOF, ""));
        }

        private void next() {
            token = tokens.remove();
        }

        private boolean section(Map<Alignment, List<List<Value>>> format) {
            List<List<Value>> lines = format.get(alignment);
            if (lines == null) lines = new ArrayList<>();
            try {
                if (!line(lines)) return false;
                while (line(lines)) {
                    // more lines
                }
                format.put(alignment, lines);
                return true;
            } catch (AlignmentChange change) {
                format.put(alignment, lines);
                alignment = change.alignment;
                return change.valid;
            }
        }

        private boolean line(List<List<Value>> lines) throws AlignmentChange {
            List<Value> values = new ArrayList<>();
            boolean ok = value(values);
            while (ok && value(values)) {
                // more values
            }
            if (token.type == Type.NEWLINE) next();
            if (ok) lines.add(values);
            return ok;
        }

        private boolean value(List<Value> values) throws AlignmentChange {
            if (token.type == Type.STRING) {
                string(values, token.text);
                next();
                return true;
            }
            if (token.type == Type.FUNC_HEAD) {
                next();
                return function(values, token.text);
            }
            boolean stray = token.type == Type.FUNC_TAIL || token.type == Type.ARGS_HEAD
                    || token.type == Type.ARGS_SEPARATOR || token.type == Type.ARGS_TAIL;
            if (level == 0 && stray) {
                string(values, token.text);
                next();
                return true;
            }
            return false;
        }

        private void string(List<Value> values, String text) {
            values.add(Values.create("str").setRawValue(text, true));
        }

        private boolean function(List<Value> values, String name) throws AlignmentChange {
            boolean ok;
            level++;
            Value value = Values.create(name);
            if (!value.isValid()) {
                value = Values.create("var");
                value.setRawValue(name, true);
            } else {
                value.setRawValue("", true);
            }
            if (token.type == Type.STRING) {
                next();
                ok = arguments(value);
                if (token.type == Type.FUNC_TAIL) {
                    next();
                } else {
                    ok = false;
                }
            } else {
                ok = false;
            }
            level--;
            Alignment change = Alignment.parse(name);
            if (change != null) throw new AlignmentChange(change, ok);
            if (ok) values.add(value);
            return ok;
        }

        /** "[a/b]" optionally followed by "[c/d]". */
        private boolean arguments(Value value) throws AlignmentChange {
            if (token.type != Type.ARGS_HEAD) return true;
            next();
            boolean ok = list(value);
            ok &= optionalList(value);
            if (token.type == Type.ARGS_TAIL) {
                next();
                return ok;
            }
            return false;
        }

        private boolean optionalList(Value value) throws AlignmentChange {
            if (token.type != Type.ARGS_HEAD) return true;
            next();
            boolean ok = list(value);
            if (token.type == Type.ARGS_TAIL) {
                next();
                return ok;
            }
            return false;
        }

        private boolean list(Value value) throws AlignmentChange {
            if (!argument(value)) return false;
            while (token.type == Type.ARGS_SEPARATOR) {
                next();
                if (!argument(value)) break;
            }
            return true;
        }

        private boolean argument(Value value) throws AlignmentChange {
            if (token.type == Type.STRING) {
                string(value.values, token.text);
                next();
                return true;
            }
            if (token.type == Type.FUNC_HEAD) {
                next();
                return function(value.values, token.text);
            }
            string(value.values, "");
            return true;
        }
    }
}
