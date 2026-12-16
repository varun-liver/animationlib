package com.animationlib.impl.net;

import com.animationlib.api.Hud;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;

/** Clientbound: add the HUD element {@code id}, or replace it. */
public record HudShowPayload(String id, Hud.Element element) implements CustomPacketPayload {
    public static final Type<HudShowPayload> TYPE =
            new Type<>(Identifier.fromNamespaceAndPath("animationlib", "hud_show"));

    public static final StreamCodec<FriendlyByteBuf, HudShowPayload> CODEC =
            CustomPacketPayload.codec(HudShowPayload::write, HudShowPayload::read);

    private static HudShowPayload read(FriendlyByteBuf buf) {
        String id = buf.readUtf();
        Hud.Type type = Hud.Type.valueOf(buf.readUtf());
        Hud.Anchor anchor = Hud.Anchor.valueOf(buf.readUtf());
        int x = buf.readInt();
        int y = buf.readInt();
        int width = buf.readInt();
        int height = buf.readInt();
        int color = buf.readInt();
        String texture = buf.readUtf();
        String text = buf.readUtf();
        float filled = buf.readFloat();
        int sections = buf.readInt();
        float scaleW = buf.readFloat();
        float scaleH = buf.readFloat();
        return new HudShowPayload(id, new Hud.Element(type, anchor, x, y, width, height, color,
                texture.isEmpty() ? null : Identifier.tryParse(texture), text, filled, sections, scaleW, scaleH));
    }

    private void write(FriendlyByteBuf buf) {
        buf.writeUtf(id);
        buf.writeUtf(element.type().name());
        buf.writeUtf(element.anchor().name());
        buf.writeInt(element.x());
        buf.writeInt(element.y());
        buf.writeInt(element.width());
        buf.writeInt(element.height());
        buf.writeInt(element.color());
        buf.writeUtf(element.texture() != null ? element.texture().toString() : "");
        buf.writeUtf(element.text());
        buf.writeFloat(element.filled());
        buf.writeInt(element.sections());
        buf.writeFloat(element.scaleW());
        buf.writeFloat(element.scaleH());
    }

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
