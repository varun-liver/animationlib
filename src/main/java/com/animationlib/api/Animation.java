package com.animationlib.api;

import com.animationlib.impl.net.BoneMovePayload;
import com.animationlib.impl.net.BoneRotatePayload;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.item.Item;

import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

/**
 * A named, reusable handle to an animation resource: configured once, then played as often as you
 * like.
 *
 * <p>Drop the animation file in {@code resources/assets/<modid>/animationlib/animations/} (see
 * {@link AnimationRegistry} for the supported formats and how ids are derived from them), then
 * declare a handle for it and set up whatever options it needs:
 * <pre>{@code
 * public final class Example {
 *     public static final Animation ANIMATION = Animation.init("modid:animation")
 *             .cameraFollowsPlayer("right_arm")
 *             .forceThirdPerson(true);
 * }
 *
 * ...
 *
 * Example.ANIMATION.play(player);
 * }</pre>
 *
 * <p>Every option setter returns {@code this}, so they can either chain as above or stand on their
 * own ({@code Example.ANIMATION.forceThirdPerson(true);}) — including later, to reconfigure a
 * handle between plays.
 *
 * <p>Plays on any entity, as long as its bones (e.g. {@code left_arm}) match names actually present
 * on that entity's model. Works on either the logical client (only meaningful for the client's own
 * player) or the logical server (any entity).
 */
public final class Animation {
    /** The last inventory slot {@link #itemNum} can pick: 0-8 is the hotbar, 9-35 the rest. */
    public static final int MAX_ITEM_NUM = 35;

    /** Things to do to an entity's model, with or without an animation playing. */
    public static final class Animate {
        private Animate() {
        }

        /**
         * Moves {@code bone} of {@code entity}'s model by ({@code x}, {@code y}, {@code z}), in the
         * same units as an animation's {@code position} channel, on top of any animation playing
         * and until it's moved again. Moving it by (0, 0, 0) puts it back. The bone is matched by
         * name against the entity's model like an animation's bones, so a name the model lacks
         * does nothing.
         *
         * <p>Call this on the logical server: everyone tracking {@code entity} (and the entity
         * itself, if it's a player) sees the move. Not saved: it's forgotten when a player leaves
         * the world.
         *
         * @throws IllegalStateException if called on the logical client
         */
        public static void move(Entity entity, String bone, float x, float y, float z) {
            move(entity, bone, x, y, z, 0.0f);
        }

        /**
         * Like {@link #move(Entity, String, float, float, float)}, but slides the bone there over
         * {@code seconds}, in a straight line from wherever it is now. Moving it again before it
         * arrives starts from where it had got to. 0 or less moves it at once.
         *
         * <p>In the model's own axes, so a positive {@code y} moves the bone down and a negative
         * one up.
         *
         * @throws IllegalStateException if called on the logical client
         */
        public static void move(Entity entity, String bone, float x, float y, float z, float seconds) {
            if (entity.level().isClientSide()) {
                throw new IllegalStateException("Animation.Animate.move must be called on the server");
            }
            AnimationPlayer.broadcast(entity,
                    new BoneMovePayload(entity.getId(), bone, x, y, z, Math.max(0.0f, seconds)));
        }

        /**
         * Turns {@code bone} of {@code entity}'s model by ({@code x}, {@code y}, {@code z})
         * degrees, on top of any animation playing and until it's rotated again. Rotating it by
         * (0, 0, 0) puts it back. Otherwise works like {@link #move}: call it on the logical
         * server, the bone is matched by name, and it isn't saved.
         *
         * @throws IllegalStateException if called on the logical client
         */
        public static void rotate(Entity entity, String bone, float x, float y, float z) {
            rotate(entity, bone, x, y, z, 0.0f);
        }

        /**
         * Like {@link #rotate(Entity, String, float, float, float)}, but turns the bone over
         * {@code seconds}, steadily, from the angle it's at now. Rotating it again before it
         * arrives starts from where it had got to. 0 or less turns it at once.
         *
         * @throws IllegalStateException if called on the logical client
         */
        public static void rotate(Entity entity, String bone, float x, float y, float z, float seconds) {
            if (entity.level().isClientSide()) {
                throw new IllegalStateException("Animation.Animate.rotate must be called on the server");
            }
            AnimationPlayer.broadcast(entity,
                    new BoneRotatePayload(entity.getId(), bone, x, y, z, Math.max(0.0f, seconds)));
        }
    }

    private final Identifier id;

    // Which entity's bone the camera should look at: an explicit one (cameraFollowsEntity), or
    // whichever entity this animation is played on (cameraFollowsPlayer), or neither.
    private Entity cameraFollowEntity;
    private boolean cameraFollowsPlayedEntity;
    private String cameraFollowBone;

    private boolean forceThirdPerson;
    private boolean hideInventory;
    private Identifier item;
    private Integer itemNum;

    // Every handle made through init(), by id (the latest one wins), so /animation can play an
    // animation with the options its handle was configured with.
    private static final Map<Identifier, Animation> HANDLES = new ConcurrentHashMap<>();

    private Animation(Identifier id) {
        this.id = id;
    }

    public static Animation init(Identifier id) {
        Animation animation = new Animation(id);
        HANDLES.put(id, animation);
        return animation;
    }

    /**
     * The handle most recently created with {@code init} for {@code id}, if any. A handle only
     * exists once the class declaring it has been loaded.
     */
    public static Optional<Animation> registered(Identifier id) {
        return Optional.ofNullable(HANDLES.get(id));
    }

    /** The ids of every handle created so far with {@code init}. */
    public static Set<Identifier> registeredIds() {
        return Set.copyOf(HANDLES.keySet());
    }

    /**
     * A new handle with the same id and options, that isn't registered: changing it leaves this
     * one (and what {@link #registered} returns) untouched.
     */
    public Animation copy() {
        Animation copy = new Animation(id);
        copy.cameraFollowEntity = cameraFollowEntity;
        copy.cameraFollowsPlayedEntity = cameraFollowsPlayedEntity;
        copy.cameraFollowBone = cameraFollowBone;
        copy.forceThirdPerson = forceThirdPerson;
        copy.hideInventory = hideInventory;
        copy.item = item;
        copy.itemNum = itemNum;
        return copy;
    }

    public static Animation init(String namespace, String path) {
        return init(Identifier.fromNamespaceAndPath(namespace, path));
    }

    public static Animation init(String id) {
        return init(Identifier.parse(id));
    }

    /**
     * While this animation plays, locks the camera onto {@code bone} of the entity it's being
     * played on, instead of onto this animation's own {@code camera} bone, if any. Since the
     * camera only ever follows the viewing client's own player, that entity is the player
     * whenever this does anything at all — which is what lets it be configured up front, with no
     * entity in hand.
     *
     * <p>This animation's own {@code camera} bone position still applies on top, and mouse look is
     * frozen for the duration, like a cutscene. Pass {@code null} to clear the target and go back
     * to the default behavior (this animation's own {@code camera} bone, if any).
     */
    public Animation cameraFollowsPlayer(String bone) {
        this.cameraFollowEntity = null;
        this.cameraFollowsPlayedEntity = bone != null;
        this.cameraFollowBone = bone;
        return this;
    }

    /**
     * Like {@link #cameraFollowsPlayer}, but aims the camera at {@code bone} of some other
     * {@code entity} entirely, which doesn't need to be the one this animation is played on.
     *
     * <p>{@code entity} only has visible rotation data for {@code bone} at a given moment if it's
     * itself currently playing some animation that animates that bone; if not, this falls back to
     * this animation's own {@code camera} bone rotation, if it has one.
     *
     * <p>Pass {@code null} for both arguments to clear the target.
     */
    public Animation cameraFollowsEntity(Entity entity, String bone) {
        this.cameraFollowEntity = entity;
        this.cameraFollowsPlayedEntity = false;
        this.cameraFollowBone = bone;
        return this;
    }
    /**
     * When {@code true}, playing this animation forces the client into third-person view for its
     * duration, restoring whatever camera type was active before once it stops. Defaults to
     * {@code false}.
     */
    public Animation forceThirdPerson(boolean force) {
        this.forceThirdPerson = force;
        return this;
    }


    /**
     * When {@code true}, playing this animation hides the player's inventory for its duration: the
     * inventory screen can't be opened (and is closed if already open), and the hotbar is not
     * drawn, nor are the health, hunger, armor and XP bars around it. Defaults to {@code false}.
     */
    public Animation hideInventory(boolean hide) {
        this.hideInventory = hide;
        return this;
    }

    /**
     * While this animation plays, the animated entity's main hand shows this item instead of
     * whatever it's really holding (or nothing). Animate it with the {@code item},
     * {@code item_left} and {@code item_right} bones. Takes the item's id, e.g.
     * {@code "minecraft:diamond_sword"}; pass {@code null} to go back to the animation's own
     * {@code item} field, if any. Purely visual: the entity's real inventory is untouched.
     */
    public Animation item(Identifier item) {
        this.item = item;
        return this;
    }

    /** @throws InvalidAnimationException if {@code item} isn't a valid id */
    public Animation item(String item) {
        if (item == null) {
            return item((Identifier) null);
        }
        Identifier parsed = Identifier.tryParse(item);
        if (parsed == null) {
            throw new InvalidAnimationException("Invalid item id \"" + item + "\" for animation " + id);
        }
        return item(parsed);
    }

    public Animation item(Item item) {
        return item(BuiltInRegistries.ITEM.getKey(item));
    }

    /**
     * Like {@link #item}, but picks the item from the played-on player's inventory: {@code slot}
     * 0-8 is the hotbar, 9-35 the rest of the inventory. The slot is read when the animation
     * starts (later changes to it aren't followed), and only works on players. An explicit
     * {@link #item} wins over this; an empty slot leaves the real held item shown. Pass a
     * negative number to clear it and go back to the animation's own {@code item_num} field.
     *
     * @throws InvalidAnimationException if {@code slot} is above 35
     */
    public Animation itemNum(int slot) {
        if (slot > MAX_ITEM_NUM) {
            throw new InvalidAnimationException("item_num " + slot + " is out of range (0-" + MAX_ITEM_NUM
                    + ") for animation " + id);
        }
        this.itemNum = slot < 0 ? null : slot;
        return this;
    }

    public Identifier id() {
        return id;
    }

    public void play(Entity entity) {
        AnimationPlayer.play(entity, id, cameraFollowId(entity), cameraFollowBone, forceThirdPerson,
                hideInventory, null, item, itemNum);
    }

    public void stop(Entity entity) {
        AnimationPlayer.stop(entity);
    }

    public boolean isPlaying(Entity entity) {
        return AnimationPlayer.isPlaying(entity, id);
    }

    private Integer cameraFollowId(Entity playedOn) {
        if (cameraFollowEntity != null) {
            return cameraFollowEntity.getId();
        }
        return cameraFollowsPlayedEntity ? playedOn.getId() : null;
    }
}
