package com.animationlib.mixin.client;

import com.animationlib.api.Vec3f;
import com.animationlib.client.BoneLookAt;
import com.animationlib.client.BoneMoves;
import com.animationlib.client.MissingBoneWarnings;
import com.animationlib.client.ModelBones;
import com.animationlib.client.RenderStateEntityId;
import com.animationlib.impl.AnimationPlayerImpl;
import net.fabricmc.fabric.api.client.rendering.v1.FabricRenderState;
import net.minecraft.client.model.Model;
import net.minecraft.client.model.QuadrupedModel;
import net.minecraft.client.model.animal.turtle.TurtleModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.renderer.entity.state.LivingEntityRenderState;
import org.joml.Vector3f;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

// Targets QuadrupedModel rather than PigModel specifically: pigs and other four-legged mobs that
// don't override setupAnim render through this same shared model class, so this covers all of
// them for free, the same way HumanoidModelMixin covers humanoid-shaped mobs.
@Mixin(QuadrupedModel.class)
abstract class QuadrupedModelMixin<T extends LivingEntityRenderState> {
    @Inject(method = "setupAnim(Lnet/minecraft/client/renderer/entity/state/LivingEntityRenderState;)V", at = @At("TAIL"))
    private void animationlib$applyAnimation(T state, CallbackInfo ci) {
        // The turtle overrides setupAnim and reapplies its pose after this runs; it has its own mixin.
        if ((Object) this instanceof TurtleModel) {
            return;
        }

        Integer entityId = ((FabricRenderState) state).getData(RenderStateEntityId.KEY);
        BoneLookAt.beginModel(entityId);
        if (entityId == null) {
            return;
        }

        ModelPart root = ((Model<?>) (Object) this).root();
        AnimationPlayerImpl.sample(entityId).ifPresent(sample ->
                sample.data().bones().keySet().forEach(bone -> {
                    if (bone.equals("camera") || bone.equals("item")
                            || bone.equals("item_left") || bone.equals("item_right")) {
                        return;
                    }
                    ModelPart part = ModelBones.find(root, bone);
                    if (part != null) {
                        animationlib$applyBone(part, sample, bone);
                    } else {
                        MissingBoneWarnings.warnOnce(entityId, bone, "QuadrupedModel");
                    }
                }));
        BoneMoves.applyTo(root, entityId);
    }

    private static void animationlib$applyBone(ModelPart part, AnimationPlayerImpl.Sample sample, String bone) {
        Vec3f rotation = sample.rotation(bone);
        if (rotation != null) {
            part.offsetRotation(new Vector3f(
                    (float) Math.toRadians(rotation.x()),
                    (float) Math.toRadians(rotation.y()),
                    (float) Math.toRadians(rotation.z())
            ));
        }

        Vec3f position = sample.position(bone);
        if (position != null) {
            part.offsetPos(new Vector3f(position.x(), position.y(), position.z()));
        }

        Vec3f scale = sample.scale(bone);
        if (scale != null) {
            // offsetScale adds to the part's existing scale (default 1.0), so a channel value of
            // 1.0 (unchanged) must offset by 0.
            part.offsetScale(new Vector3f(scale.x() - 1f, scale.y() - 1f, scale.z() - 1f));
        }
    }
}
