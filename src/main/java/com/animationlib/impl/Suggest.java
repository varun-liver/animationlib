package com.animationlib.impl;

import com.mojang.brigadier.suggestion.SuggestionProvider;
import com.mojang.brigadier.suggestion.Suggestions;
import com.mojang.brigadier.suggestion.SuggestionsBuilder;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.suggestions.SuggestionProviders;

import java.util.Locale;
import java.util.concurrent.CompletableFuture;
import java.util.function.Function;
import java.util.stream.Stream;

/** Tiny stand-in for the vanilla suggestion helper, which moved out of Commands in 26.4. */
final class Suggest {
    private Suggest() {
    }

    /** For {@code .suggests}: 26.4 can only send its own kinds of provider to clients. */
    static SuggestionProvider<CommandSourceStack> provider(
            Function<SuggestionsBuilder, CompletableFuture<Suggestions>> suggestions) {
        return SuggestionProviders.serverOnly((server, context, builder) -> suggestions.apply(builder));
    }

    static CompletableFuture<Suggestions> suggest(Iterable<String> values, SuggestionsBuilder builder) {
        String prefix = builder.getRemaining().toLowerCase(Locale.ROOT);
        for (String value : values) {
            if (matches(prefix, value.toLowerCase(Locale.ROOT))) {
                builder.suggest(value);
            }
        }
        return builder.buildFuture();
    }

    static CompletableFuture<Suggestions> suggest(Stream<String> values, SuggestionsBuilder builder) {
        return suggest((Iterable<String>) values::iterator, builder);
    }

    private static boolean matches(String prefix, String value) {
        if (value.startsWith(prefix)) {
            return true;
        }
        // Match after a namespace or word separator, like vanilla does.
        for (int i = 0; i < value.length(); i++) {
            char c = value.charAt(i);
            if ((c == ':' || c == '_' || c == '/' || c == '.') && value.startsWith(prefix, i + 1)) {
                return true;
            }
        }
        return false;
    }
}
