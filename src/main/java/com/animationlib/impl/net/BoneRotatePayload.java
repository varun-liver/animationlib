package com.animationlib.impl.net;

import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;

/**
 * Clientbound: turn {@code bone} of the entity {@code entityId} to (x, y, z) degrees over
 * {@code seconds} (0 for at once), replacing any earlier rotation.
 */
public record BoneRotatePayload(int entityId, String bone, float x, float y, float z, float seconds)
        implements CustomPacketPayload {
    public static final Type<BoneRotatePayload> TYPE =
            new Type<>(Identifier.fromNamespaceAndPath("animationlib", "bone_rotate"));

    public static final StreamCodec<ByteBuf, BoneRotatePayload> CODEC = StreamCodec.composite(
            ByteBufCodecs.VAR_INT, BoneRotatePayload::entityId,
            ByteBufCodecs.STRING_UTF8, BoneRotatePayload::bone,
            ByteBufCodecs.FLOAT, BoneRotatePayload::x,
            ByteBufCodecs.FLOAT, BoneRotatePayload::y,
            ByteBufCodecs.FLOAT, BoneRotatePayload::z,
            ByteBufCodecs.FLOAT, BoneRotatePayload::seconds,
            BoneRotatePayload::new
    );

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
