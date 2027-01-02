package com.animationlib.impl;


import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

import net.fabricmc.fabric.api.event.player.AttackBlockCallback;
import net.minecraft.core.BlockPos;
import net.minecraft.world.InteractionResult;

import java.util.function.BiPredicate;

import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
public final class BlockLeftClicks {
    private record Entry(BiPredicate<Level, BlockPos> matches, Runnable code) {
}

    private static final Map<String, Entry> ENTRIES = new ConcurrentHashMap<>();

    private BlockLeftClicks() {
    }

    public static void register() {
        AttackBlockCallback.EVENT.register((player, level, hand, pos, direction) -> {
            if (!level.isClientSide() && !player.isSpectator()) {
                for (Entry entry : ENTRIES.values()) {
                    if (entry.matches().test(level, pos)) {
                        entry.code().run();
                    }
                }
            }
            return InteractionResult.PASS;
        });
    }

    public static void init(String id, BlockPos pos, Runnable code) {
    BlockPos target = pos.immutable();
    ENTRIES.put(id, new Entry((level, clicked) -> target.equals(clicked), code));
}

public static void init(String id, Block block, Runnable code) {
    ENTRIES.put(id, new Entry((level, clicked) -> level.getBlockState(clicked).is(block), code));
}
public static void init(String id, Runnable code) {
    ENTRIES.put(id, new Entry((level,clicked) -> true, code));
}

    public static boolean remove(String id) {
        return ENTRIES.remove(id) != null;
    }
 
}

