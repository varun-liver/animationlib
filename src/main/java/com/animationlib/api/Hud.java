package com.animationlib.api;

import com.animationlib.impl.HudSender;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerPlayer;

import java.util.Objects;
import java.util.function.UnaryOperator;

/**
 * Puts bars, images and text on a player's HUD. Call these on the logical server. Elements are
 * identified by {@code id}, per player, and drawn in the order first added. They are not saved:
 * leaving the world clears them. Players without this mod see nothing.
 *
 * <pre>{@code
 * Hud.add(player, "mana", Hud.bar(1.0f, 1.0f).at(Hud.Anchor.TOP_LEFT, 4, 4).size(100, 6)
 *         .color(0x3366FF).filled(0.5f).sections(10));
 * Hud.edit(player, "mana", element -> element.filled(0.8f));
 * Hud.remove(player, "mana");
 * }</pre>
 */
public final class Hud {
    public enum Type {
        BAR, IMAGE, TEXT
    }

    /** The point of the screen an element sits against; it is aligned to the same point of itself. */
    public enum Anchor {
        TOP_LEFT(0.0f, 0.0f), TOP_CENTER(0.5f, 0.0f), TOP_RIGHT(1.0f, 0.0f),
        MIDDLE_LEFT(0.0f, 0.5f), CENTER(0.5f, 0.5f), MIDDLE_RIGHT(1.0f, 0.5f),
        BOTTOM_LEFT(0.0f, 1.0f), BOTTOM_CENTER(0.5f, 1.0f), BOTTOM_RIGHT(1.0f, 1.0f);

        private final float horizontal;
        private final float vertical;

        Anchor(float horizontal, float vertical) {
            this.horizontal = horizontal;
            this.vertical = vertical;
        }

        /** 0 for the left edge, 0.5 for the middle, 1 for the right edge. */
        public float horizontal() {
            return horizontal;
        }

        /** 0 for the top edge, 0.5 for the middle, 1 for the bottom edge. */
        public float vertical() {
            return vertical;
        }
    }

    /**
     * Everything about an element but its id. Start from {@link Hud#bar(float, float)},
     * {@link Hud#image(Identifier, float, float)} or {@link Hud#text(String, float, float)}; every method returns a changed
     * copy.
     *
     * @param anchor   where on the screen it is
     * @param x        GUI pixels right of the anchor
     * @param y        GUI pixels down from the anchor
     * @param width    in GUI pixels, or 0 for the default (182 for a bar, the PNG's own for an
     *                 image). Unused by text
     * @param height   in GUI pixels, or 0 for the default (5 for a bar, the PNG's own for an image,
     *                 9 for text; text is scaled to this height)
     * @param color    packed {@code 0xRRGGBB}: the color of a bar or text, the tint of an image
     * @param texture  for an image: the PNG at {@code assets/<namespace>/animationlib/hud/<path>.png},
     *                 for the id {@code namespace:path}. May be {@code null} otherwise
     * @param text     for text: what it says
     * @param filled   for a bar: how full it is, from 0 to 1
     * @param sections for a bar: how many equal parts dividers split it into; 1 for none
     * @param scaleW   how many times wider than width (or the default width) it is drawn; clamped to
     *                 0.01 to 64
     * @param scaleH   how many times taller than height (or the default height) it is drawn; clamped
     *                 to 0.01 to 64
     */
    public record Element(Type type, Anchor anchor, int x, int y, int width, int height, int color,
                          Identifier texture, String text, float filled, int sections, float scaleW,
                          float scaleH) {
        private static final int MAX_SIZE = 4096;
        private static final int MAX_SECTIONS = 100;
        private static final float MIN_SCALE = 0.01f;
        private static final float MAX_SCALE = 64.0f;

        /** Out-of-range sizes, fill and section counts are clamped. */
        public Element {
            Objects.requireNonNull(type, "type");
            Objects.requireNonNull(anchor, "anchor");
            Objects.requireNonNull(text, "text");
            width = Math.clamp(width, 0, MAX_SIZE);
            height = Math.clamp(height, 0, MAX_SIZE);
            color &= 0xFFFFFF;
            filled = Float.isNaN(filled) ? 0.0f : Math.clamp(filled, 0.0f, 1.0f);
            sections = Math.clamp(sections, 1, MAX_SECTIONS);
            scaleW = Float.isNaN(scaleW) ? 1.0f : Math.clamp(scaleW, MIN_SCALE, MAX_SCALE);
            scaleH = Float.isNaN(scaleH) ? 1.0f : Math.clamp(scaleH, MIN_SCALE, MAX_SCALE);
        }

        public Element type(Type type) {
            return new Element(type, anchor, x, y, width, height, color, texture, text, filled, sections, scaleW, scaleH);
        }

        public Element at(Anchor anchor, int x, int y) {
            return new Element(type, anchor, x, y, width, height, color, texture, text, filled, sections, scaleW, scaleH);
        }

        public Element size(int width, int height) {
            return new Element(type, anchor, x, y, width, height, color, texture, text, filled, sections, scaleW, scaleH);
        }

        public Element color(int color) {
            return new Element(type, anchor, x, y, width, height, color, texture, text, filled, sections, scaleW, scaleH);
        }

        public Element texture(Identifier texture) {
            return new Element(type, anchor, x, y, width, height, color, texture, text, filled, sections, scaleW, scaleH);
        }

        public Element text(String text) {
            return new Element(type, anchor, x, y, width, height, color, texture, text, filled, sections, scaleW, scaleH);
        }

        public Element filled(float filled) {
            return new Element(type, anchor, x, y, width, height, color, texture, text, filled, sections, scaleW, scaleH);
        }

        public Element sections(int sections) {
            return new Element(type, anchor, x, y, width, height, color, texture, text, filled, sections, scaleW, scaleH);
        }

        public Element scale(float scaleW, float scaleH) {
            return new Element(type, anchor, x, y, width, height, color, texture, text, filled, sections, scaleW, scaleH);
        }
    }

    // The brightest green of vanilla's XP bar.
    private static final int XP_GREEN = 0xB4F57E;

    // Bottom center, just above the health, armor and hunger rows.
    private static final int ABOVE_STATUS_BARS = -60;

    private static final Element DEFAULTS = new Element(Type.BAR, Anchor.BOTTOM_CENTER, 0, ABOVE_STATUS_BARS, 0, 0,
            0xFFFFFF, null, "", 1.0f, 1, 1.0f, 1.0f);

    private Hud() {
    }

    /**
     * A full XP-green bar, the XP bar's size times the scales, with no dividers, centered just above
     * the health and hunger bars.
     */
    public static Element bar(float scaleW, float scaleH) {
        return DEFAULTS.color(XP_GREEN).scale(scaleW, scaleH);
    }

    /**
     * An image at its own size times the scales, centered just above the health and hunger bars.
     *
     * @throws NullPointerException if there is no texture
     */
    public static Element image(Identifier texture, float scaleW, float scaleH) {
        return DEFAULTS.type(Type.IMAGE).texture(Objects.requireNonNull(texture, "texture")).scale(scaleW, scaleH);
    }

    /** A line of white text at the normal size times the scales, centered just above the health and hunger bars. */
    public static Element text(String text, float scaleW, float scaleH) {
        return DEFAULTS.type(Type.TEXT).text(text).scale(scaleW, scaleH);
    }

    /**
     * Shows {@code element} to the player as {@code id}, replacing any element with that id.
     *
     * @throws IllegalArgumentException if the id is empty, or an image has no texture
     */
    public static void add(ServerPlayer player, String id, Element element) {
        HudSender.add(player, id, element);
    }

    /**
     * Changes the player's element {@code id}: {@code change} gets it as it is now and returns it
     * as it should be. Returns false, doing nothing, if the player has no such element.
     */
    public static boolean edit(ServerPlayer player, String id, UnaryOperator<Element> change) {
        return HudSender.edit(player, id, change);
    }

    /** {@link #edit(ServerPlayer, String, UnaryOperator)} for every player who has {@code id}. */
    public static boolean edit(String id, UnaryOperator<Element> change) {
        return HudSender.edit(id, change);
    }

    /** Removes the element from the player's HUD. Returns whether they had it. */
    public static boolean remove(ServerPlayer player, String id) {
        return HudSender.remove(player, id);
    }

    /** Removes the element with this id from every player's HUD. Returns whether anyone had it. */
    public static boolean remove(String id) {
        return HudSender.remove(id);
    }

    /** Removes every element from the player's HUD. */
    public static void clear(ServerPlayer player) {
        HudSender.clear(player);
    }
}
