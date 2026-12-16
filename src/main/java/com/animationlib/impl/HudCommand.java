package com.animationlib.impl;

import com.animationlib.api.Hud;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import com.mojang.brigadier.suggestion.Suggestions;
import com.mojang.brigadier.suggestion.SuggestionsBuilder;
import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.arguments.EntityArgument;
import net.minecraft.commands.arguments.StringArgument;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.permissions.PermissionCheck;
import net.minecraft.server.permissions.Permissions;

import java.util.Arrays;
import java.util.Collection;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.CompletableFuture;
import java.util.regex.Pattern;

/**
 * The in-game side of {@link Hud}:
 * <pre>
 * /animationhud add &lt;players&gt; &lt;id&gt; &lt;bar|image|text&gt; &lt;scale_w&gt; &lt;scale_h&gt; [options]
 * /animationhud edit &lt;players&gt; &lt;id&gt; &lt;options&gt;
 * /animationhud remove &lt;players&gt; &lt;id&gt;
 * /animationhud clear &lt;players&gt;
 * </pre>
 * Options are {@code key=value} pairs separated by spaces: {@code width}, {@code height},
 * {@code color} (6 hex digits), {@code texture}, {@code filled} (0 to 1), {@code sections},
 * {@code scale_w}, {@code scale_h}, {@code type}, {@code anchor}, {@code x} and {@code y}. With no
 * anchor an element is centered just above the health and hunger bars; with one, x and y start at 0
 * and {@code text}. An image must have {@code texture}. {@code text} takes the rest
 * of the command, so it goes last. For example
 * {@code /animationhud add @s mana bar 1 1 anchor=top_left x=4 y=4 width=100 color=3366ff sections=10}, then
 * {@code /animationhud edit @s mana filled=0.3}.
 */
public final class HudCommand {
    private static final String[] KEYS = {"width=", "height=", "color=", "texture=", "filled=", "sections=",
            "scale_w=", "scale_h=", "type=", "anchor=", "x=", "y=", "text="};

    private static final Pattern ANCHOR_GIVEN = Pattern.compile("(^|\\s)anchor=");

    private HudCommand() {
    }

    public static void init() {
        CommandRegistrationCallback.EVENT.register((dispatcher, buildContext, environment) ->
                dispatcher.register(Commands.literal("animationhud")
                        .requires(Commands.hasPermission(new PermissionCheck.Require(Permissions.COMMANDS_GAMEMASTER)))
                        .then(Commands.literal("add")
                                .then(Commands.argument("players", EntityArgument.players())
                                        .then(Commands.argument("id", StringArgument.word())
                                                .then(Commands.argument("type", StringArgument.word())
                                                        .suggests(Suggest.provider(builder -> suggestNames(Hud.Type.values(), builder)))
                                                        .then(Commands.argument("scale_w", StringArgument.word())
                                                                .suggests(Suggest.provider(builder -> Suggest.suggest(List.of("1", "2", "0.5"), builder)))
                                                                .then(Commands.argument("scale_h", StringArgument.word())
                                                                        .suggests(Suggest.provider(builder -> Suggest.suggest(List.of("1", "2", "0.5"), builder)))
                                                                        .executes(context -> add(context, ""))
                                                                        .then(Commands.argument("options", StringArgument.greedyString())
                                                                                .suggests(Suggest.provider(HudCommand::suggestKeys))
                                                                                .executes(context -> add(context,
                                                                                        StringArgument.getString(context, "options"))))))))))
                        .then(Commands.literal("edit")
                                .then(Commands.argument("players", EntityArgument.players())
                                        .then(Commands.argument("id", StringArgument.word())
                                                .suggests(Suggest.provider(builder -> Suggest.suggest(HudSender.ids(), builder)))
                                                .then(Commands.argument("options", StringArgument.greedyString())
                                                        .suggests(Suggest.provider(HudCommand::suggestKeys))
                                                        .executes(HudCommand::edit)))))
                        .then(Commands.literal("remove")
                                .then(Commands.argument("players", EntityArgument.players())
                                        .then(Commands.argument("id", StringArgument.word())
                                                .suggests(Suggest.provider(builder -> Suggest.suggest(HudSender.ids(), builder)))
                                                .executes(HudCommand::remove))))
                        .then(Commands.literal("clear")
                                .then(Commands.argument("players", EntityArgument.players())
                                        .executes(HudCommand::clear)))));
    }

    private static CompletableFuture<Suggestions> suggestNames(Enum<?>[] values, SuggestionsBuilder builder) {
        return Suggest.suggest(Arrays.stream(values).map(value -> value.name().toLowerCase(Locale.ROOT)), builder);
    }

    // Completes the option name being typed, after the last space.
    private static CompletableFuture<Suggestions> suggestKeys(SuggestionsBuilder builder) {
        SuggestionsBuilder last = builder.createOffset(builder.getStart() + builder.getRemaining().lastIndexOf(' ') + 1);
        return Suggest.suggest(Arrays.asList(KEYS), last);
    }

    private static int add(CommandContext<CommandSourceStack> context, String options) throws CommandSyntaxException {
        String id = StringArgument.getString(context, "id");
        Hud.Element element;
        try {
            Hud.Type type = parse(Hud.Type.class, StringArgument.getString(context, "type"));
            float scaleW = decimal(StringArgument.getString(context, "scale_w"));
            float scaleH = decimal(StringArgument.getString(context, "scale_h"));
            // Bars default to green; images and text to white, which leaves an image untinted.
            element = type == Hud.Type.BAR ? Hud.bar(scaleW, scaleH) : Hud.text("", scaleW, scaleH).type(type);
            // Starts above the health and hunger bars; naming an anchor starts from that anchor's corner.
            if (ANCHOR_GIVEN.matcher(options).find()) {
                element = element.at(element.anchor(), 0, 0);
            }
            element = apply(element, options);
            if (type == Hud.Type.IMAGE && element.texture() == null) {
                throw new IllegalArgumentException("An image needs texture=<namespace:path>");
            }
        } catch (IllegalArgumentException e) {
            return fail(context, e.getMessage());
        }
        Collection<ServerPlayer> players = EntityArgument.getPlayers(context, "players");
        try {
            for (ServerPlayer player : players) {
                Hud.add(player, id, element);
            }
        } catch (IllegalArgumentException e) {
            return fail(context, e.getMessage());
        }
        return succeed(context, "Added HUD " + id, players.size());
    }

    private static int edit(CommandContext<CommandSourceStack> context) throws CommandSyntaxException {
        String id = StringArgument.getString(context, "id");
        String options = StringArgument.getString(context, "options");
        int edited = 0;
        try {
            for (ServerPlayer player : EntityArgument.getPlayers(context, "players")) {
                if (Hud.edit(player, id, element -> apply(element, options))) {
                    edited++;
                }
            }
        } catch (IllegalArgumentException e) {
            return fail(context, e.getMessage());
        }
        return edited == 0 ? fail(context, "No HUD with id " + id) : succeed(context, "Edited HUD " + id, edited);
    }

    private static int remove(CommandContext<CommandSourceStack> context) throws CommandSyntaxException {
        String id = StringArgument.getString(context, "id");
        int removed = 0;
        for (ServerPlayer player : EntityArgument.getPlayers(context, "players")) {
            if (Hud.remove(player, id)) {
                removed++;
            }
        }
        return removed == 0 ? fail(context, "No HUD with id " + id) : succeed(context, "Removed HUD " + id, removed);
    }

    private static int clear(CommandContext<CommandSourceStack> context) throws CommandSyntaxException {
        Collection<ServerPlayer> players = EntityArgument.getPlayers(context, "players");
        players.forEach(Hud::clear);
        return succeed(context, "Cleared HUD", players.size());
    }

    // The element with the key=value options applied, or IllegalArgumentException saying what's wrong.
    private static Hud.Element apply(Hud.Element element, String options) {
        String rest = options.strip();
        while (!rest.isEmpty()) {
            int equals = rest.indexOf('=');
            if (equals < 0) {
                throw new IllegalArgumentException("Expected key=value: " + rest);
            }
            String key = rest.substring(0, equals);
            rest = rest.substring(equals + 1);
            if (key.equals("text")) {
                return element.text(rest);
            }
            int space = rest.indexOf(' ');
            String value = space < 0 ? rest : rest.substring(0, space);
            rest = space < 0 ? "" : rest.substring(space + 1).strip();
            element = apply(element, key, value);
        }
        return element;
    }

    private static Hud.Element apply(Hud.Element element, String key, String value) {
        return switch (key) {
            case "width" -> element.size(number(value), element.height());
            case "height" -> element.size(element.width(), number(value));
            case "x" -> element.at(element.anchor(), number(value), element.y());
            case "y" -> element.at(element.anchor(), element.x(), number(value));
            case "anchor" -> element.at(parse(Hud.Anchor.class, value), element.x(), element.y());
            case "type" -> element.type(parse(Hud.Type.class, value));
            case "scale_w" -> element.scale(decimal(value), element.scaleH());
            case "scale_h" -> element.scale(element.scaleW(), decimal(value));
            case "sections" -> element.sections(number(value));
            case "filled" -> element.filled(decimal(value));
            case "color" -> {
                if (!value.matches("#?[0-9a-fA-F]{6}")) {
                    throw new IllegalArgumentException("Color must be 6 hex digits, like ff8800: " + value);
                }
                yield element.color(Integer.parseInt(value.replace("#", ""), 16));
            }
            case "texture" -> {
                Identifier texture = Identifier.tryParse(value);
                if (texture == null) {
                    throw new IllegalArgumentException("Not a texture id: " + value);
                }
                yield element.texture(texture);
            }
            default -> throw new IllegalArgumentException("Unknown HUD option: " + key);
        };
    }

    private static <T extends Enum<T>> T parse(Class<T> type, String name) {
        for (T value : type.getEnumConstants()) {
            if (value.name().equalsIgnoreCase(name)) {
                return value;
            }
        }
        throw new IllegalArgumentException("Unknown " + type.getSimpleName().toLowerCase(Locale.ROOT) + ": " + name);
    }

    private static int number(String value) {
        try {
            return Integer.parseInt(value);
        } catch (NumberFormatException e) {
            throw new IllegalArgumentException("Not a whole number: " + value);
        }
    }

    private static float decimal(String value) {
        try {
            return Float.parseFloat(value);
        } catch (NumberFormatException e) {
            throw new IllegalArgumentException("Not a number: " + value);
        }
    }

    private static int fail(CommandContext<CommandSourceStack> context, String message) {
        context.getSource().sendFailure(Component.literal(message));
        return 0;
    }

    private static int succeed(CommandContext<CommandSourceStack> context, String message, int players) {
        context.getSource().sendSuccess(
                () -> Component.literal(message + " for " + players + " player(s)"), true);
        return players;
    }
}
