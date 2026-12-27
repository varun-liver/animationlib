package com.animationlib.client;

import com.animationlib.impl.AnimationLoader;
import com.animationlib.impl.AnimationPlayerImpl;
import com.animationlib.impl.LocalAudio;
import com.animationlib.api.Vec3f;
import com.animationlib.impl.net.BoneMovePayload;
import com.animationlib.impl.net.BoneRotatePayload;
import com.animationlib.impl.net.BossBarImagePayload;
import com.animationlib.impl.net.PlayAnimationPayload;
import com.animationlib.impl.net.StopAnimationPayload;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.fabricmc.fabric.api.resource.ResourceManagerHelper;
import net.minecraft.resources.Identifier;
import net.minecraft.server.packs.PackType;

public class AnimationlibClient implements ClientModInitializer {

    @Override
    public void onInitializeClient() {
        ResourceManagerHelper.get(PackType.CLIENT_RESOURCES).registerReloadListener(AnimationLoader.INSTANCE);
        ResourceManagerHelper.get(PackType.CLIENT_RESOURCES).registerReloadListener(BossBarImages.INSTANCE);

        AnimationPlayerImpl.setClientSender(ClientPlayNetworking::send);
        ActionBarDisplay.init();
        ResourceManagerHelper.get(PackType.CLIENT_RESOURCES).registerReloadListener(HudDisplay.INSTANCE);
        HudDisplay.INSTANCE.init();

        KeyPressWatcher.init();
        AnimationSounds.init();
        LocalAudio.setHandlers(AnimationSounds::playLocal, AnimationSounds::stopLocal);

        ClientPlayNetworking.registerGlobalReceiver(PlayAnimationPayload.TYPE, (payload, context) -> {
            AnimationPlayerImpl.play(payload.entityId(), payload.animationId(),
                    payload.resolvedCameraFollowEntityId(), payload.resolvedCameraFollowBone(),
                    payload.forceThirdPerson(), payload.hideInventory(), payload.resolvedItem());
            // An explicit sound from AudioTrack wins over the animation's own "sound" field.
            Identifier sound = payload.resolvedSound();
            if (sound == null) {
                sound = AnimationLoader.get(payload.animationId())
                        .map(data -> data.sound() != null ? Identifier.tryParse(data.sound()) : null)
                        .orElse(null);
            }
            if (sound != null) {
                AnimationSounds.play(payload.entityId(), sound);
            }
        });
        ClientPlayNetworking.registerGlobalReceiver(BossBarImagePayload.TYPE, (payload, context) ->
                BossBarImages.set(payload.barId(), payload.resolvedImage(), payload.rgb()));
        ClientPlayConnectionEvents.DISCONNECT.register((handler, client) -> BossBarImages.clear());
        ClientPlayNetworking.registerGlobalReceiver(BoneMovePayload.TYPE, (payload, context) ->
                BoneMoves.setMove(payload.entityId(), payload.bone(), new Vec3f(payload.x(), payload.y(), payload.z()),
                        payload.seconds()));
        ClientPlayNetworking.registerGlobalReceiver(BoneRotatePayload.TYPE, (payload, context) ->
                BoneMoves.setRotation(payload.entityId(), payload.bone(),
                        new Vec3f(payload.x(), payload.y(), payload.z()), payload.seconds()));
        ClientPlayConnectionEvents.DISCONNECT.register((handler, client) -> BoneMoves.clear());
        ClientPlayNetworking.registerGlobalReceiver(StopAnimationPayload.TYPE, (payload, context) -> {
            AnimationPlayerImpl.stop(payload.entityId());
            AnimationSounds.stop(payload.entityId());
        });
    }
}
