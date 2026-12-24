package gtnhqol.ingameinfo.value;

import gtnhqol.ingameinfo.Compat;
import gtnhqol.ingameinfo.Config;
import gtnhqol.ingameinfo.InGameInfoXML;
import gtnhqol.ingameinfo.hud.Hud;
import gtnhqol.ingameinfo.hud.Icon;
import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.function.Supplier;
import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.language.I18n;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;

/**
 * Every kind of value a template can use (InGame Info XML, value/ValueSimple, ValueLogic, ValueMath, ValueComplex and
 * Operation).
 */
public final class Values {

    private static final Map<String, String> PRIMARY = new HashMap<>();
    private static final Map<String, Supplier<Value>> TYPES = new HashMap<>();

    private Values() {
    }

    private static void register(Supplier<Value> type, String name, String... aliases) {
        TYPES.put(name, type);
        PRIMARY.put(name, name);
        for (String alias : aliases) {
            TYPES.put(alias, type);
            PRIMARY.put(alias, name);
        }
    }

    static {
        register(Op::new, "op", "operation");
        register(Concat::new, "concat");
        register(() -> new MinMax(true), "max", "maximum");
        register(() -> new MinMax(false), "min", "minimum");
        register(ItemQuantity::new, "itemquantity");
        register(Translate::new, "trans", "translate");
        register(FormattedTime::new, "formattedtime", "rltimef");
        register(IconValue::new, "icon", "img", "image");
        register(FileValue::new, "file");
        register(If::new, "if");
        register(Not::new, "not");
        register(() -> new Bool(0), "and");
        register(() -> new Bool(1), "or");
        register(() -> new Bool(2), "xor");
        register(() -> new Chain(true), "greater", "more");
        register(() -> new Chain(false), "lesser", "less");
        register(() -> new Match(false), "equal", "equals");
        register(() -> new Match(true), "contains", "in");
        register(() -> new Math2(Kind.ADD), "add");
        register(() -> new Math2(Kind.SUB), "sub");
        register(() -> new Math2(Kind.MUL), "mul");
        register(() -> new Math2(Kind.DIV), "div");
        register(() -> new Math2(Kind.ROUND), "round");
        register(() -> new Math2(Kind.MOD), "mod", "modulo");
        register(() -> new Math2(Kind.MODI), "modi", "modint", "moduloi", "moduloint");
        register(() -> new Math2(Kind.PCT), "pct", "percent", "percentage");
        register(Str::new, "str", "string");
        register(Num::new, "num", "number", "int", "integer", "float", "double");
        register(Var::new, "var", "variable");
        register(Invalid::new, "invalid");
    }

    /** A new value of the named kind; an invalid one for unknown names. */
    public static Value create(String name) {
        String key = name.toLowerCase(Locale.ENGLISH);
        Supplier<Value> type = TYPES.get(key);
        if (type == null) {
            InGameInfoXML.LOGGER.error("Failed to create an instance for {}!", key);
            return create("invalid");
        }
        Value value = type.get();
        value.type = PRIMARY.get(key);
        return value;
    }

    // ---- simple values ----

    abstract static class Simple extends Value {
        @Override
        public Value setRawValue(String raw, boolean isText) {
            value = raw.replaceAll("\\$(?=[0-9a-fk-or])", "§");
            if (isText) value = value.replaceAll("\\\\([<>\\[/\\]\\\\])", "$1");
            return this;
        }

        @Override
        public String getRawValue(boolean isText) {
            String raw = value.replace("§", "$");
            if (isText) raw = raw.replaceAll("([<>\\[/\\]\\\\])", "\\\\$1");
            return raw;
        }

        @Override
        public boolean isSimple() {
            return true;
        }

        @Override
        public boolean isValidSize() {
            return values.isEmpty();
        }
    }

    static final class Str extends Simple {
        @Override
        public String getType() {
            return value.matches("^-?\\d+(\\.\\d+)?$") ? "num" : type;
        }

        @Override
        public String getValue() {
            return value;
        }
    }

    static final class Num extends Simple {
        @Override
        public String getValue() {
            return value;
        }
    }

    public static final class Var extends Simple {
        @Override
        public String getValue() {
            return getVariableValue(value);
        }
    }

    abstract static class Complex extends Value {
        @Override
        public boolean isSimple() {
            return false;
        }
    }

    static final class Invalid extends Complex {
        @Override
        public boolean isValidSize() {
            return true;
        }

        @Override
        public String getValue() {
            return "";
        }

        @Override
        public boolean isValid() {
            return false;
        }
    }

    // ---- operation ----

    public static final class Op extends Complex {
        @Override
        public boolean isValidSize() {
            return values.size() > 1;
        }

        @Override
        public String getValue() {
            try {
                String op = getValue(0).toUpperCase(Locale.ENGLISH);
                return switch (op) {
                    case "GT" -> compare((base, other) -> base > other, false);
                    case "LT" -> compare((base, other) -> base < other, false);
                    case "GE" -> compare((base, other) -> base >= other, false);
                    case "LE" -> compare((base, other) -> base <= other, false);
                    case "EQ" -> compare((base, other) -> base == other, true);
                    case "NE" -> compare((base, other) -> base != other, true);
                    default -> "null";
                };
            } catch (Exception e) {
                return "";
            }
        }

        private interface Test {
            boolean test(double base, double other);
        }

        private String compare(Test test, boolean textFallback) {
            int size = values.size();
            int count = (size - 2) / 2;
            try {
                double base = getDoubleValue(1);
                for (int i = 2; i < 2 + count; i++) {
                    if (test.test(base, getDoubleValue(i))) return getValue(count + i);
                }
            } catch (NumberFormatException e) {
                if (!textFallback) throw e;
                // eq and ne compare the text; ne asks for "not equal"
                boolean wantEqual = test.test(0, 0);
                String base = getValue(1);
                for (int i = 2; i < 2 + count; i++) {
                    if (base.equals(getValue(i)) == wantEqual) return getValue(count + i);
                }
            }
            return size % 2 == 0 ? "" : getValue(size - 1);
        }
    }

    // ---- logic ----

    abstract static class Logic extends Complex {
        @Override
        public boolean isValidSize() {
            return values.size() > 1;
        }
    }

    static final class If extends Logic {
        @Override
        public boolean isValidSize() {
            return values.size() == 2 || values.size() == 3;
        }

        @Override
        public String getValue() {
            try {
                if (getBooleanValue(0)) return getValue(1);
                return values.size() > 2 ? getValue(2) : "";
            } catch (Exception e) {
                return "?";
            }
        }
    }

    static final class Not extends Logic {
        @Override
        public boolean isValidSize() {
            return values.size() == 1;
        }

        @Override
        public String getValue() {
            try {
                return String.valueOf(!getBooleanValue(0));
            } catch (Exception e) {
                return "?";
            }
        }
    }

    /** and (0), or (1), xor (2). */
    static final class Bool extends Logic {
        private final int kind;

        Bool(int kind) {
            this.kind = kind;
        }

        @Override
        public String getValue() {
            try {
                boolean result = false;
                for (Value operand : values) {
                    boolean b = operand.getBooleanValue();
                    if (kind == 0 && !b) return "false";
                    if (kind == 1 && b) return "true";
                    result ^= b;
                }
                return String.valueOf(kind == 0 || kind == 2 && result);
            } catch (Exception e) {
                return "?";
            }
        }
    }

    /** greater (strictly falling) and lesser (strictly rising). */
    static final class Chain extends Logic {
        private final boolean greater;

        Chain(boolean greater) {
            this.greater = greater;
        }

        @Override
        public String getValue() {
            try {
                double current = getDoubleValue(0);
                for (Value operand : values.subList(1, values.size())) {
                    double next = operand.getDoubleValue();
                    if (greater ? current > next : current < next) {
                        current = next;
                    } else {
                        return "false";
                    }
                }
                return "true";
            } catch (Exception e) {
                return "?";
            }
        }
    }

    /** equal (all the same as the first) and contains (the first is among the rest). */
    static final class Match extends Logic {
        private final boolean contains;

        Match(boolean contains) {
            this.contains = contains;
        }

        @Override
        public String getValue() {
            try {
                double current = getDoubleValue(0);
                for (Value operand : values.subList(1, values.size())) {
                    if ((current == operand.getDoubleValue()) == contains) return String.valueOf(contains);
                }
                return String.valueOf(!contains);
            } catch (Exception e) {
                String current = replaceVariables(getValue(0));
                for (Value operand : values.subList(1, values.size())) {
                    if (current.equals(replaceVariables(operand.getValue())) == contains) return String.valueOf(contains);
                }
                return String.valueOf(!contains);
            }
        }
    }

    // ---- maths ----

    enum Kind { ADD, SUB, MUL, DIV, ROUND, MOD, MODI, PCT }

    static final class Math2 extends Complex {
        private final Kind kind;

        Math2(Kind kind) {
            this.kind = kind;
        }

        @Override
        public boolean isValidSize() {
            return values.size() == 2;
        }

        @Override
        public String getValue() {
            try {
                switch (kind) {
                    case ADD, SUB, MUL:
                        try {
                            int a = getIntValue(0);
                            int b = getIntValue(1);
                            return String.valueOf(kind == Kind.ADD ? a + b : kind == Kind.SUB ? a - b : a * b);
                        } catch (Exception e) {
                            double a = getDoubleValue(0);
                            double b = getDoubleValue(1);
                            return String.valueOf(kind == Kind.ADD ? a + b : kind == Kind.SUB ? a - b : a * b);
                        }
                    case DIV:
                        return String.valueOf(getDoubleValue(0) / getDoubleValue(1));
                    case ROUND: {
                        double a = getDoubleValue(0);
                        int places = getIntValue(1);
                        double scale = Math.pow(10, places);
                        if (places > 0) return String.format(Locale.ENGLISH, "%." + places + "f", a);
                        return String.valueOf((int) (Math.round(a * scale) / scale));
                    }
                    case MOD:
                        return String.valueOf(Math.round(getDoubleValue(0) % getDoubleValue(1) * 10e6) / 10e6);
                    case MODI:
                        return String.valueOf(getIntValue(0) % getIntValue(1));
                    default:
                        return String.valueOf(getDoubleValue(0) / getDoubleValue(1) * 100);
                }
            } catch (Exception e) {
                return "0";
            }
        }
    }

    // ---- the rest ----

    static final class Concat extends Complex {
        @Override
        public boolean isValidSize() {
            return values.size() > 1;
        }

        @Override
        public String getValue() {
            StringBuilder out = new StringBuilder();
            for (Value child : values) out.append(replaceVariables(child.getValue()));
            return out.toString();
        }
    }

    static final class MinMax extends Complex {
        private final boolean max;

        MinMax(boolean max) {
            this.max = max;
        }

        @Override
        public boolean isValidSize() {
            return values.size() == 2 || values.size() == 4;
        }

        @Override
        public String getValue() {
            try {
                double a = getDoubleValue(0);
                double b = getDoubleValue(1);
                int shift = values.size() - 2;
                return (max ? a > b : a < b) ? getValue(shift) : getValue(1 + shift);
            } catch (Exception e) {
                return "0";
            }
        }
    }

    static final class ItemQuantity extends Complex {
        @Override
        public boolean isValidSize() {
            return values.size() == 1 || values.size() == 2;
        }

        @Override
        public String getValue() {
            try {
                String what = getValue(0);
                int damage = values.size() == 2 ? getIntValue(1) : -1;
                Player player = Minecraft.getInstance().player;
                Item item = Compat.item(what);
                if (item == null) {
                    // An old name's damage picked a variant, which is now an item of its own; none counts them all.
                    Set<Item> variants = new HashSet<>();
                    // Up to 255: a spawn egg's damage was its mob's number.
                    for (int d = Math.max(damage, 0); d <= (damage < 0 ? 255 : damage); d++) {
                        Item variant = Compat.oldItem(what, d);
                        if (variant != null) variants.add(variant);
                    }
                    if (!variants.isEmpty()) {
                        int count = 0;
                        for (Item variant : variants) count += Compat.count(player, variant, -1);
                        return String.valueOf(count);
                    }
                    item = Compat.itemById(getIntValue(0));
                }
                return String.valueOf(Compat.count(player, item, damage));
            } catch (Exception e) {
                return "0";
            }
        }
    }

    static final class Translate extends Complex {
        @Override
        public boolean isValidSize() {
            return !values.isEmpty();
        }

        @Override
        public String getValue() {
            try {
                String key = getValue(0);
                Object[] args = new Object[values.size() - 1];
                for (int i = 0; i < args.length; i++) args[i] = getValue(i + 1);
                return I18n.get(key, args);
            } catch (Exception e) {
                return "?";
            }
        }
    }

    static final class FormattedTime extends Complex {
        @Override
        public boolean isValidSize() {
            return values.size() == 1;
        }

        @Override
        public String getValue() {
            try {
                return new SimpleDateFormat(getValue(0)).format(new Date());
            } catch (Exception e) {
                return "?";
            }
        }
    }

    /** The first line of a file in the template folder, read again every fileInterval seconds. */
    public static final class FileValue extends Complex {
        private static int ticks;
        private final Map<String, String> cache = new HashMap<>();

        public static void tick() {
            ticks = (ticks + 1) % (Config.FILE_INTERVAL.getInt() * 20);
        }

        @Override
        public boolean isValidSize() {
            return values.size() == 1;
        }

        @Override
        public String getValue() {
            String name = getValue(0);
            if (ticks == 0) {
                if (cache.size() > 16) cache.clear();
                Path file = Hud.file(name);
                if (file != null && Files.isRegularFile(file)) cache.put(name, firstLine(file));
            }
            return cache.getOrDefault(name, "");
        }

        private static String firstLine(Path file) {
            // Not Files.newBufferedReader: it throws on a byte that is not UTF-8, where 1.7.10 showed the line
            try (BufferedReader reader = new BufferedReader(
                    new InputStreamReader(Files.newInputStream(file), StandardCharsets.UTF_8))) {
                String line = reader.readLine();
                if (line == null) return "";
                return line.startsWith("﻿") ? line.substring(1) : line;
            } catch (Exception e) {
                InGameInfoXML.LOGGER.error("Could not read {}", file, e);
                return "";
            }
        }
    }

    /** An item or texture picture in the text. */
    static final class IconValue extends Complex {
        private static int lastId;
        private final String key = "icon" + lastId++;

        @Override
        public boolean isValidSize() {
            int n = values.size();
            return n == 1 || n == 2 || n == 5 || n == 7 || n == 11;
        }

        @Override
        public String getValue() {
            try {
                int size = values.size();
                String what = getValue(0);
                boolean picture = size > 2 || what.endsWith(".png");
                // The second value was 1.7.10's item damage, which chose the variant; only an old name still needs it.
                int damage = !picture && size == 2 ? getIntValue(1) : 0;
                String id = picture || Compat.item(what) != null ? what : what + " " + damage;
                Icon icon = parent.icon(key);
                if (icon != null && icon.id.equals(id)) return parent.place(key, icon);

                if (!picture) {
                    ItemStack stack = Compat.stack(what, damage);
                    if (stack.isEmpty()) return "";
                    Icon item = new Icon.Item(stack, false);
                    item.id = id;
                    parent.attach(key, item);
                    return parent.place(key, item);
                }

                Icon.Texture texture = icon instanceof Icon.Texture t ? t : new Icon.Texture();
                texture.id = what;
                int i = 0;
                if (size == 5 || size == 11) {
                    int x = getIntValue(++i);
                    int y = getIntValue(++i);
                    int w = getIntValue(++i);
                    int h = getIntValue(++i);
                    texture.display(x, y, w, h);
                }
                if (size == 7 || size == 11) {
                    int u = getIntValue(++i);
                    int v = getIntValue(++i);
                    int uw = getIntValue(++i);
                    int vh = getIntValue(++i);
                    int tw = getIntValue(++i);
                    int th = getIntValue(++i);
                    texture.region(u, v, uw, vh, tw, th);
                }
                texture.setTexture(what);
                parent.attach(key, texture);
                return parent.place(key, texture);
            } catch (Exception e) {
                return "?";
            }
        }
    }
}
