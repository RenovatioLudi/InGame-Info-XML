package gtnhqol.ingameinfo.value;

import gtnhqol.ingameinfo.hud.Line;
import gtnhqol.ingameinfo.tag.Tag;
import java.util.ArrayList;
import java.util.List;

/** One node of a template line: a piece of text, a tag or a function (InGame Info XML, value/Value.java). */
public abstract class Value {

    Line parent;
    String type = "invalid";
    String value = "";
    public final List<Value> values = new ArrayList<>();

    /** The name templates use for this kind of value. */
    public String getType() {
        return type;
    }

    public Value setRawValue(String raw, boolean isText) {
        value = "";
        return this;
    }

    public String getRawValue(boolean isText) {
        return value;
    }

    public abstract boolean isSimple();

    public abstract boolean isValidSize();

    public abstract String getValue();

    public boolean isValid() {
        return true;
    }

    /** Replaces the {tag}s in a result, leaving icon placeholders. */
    String replaceVariables(String text) {
        int count = 0;
        for (int i = 0; i < text.length(); i++) {
            if (text.charAt(i) == '{') count++;
        }
        if (count == 0 || count == 1 && text.contains("ICON")) return text;
        StringBuilder builder = new StringBuilder(text);
        int from = 0;
        for (int i = 0; i < count; i++) {
            int start = builder.indexOf("{", from);
            if (start == -1) break;
            int end = builder.indexOf("}", start);
            if (end == -1) break;
            String name = builder.substring(start + 1, end);
            if (name.startsWith("ICON")) {
                // a picture's placeholder is not a tag, so it does not use up one of the replacements
                from = end + 1;
                i--;
                continue;
            }
            builder.replace(start, end + 1, getVariableValue(name));
        }
        return builder.toString();
    }

    String getVariableValue(String name) {
        try {
            Tag tag = Tag.get(name);
            String result = tag.getValue();
            if (result == null) return "{" + name + "}";
            if (result.isEmpty()) result = tag.getValue(parent);
            return result;
        } catch (Exception e) {
            return "<ERROR>";
        }
    }

    public String getReplacedValue() {
        return replaceVariables(getValue());
    }

    String getValue(int index) {
        return values.get(index).getReplacedValue();
    }

    int getIntValue() {
        return Integer.parseInt(getReplacedValue());
    }

    int getIntValue(int index) {
        return Integer.parseInt(getValue(index));
    }

    double getDoubleValue() {
        return Double.parseDouble(getReplacedValue());
    }

    double getDoubleValue(int index) {
        return Double.parseDouble(getValue(index));
    }

    boolean getBooleanValue() {
        return Boolean.parseBoolean(getReplacedValue());
    }

    boolean getBooleanValue(int index) {
        return Boolean.parseBoolean(getValue(index));
    }

    public void setParent(Line line) {
        parent = line;
        for (Value child : values) child.setParent(line);
    }
}
