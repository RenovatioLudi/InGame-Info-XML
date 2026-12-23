package gtnhqol.ingameinfo;

import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.mojang.brigadier.builder.RequiredArgumentBuilder;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.suggestion.SuggestionProvider;
import com.mojang.brigadier.suggestion.Suggestions;
import com.mojang.brigadier.suggestion.SuggestionsBuilder;
import gtnhqol.ingameinfo.hud.Hud;
import gtnhqol.ingameinfo.screen.ConfigScreen;
import gtnhqol.ingameinfo.screen.TagListScreen;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.CompletableFuture;
import java.util.function.BiConsumer;
import java.util.stream.Stream;
//#if >=26.4
import net.minecraft.commands.suggestions.SerializableCustomSuggestion;
import net.minecraft.commands.suggestions.SuggestionContext;
//#endif
import net.minecraft.network.chat.Component;

/** The client command /igi (InGame Info XML, command/InGameInfoCommand.java). */
public final class IgiCommand {

    private IgiCommand() {
    }

    private static final List<String> SUB_COMMANDS =
            List.of("reload", "load", "save", "enable", "disable", "taglist", "config");
    private static final List<String> SAVE_NAMES = List.of("InGameInfo.xml", "InGameInfo.json", "InGameInfo.txt");

    /**
     * The command for a loader's source type; {@code reply} shows a chat line to the player. It takes the whole line as
     * one argument and splits it as 1.7.10 does, so that sub commands ignore case.
     */
    public static <S> LiteralArgumentBuilder<S> tree(BiConsumer<S, Component> reply) {
        return LiteralArgumentBuilder.<S>literal("igi")
                .executes(context -> usage(context.getSource(), reply))
                .then(RequiredArgumentBuilder.<S, String>argument("args", StringArgumentType.greedyString())
                        .suggests(IgiCommand.<S>offer())
                        .executes(context -> run(context.getSource(),
                                StringArgumentType.getString(context, "args").split(" "), reply)));
    }

    private static <S> int run(S source, String[] args, BiConsumer<S, Component> reply) {
        switch (args.length == 0 ? "" : args[0].toLowerCase(Locale.ROOT)) {
            case "reload" -> {
                say(reply, source, "reload");
                Config.load();
                return result(reply, source, Hud.reload());
            }
            case "load" -> {
                if (args.length < 2) break;
                say(reply, source, "load", args[1]);
                boolean loaded = Hud.load(args[1]);
                if (loaded) {
                    Config.FILENAME.set(args[1]);
                    Config.save();
                }
                return result(reply, source, loaded);
            }
            case "save" -> {
                if (args.length < 2) break;
                say(reply, source, "save", args[1]);
                return result(reply, source, Hud.save(args[1]));
            }
            case "enable" -> {
                say(reply, source, "enable");
                InGameInfoXML.showHud(true);
                return 1;
            }
            case "disable" -> {
                say(reply, source, "disable");
                InGameInfoXML.showHud(false);
                return 1;
            }
            case "taglist" -> {
                InGameInfoXML.openLater(TagListScreen::new, 10);
                return 1;
            }
            case "config" -> {
                InGameInfoXML.openLater(() -> new ConfigScreen(null), 0);
                return 1;
            }
            default -> {
            }
        }
        return usage(source, reply);
    }

    /** What 1.7.10's tab completion offers for the last word typed: a sub command, or a file name after load or save. */
    private static CompletableFuture<Suggestions> complete(SuggestionsBuilder builder) {
        String typed = builder.getRemaining();
        String[] args = typed.split(" ", -1);
        List<String> names = List.of();
        if (args.length == 1) {
            names = SUB_COMMANDS;
        } else if (args.length == 2 && args[0].equalsIgnoreCase("load")) {
            names = templates();
        } else if (args.length == 2 && args[0].equalsIgnoreCase("save")) {
            names = SAVE_NAMES;
        }
        return suggest(names, builder.createOffset(builder.getStart() + typed.lastIndexOf(' ') + 1));
    }

    private static <S> SuggestionProvider<S> offer() {
        //#if >=26.4
        // 26.4 has its own kind of provider, and NeoForge crashes on joining a world when it meets any other. Its type
        // must not be AskServer: NeoForge would then ask with a command source that this kind of provider refuses.
        return new SerializableCustomSuggestion() {
            @Override
            public SerializableCustomSuggestion.Type<?> type() {
                return SerializableCustomSuggestion.singletonType(this);
            }

            @Override
            public CompletableFuture<Suggestions> generate(
                    CommandContext<? extends SuggestionContext> context, SuggestionsBuilder builder) {
                return complete(builder);
            }
        }.toBrigadier();
        //#else
        return (context, builder) -> complete(builder);
        //#endif
    }

    /** The names that start with what was typed, ignoring case, as 1.7.10's tab completion does. */
    private static CompletableFuture<Suggestions> suggest(Iterable<String> names, SuggestionsBuilder builder) {
        String typed = builder.getRemaining().toLowerCase(Locale.ROOT);
        for (String name : names) {
            if (name.toLowerCase(Locale.ROOT).startsWith(typed)) builder.suggest(name);
        }
        return builder.buildFuture();
    }

    private static <S> void say(BiConsumer<S, Component> reply, S source, String key, Object... args) {
        reply.accept(source, Component.translatable("commands.ingameinfoxml." + key, args));
    }

    private static <S> int result(BiConsumer<S, Component> reply, S source, boolean ok) {
        say(reply, source, ok ? "success" : "failure");
        return ok ? 1 : 0;
    }

    private static <S> int usage(S source, BiConsumer<S, Component> reply) {
        reply.accept(source, Component.translatable("commands.ingameinfoxml.usage")
                .withStyle(style -> style.withColor(0xFF5555)));
        return 0;
    }

    /** The files /igi load can name: InGameInfo*.xml, .json and .txt in the folder. */
    private static List<String> templates() {
        try (Stream<Path> files = Files.list(Hud.directory())) {
            return files.map(path -> path.getFileName().toString())
                    .filter(name -> name.startsWith("InGameInfo")
                            && (name.endsWith(".xml") || name.endsWith(".json") || name.endsWith(".txt")))
                    .sorted()
                    .toList();
        } catch (IOException e) {
            return List.of();
        }
    }
}
