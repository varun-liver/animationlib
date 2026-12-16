package com.animationlib.impl.net;

import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;

/** Clientbound: remove the HUD element {@code id}, or all of them if it is {@code ""}. */
public record HudRemovePayload(String id) implements CustomPacketPayload {
    public static final Type<HudRemovePayload> TYPE =
            new Type<>(Identifier.fromNamespaceAndPath("animationlib", "hud_remove"));

    public static final StreamCodec<ByteBuf, HudRemovePayload> CODEC =
            ByteBufCodecs.STRING_UTF8.map(HudRemovePayload::new, HudRemovePayload::id);

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
