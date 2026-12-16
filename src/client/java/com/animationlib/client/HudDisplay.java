package com.animationlib.client;

import com.animationlib.api.Hud;
import com.animationlib.impl.net.HudRemovePayload;
import com.animationlib.impl.net.HudShowPayload;
import com.mojang.blaze3d.platform.NativeImage;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElementRegistry;
import net.fabricmc.fabric.api.client.rendering.v1.hud.VanillaHudElements;
import net.fabricmc.fabric.api.resource.SimpleSynchronousResourceReloadListener;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.GuiPipeline;
import net.minecraft.resources.Identifier;
import net.minecraft.server.packs.resources.Resource;
import net.minecraft.server.packs.resources.ResourceManager;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.IOException;
import java.io.InputStream;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Optional;

/** Draws the elements the server sends for {@link Hud}. */
final class HudDisplay implements SimpleSynchronousResourceReloadListener {
    static final HudDisplay INSTANCE = new HudDisplay();

    private static final Logger LOGGER = LoggerFactory.getLogger("animationlib");
    private static final Identifier ID = Identifier.fromNamespaceAndPath("animationlib", "hud");
    private static final String DIRECTORY = "animationlib/hud/";
    // Vanilla's XP bar size.
    private static final int BAR_WIDTH = 182;
    private static final int BAR_HEIGHT = 5;

    private record Image(Identifier texture, int width, int height) {
    }

    // By element id, in the order first added.
    private final Map<String, Hud.Element> elements = new LinkedHashMap<>();
    // Texture id -> its image, or empty if it doesn't exist. Cleared on resource reload.
    private final Map<Identifier, Optional<Image>> images = new HashMap<>();

    private HudDisplay() {
    }

    void init() {
        // Before chat, so that stays readable on top.
        HudElementRegistry.attachElementBefore(VanillaHudElements.CHAT, ID, this::draw);
        ClientPlayNetworking.registerGlobalReceiver(HudShowPayload.TYPE,
                (payload, context) -> elements.put(payload.id(), payload.element()));
        ClientPlayNetworking.registerGlobalReceiver(HudRemovePayload.TYPE, (payload, context) -> {
            if (payload.id().isEmpty()) {
                elements.clear();
            } else {
                elements.remove(payload.id());
            }
        });
        ClientPlayConnectionEvents.DISCONNECT.register((handler, client) -> elements.clear());
    }

    private void draw(GuiGraphicsExtractor graphics) {
        for (Hud.Element element : elements.values()) {
            switch (element.type()) {
                case BAR -> drawBar(graphics, element);
                case IMAGE -> drawImage(graphics, element);
                case TEXT -> drawText(graphics, element);
            }
        }
    }

    // Looks like vanilla's XP bar, but drawn here so it can have any size, color and section count:
    // a dark outline with the corners cut, a body lit along the middle, and a notch between sections.
    private static void drawBar(GuiGraphicsExtractor graphics, Hud.Element element) {
        int width = scaled(element.width() > 0 ? element.width() : BAR_WIDTH, element.scaleW());
        int height = scaled(element.height() > 0 ? element.height() : BAR_HEIGHT, element.scaleH());
        int x = x(graphics, element, width);
        int y = y(graphics, element, height);
        int color = element.color();

        // One pixel at the XP bar's own height, thicker on taller bars. Too small a bar has none.
        int border = width >= 3 && height >= 3
                ? Math.min(Math.max(1, Math.round(height / (float) BAR_HEIGHT)), (Math.min(width, height) - 1) / 2)
                : 0;
        int left = x + border;
        int right = x + width - border;
        int top = y + border;
        int bottom = y + height - border;
        int fillEnd = left + Math.round((right - left) * element.filled());

        if (border > 0) {
            int outline = shade(color, 0.12f);
            graphics.fill(left, y, right, top, outline);
            graphics.fill(left, bottom, right, y + height, outline);
            graphics.fill(x, top, left, bottom, outline);
            graphics.fill(right, top, x + width, bottom, outline);
        }

        // Top, middle and bottom bands of the body.
        int band = (bottom - top) / 3;
        drawBand(graphics, left, fillEnd, right, top, top + band, shade(color, 0.76f), shade(color, 0.22f));
        drawBand(graphics, left, fillEnd, right, top + band, bottom - band, shade(color, 1.0f), shade(color, 0.15f));
        drawBand(graphics, left, fillEnd, right, bottom - band, bottom, shade(color, 0.54f), shade(color, 0.22f));

        int sectionWidth = (right - left) / element.sections();
        if (sectionWidth < 2) {
            return; // Too narrow for notches: they would cover the whole bar.
        }
        int notch = sectionWidth >= 3 * border ? Math.max(1, border) : 1;
        for (int section = 1; section < element.sections(); section++) {
            int start = left + Math.round((right - left) * (float) section / element.sections()) - notch / 2;
            graphics.fill(start, top, start + notch, bottom, shade(color, start < fillEnd ? 0.3f : 0.08f));
        }
    }

    // One row of the body: lit up to fillEnd, empty from there.
    private static void drawBand(GuiGraphicsExtractor graphics, int left, int fillEnd, int right, int top,
                                 int bottom, int lit, int empty) {
        if (bottom <= top) {
            return;
        }
        if (fillEnd > left) {
            graphics.fill(left, top, fillEnd, bottom, lit);
        }
        if (fillEnd < right) {
            graphics.fill(fillEnd, top, right, bottom, empty);
        }
    }

    private void drawImage(GuiGraphicsExtractor graphics, Hud.Element element) {
        if (element.texture() == null) {
            return;
        }
        images.computeIfAbsent(element.texture(), HudDisplay::read).ifPresent(image -> {
            int width = scaled(element.width() > 0 ? element.width() : image.width(), element.scaleW());
            int height = scaled(element.height() > 0 ? element.height() : image.height(), element.scaleH());
            // The whole texture, stretched to width x height.
            graphics.blit(GuiPipeline.TEXTURED, image.texture(), x(graphics, element, width),
                    y(graphics, element, height), 0.0f, 0.0f, width, height, image.width(), image.height(),
                    image.width(), image.height(), 0xFF000000 | element.color());
        });
    }

    private static int scaled(int size, float scale) {
        return Math.max(1, Math.round(size * scale));
    }

    private static void drawText(GuiGraphicsExtractor graphics, Hud.Element element) {
        Font font = Minecraft.getInstance().font;
        float base = element.height() > 0 ? (float) element.height() / font.lineHeight : 1.0f;
        float scaleX = base * element.scaleW();
        float scaleY = base * element.scaleH();
        int x = x(graphics, element, Math.round(font.width(element.text()) * scaleX));
        int y = y(graphics, element, Math.round(font.lineHeight * scaleY));
        graphics.pose().pushMatrix();
        graphics.pose().translate(x, y);
        graphics.pose().scale(scaleX, scaleY);
        graphics.text(font, element.text(), 0, 0, 0xFF000000 | element.color());
        graphics.pose().popMatrix();
    }

    private static int x(GuiGraphicsExtractor graphics, Hud.Element element, int width) {
        return Math.round((graphics.guiWidth() - width) * element.anchor().horizontal()) + element.x();
    }

    private static int y(GuiGraphicsExtractor graphics, Hud.Element element, int height) {
        return Math.round((graphics.guiHeight() - height) * element.anchor().vertical()) + element.y();
    }

    // The color at this brightness, opaque.
    private static int shade(int rgb, float brightness) {
        int r = Math.round(((rgb >> 16) & 0xFF) * brightness);
        int g = Math.round(((rgb >> 8) & 0xFF) * brightness);
        int b = Math.round((rgb & 0xFF) * brightness);
        return 0xFF000000 | (r << 16) | (g << 8) | b;
    }

    private static Optional<Image> read(Identifier id) {
        Identifier texture = Identifier.fromNamespaceAndPath(id.getNamespace(), DIRECTORY + id.getPath() + ".png");
        Optional<Resource> resource = Minecraft.getInstance().getResourceManager().getResource(texture);
        if (resource.isEmpty()) {
            LOGGER.warn("animationlib: no HUD image {} (expected at assets/{}/{})",
                    id, texture.getNamespace(), texture.getPath());
            return Optional.empty();
        }
        try (InputStream stream = resource.get().open(); NativeImage pixels = NativeImage.read(stream)) {
            return Optional.of(new Image(texture, pixels.getWidth(), pixels.getHeight()));
        } catch (IOException e) {
            LOGGER.warn("animationlib: could not read HUD image {}", texture, e);
            return Optional.empty();
        }
    }

    @Override
    public Identifier getFabricId() {
        return ID;
    }

    @Override
    public void onResourceManagerReload(ResourceManager manager) {
        images.clear();
    }
}
