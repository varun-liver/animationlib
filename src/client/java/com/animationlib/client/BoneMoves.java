package com.animationlib.client;

import com.animationlib.api.Vec3f;
import net.minecraft.client.model.geom.ModelPart;
import org.joml.Vector3f;

import java.util.HashMap;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * The offsets set by {@code Animation.Animate.move} and {@code rotate}, by entity id then bone
 * name.
 */
public final class BoneMoves {
    private static final Vec3f ZERO = new Vec3f(0f, 0f, 0f);

    // A move heading for "to", started at "start" (System.nanoTime) from "from".
    private record Move(Vec3f from, Vec3f to, long start, long duration) {
        boolean done(long now) {
            return duration <= 0 || now - start >= duration;
        }

        Vec3f at(long now) {
            if (done(now)) {
                return to;
            }
            float t = (now - start) / (float) duration;
            return new Vec3f(from.x() + (to.x() - from.x()) * t, from.y() + (to.y() - from.y()) * t,
                    from.z() + (to.z() - from.z()) * t);
        }
    }

    private static final Map<Integer, Map<String, Move>> MOVES = new ConcurrentHashMap<>();
    private static final Map<Integer, Map<String, Move>> ROTATIONS = new ConcurrentHashMap<>();

    private BoneMoves() {
    }

    /** Slides the bone to {@code target} over {@code seconds}, from wherever it is now. */
    static void setMove(int entityId, String bone, Vec3f target, float seconds) {
        set(MOVES, entityId, bone, target, seconds);
    }

    /** Turns the bone to {@code degrees} over {@code seconds}, from wherever it is now. */
    static void setRotation(int entityId, String bone, Vec3f degrees, float seconds) {
        set(ROTATIONS, entityId, bone, degrees, seconds);
    }

    private static void set(Map<Integer, Map<String, Move>> all, int entityId, String bone, Vec3f target,
                            float seconds) {
        long now = System.nanoTime();
        Map<String, Move> bones = all.computeIfAbsent(entityId, id -> new ConcurrentHashMap<>());
        Move old = bones.get(bone);
        Vec3f from = old != null ? old.at(now) : ZERO;
        bones.put(bone, new Move(from, target, now, Math.round(seconds * 1.0e9f)));
    }

    /** Where each bone is right now. One that has arrived back at (0, 0, 0) is forgotten. */
    private static Map<String, Vec3f> current(Map<Integer, Map<String, Move>> all, int entityId) {
        Map<String, Move> bones = all.get(entityId);
        if (bones == null) {
            return Map.of();
        }
        long now = System.nanoTime();
        Map<String, Vec3f> positions = new HashMap<>();
        bones.forEach((bone, move) -> {
            Vec3f at = move.at(now);
            if (move.done(now) && at.x() == 0f && at.y() == 0f && at.z() == 0f) {
                bones.remove(bone, move);
            } else {
                positions.put(bone, at);
            }
        });
        if (bones.isEmpty()) {
            all.remove(entityId, bones);
        }
        return positions;
    }

    /**
     * Puts what {@code Animation.Animate.move} and {@code rotate} set for this entity onto the
     * model's parts, on top of whatever pose they have. Call it at the end of {@code setupAnim},
     * after any animation has been applied.
     */
    public static void applyTo(ModelPart root, int entityId) {
        current(MOVES, entityId).forEach((bone, offset) -> {
            ModelPart part = ModelBones.find(root, bone);
            if (part != null) {
                part.offsetPos(new Vector3f(offset.x(), offset.y(), offset.z()));
            }
        });
        current(ROTATIONS, entityId).forEach((bone, degrees) -> {
            ModelPart part = ModelBones.find(root, bone);
            if (part != null) {
                part.offsetRotation(new Vector3f((float) Math.toRadians(degrees.x()),
                        (float) Math.toRadians(degrees.y()), (float) Math.toRadians(degrees.z())));
            }
        });
    }

    static void clear() {
        MOVES.clear();
        ROTATIONS.clear();
    }
}
