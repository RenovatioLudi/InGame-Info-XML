package gtnhqol.ingameinfo.tag;

/** Colour and style codes (InGame Info XML, tag/TagFormatting.java). */
final class FormattingTags {

    private FormattingTags() {
    }

    static void register() {
        code('0', "black");
        code('1', "darkblue", "navy");
        code('2', "darkgreen");
        code('3', "darkaqua", "darkcyan", "turquoise");
        code('4', "darkred");
        code('5', "darkpurple", "purple", "violet");
        code('6', "gold", "orange");
        code('7', "gray", "grey", "lightgray", "lightgrey");
        code('8', "darkgrey", "darkgray", "charcoal");
        code('9', "blue", "lightblue", "indigo");
        code('a', "green", "brightgreen", "lightgreen", "lime");
        code('b', "aqua", "cyan", "celeste", "diamond");
        code('c', "red", "lightred", "salmon");
        code('d', "lightpurple", "magenta", "pink");
        code('e', "yellow");
        code('f', "white");
        code('k', "obfuscated", "random");
        code('l', "bold", "b");
        code('m', "strikethrough", "strike", "s");
        code('n', "underline", "u");
        code('o', "italic", "italics", "i");
        code('r', "reset", "r");
    }

    private static void code(char code, String name, String... aliases) {
        String value = "§" + code;
        Tag.add("formatting", name, () -> value, aliases);
    }
}
