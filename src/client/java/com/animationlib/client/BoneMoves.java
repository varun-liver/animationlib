package com.animationlib.client;

import com.animationlib.api.Vec3f;

import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * The offsets set by {@code Animation.Animate.move} and {@code rotate}, by entity id then bone
 * name.
 */
final class BoneMoves {
    private static final Map<Integer, Map<String, Vec3f>> MOVES = new ConcurrentHashMap<>();
    private static final Map<Integer, Map<String, Vec3f>> ROTATIONS = new ConcurrentHashMap<>();

    private BoneMoves() {
    }

    static void setMove(int entityId, String bone, Vec3f offset) {
        set(MOVES, entityId, bone, offset);
    }

    static void setRotation(int entityId, String bone, Vec3f degrees) {
        set(ROTATIONS, entityId, bone, degrees);
    }

    // Setting (0, 0, 0) puts the bone back, so that forgets it.
    private static void set(Map<Integer, Map<String, Vec3f>> all, int entityId, String bone, Vec3f value) {
        if (value.x() == 0f && value.y() == 0f && value.z() == 0f) {
            all.computeIfPresent(entityId, (id, bones) -> {
                bones.remove(bone);
                return bones.isEmpty() ? null : bones;
            });
        } else {
            all.computeIfAbsent(entityId, id -> new ConcurrentHashMap<>()).put(bone, value);
        }
    }

    static Map<String, Vec3f> moves(int entityId) {
        return MOVES.getOrDefault(entityId, Map.of());
    }

    static Map<String, Vec3f> rotations(int entityId) {
        return ROTATIONS.getOrDefault(entityId, Map.of());
    }

    static void clear() {
        MOVES.clear();
        ROTATIONS.clear();
    }
}
