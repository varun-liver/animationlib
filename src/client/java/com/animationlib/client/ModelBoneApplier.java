package com.animationlib.client;

import com.animationlib.api.Vec3f;
import com.animationlib.impl.AnimationPlayerImpl;
import net.fabricmc.fabric.api.client.rendering.v1.FabricRenderState;
import net.minecraft.client.model.Model;
import net.minecraft.client.model.geom.ModelPart;
import org.joml.Vector3f;

/**
 * Applies whichever animation is playing on the entity a render state belongs to onto a model's
 * parts, by name: the same thing HumanoidModelMixin and QuadrupedModelMixin do for their model
 * classes, shared so a model that only needs a hook in the right place doesn't repeat it. The
 * {@code camera} bone is skipped here and handled by CameraMixin, and the {@code item} bones by
 * ItemBoneApplier.
 */
public final class ModelBoneApplier {
    private ModelBoneApplier() {
    }

    /** Call at the very end of the model's {@code setupAnim}, after it has set its own pose. */
    public static void apply(Model<?> model, Object state, String modelName) {
        Integer entityId = ((FabricRenderState) state).getData(RenderStateEntityId.KEY);
        // Handed off to ModelMixin, which captures this same model instance's render-time bone
        // positions for Animation#cameraFollowsEntity moments later, once renderToBuffer runs.
        BoneLookAt.beginModel(entityId);
        if (entityId == null) {
            return;
        }

        ModelPart root = model.root();
        AnimationPlayerImpl.sample(entityId).ifPresent(sample ->
                sample.data().bones().keySet().forEach(bone -> {
                    if (bone.equals("camera") || bone.equals("item")
                            || bone.equals("item_left") || bone.equals("item_right")) {
                        return;
                    }
                    ModelPart part = ModelBones.find(root, bone);
                    if (part != null) {
                        applyBone(part, sample, bone);
                    } else {
                        MissingBoneWarnings.warnOnce(entityId, bone, modelName);
                    }
                }));

        // Bones moved and rotated with Animation.Animate, on top of whatever the animation does.
        BoneMoves.moves(entityId).forEach((bone, offset) -> {
            ModelPart part = ModelBones.find(root, bone);
            if (part != null) {
                part.offsetPos(new Vector3f(offset.x(), offset.y(), offset.z()));
            }
        });
        BoneMoves.rotations(entityId).forEach((bone, degrees) -> {
            ModelPart part = ModelBones.find(root, bone);
            if (part != null) {
                part.offsetRotation(new Vector3f((float) Math.toRadians(degrees.x()),
                        (float) Math.toRadians(degrees.y()), (float) Math.toRadians(degrees.z())));
            }
        });
    }

    private static void applyBone(ModelPart part, AnimationPlayerImpl.Sample sample, String bone) {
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
