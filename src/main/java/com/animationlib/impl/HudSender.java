package com.animationlib.impl;

import com.animationlib.api.Hud;
import com.animationlib.impl.net.HudRemovePayload;
import com.animationlib.impl.net.HudShowPayload;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.server.level.ServerPlayer;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;
import java.util.function.UnaryOperator;

/** Remembers what each player's HUD shows, so it can be edited, and sends the changes. */
public final class HudSender {
    private record Entry(ServerPlayer player, Map<String, Hud.Element> elements) {
    }

    // By player uuid. Only touched on the server thread.
    private static final Map<UUID, Entry> PLAYERS = new HashMap<>();

    private HudSender() {
    }

    public static void init() {
        // The client forgets its elements on disconnect, so this does too.
        ServerPlayConnectionEvents.DISCONNECT.register((handler, server) ->
                PLAYERS.remove(handler.player.getUUID()));
        ServerLifecycleEvents.SERVER_STOPPED.register(server -> PLAYERS.clear());
    }

    /** The ids in use by any player. */
    public static Set<String> ids() {
        Set<String> ids = new java.util.TreeSet<>();
        PLAYERS.values().forEach(entry -> ids.addAll(entry.elements().keySet()));
        return ids;
    }

    public static void add(ServerPlayer player, String id, Hud.Element element) {
        // "" is how the network says "all of them", so it can't name one element.
        if (id == null || id.isEmpty()) {
            throw new IllegalArgumentException("id must not be empty");
        }
        check(element);
        Map<String, Hud.Element> elements = PLAYERS.containsKey(player.getUUID())
                ? PLAYERS.get(player.getUUID()).elements() : new LinkedHashMap<>();
        elements.put(id, element);
        // Stored with the newest player object, which changes on respawn.
        PLAYERS.put(player.getUUID(), new Entry(player, elements));
        send(player, id, element);
    }

    public static boolean edit(ServerPlayer player, String id, UnaryOperator<Hud.Element> change) {
        Entry entry = PLAYERS.get(player.getUUID());
        Hud.Element old = entry != null ? entry.elements().get(id) : null;
        if (old == null) {
            return false;
        }
        add(player, id, change.apply(old));
        return true;
    }

    public static boolean edit(String id, UnaryOperator<Hud.Element> change) {
        boolean found = false;
        for (ServerPlayer player : players()) {
            found |= edit(player, id, change);
        }
        return found;
    }

    public static boolean remove(ServerPlayer player, String id) {
        Entry entry = PLAYERS.get(player.getUUID());
        if (entry == null || entry.elements().remove(id) == null) {
            return false;
        }
        sendRemove(player, id);
        return true;
    }

    public static boolean remove(String id) {
        boolean found = false;
        for (ServerPlayer player : players()) {
            found |= remove(player, id);
        }
        return found;
    }

    public static void clear(ServerPlayer player) {
        PLAYERS.remove(player.getUUID());
        sendRemove(player, "");
    }

    private static List<ServerPlayer> players() {
        List<ServerPlayer> players = new ArrayList<>();
        PLAYERS.values().forEach(entry -> players.add(entry.player()));
        // The stored object is stale after a respawn; look up the current one.
        players.replaceAll(player -> {
            ServerPlayer current = player.level().getServer().getPlayerList().getPlayer(player.getUUID());
            return current != null ? current : player;
        });
        return players;
    }

    private static void check(Hud.Element element) {
        Objects.requireNonNull(element, "element");
        if (element.type() == Hud.Type.IMAGE && element.texture() == null) {
            throw new IllegalArgumentException("an image needs a texture");
        }
    }

    private static void send(ServerPlayer player, String id, Hud.Element element) {
        if (ServerPlayNetworking.canSend(player, HudShowPayload.TYPE)) {
            ServerPlayNetworking.send(player, new HudShowPayload(id, element));
        }
    }

    private static void sendRemove(ServerPlayer player, String id) {
        if (ServerPlayNetworking.canSend(player, HudRemovePayload.TYPE)) {
            ServerPlayNetworking.send(player, new HudRemovePayload(id));
        }
    }
}
