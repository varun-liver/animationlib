package com.animationlib.impl.net;

import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;

/**
 * Clientbound: slide {@code bone} of the entity {@code entityId} to (x, y, z) over {@code seconds}
 * (0 for at once), replacing any earlier move.
 */
public record BoneMovePayload(int entityId, String bone, float x, float y, float z, float seconds)
        implements CustomPacketPayload {
    public static final Type<BoneMovePayload> TYPE =
            new Type<>(Identifier.fromNamespaceAndPath("animationlib", "bone_move"));

    public static final StreamCodec<ByteBuf, BoneMovePayload> CODEC = StreamCodec.composite(
            ByteBufCodecs.VAR_INT, BoneMovePayload::entityId,
            ByteBufCodecs.STRING_UTF8, BoneMovePayload::bone,
            ByteBufCodecs.FLOAT, BoneMovePayload::x,
            ByteBufCodecs.FLOAT, BoneMovePayload::y,
            ByteBufCodecs.FLOAT, BoneMovePayload::z,
            ByteBufCodecs.FLOAT, BoneMovePayload::seconds,
            BoneMovePayload::new
    );

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
