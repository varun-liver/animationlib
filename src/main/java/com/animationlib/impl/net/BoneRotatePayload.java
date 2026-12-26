package com.animationlib.impl.net;

import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;

/** Clientbound: rotate {@code bone} of the entity {@code entityId} by (x, y, z) degrees, replacing any earlier rotation. */
public record BoneRotatePayload(int entityId, String bone, float x, float y, float z) implements CustomPacketPayload {
    public static final Type<BoneRotatePayload> TYPE =
            new Type<>(Identifier.fromNamespaceAndPath("animationlib", "bone_rotate"));

    public static final StreamCodec<ByteBuf, BoneRotatePayload> CODEC = StreamCodec.composite(
            ByteBufCodecs.VAR_INT, BoneRotatePayload::entityId,
            ByteBufCodecs.STRING_UTF8, BoneRotatePayload::bone,
            ByteBufCodecs.FLOAT, BoneRotatePayload::x,
            ByteBufCodecs.FLOAT, BoneRotatePayload::y,
            ByteBufCodecs.FLOAT, BoneRotatePayload::z,
            BoneRotatePayload::new
    );

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
