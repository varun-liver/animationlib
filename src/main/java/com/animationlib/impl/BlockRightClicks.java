package com.animationlib.impl;

import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.BiPredicate;

import net.fabricmc.fabric.api.event.player.UseBlockCallback;
import net.minecraft.core.BlockPos;
import net.minecraft.tags.TagKey;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;

public final class BlockRightClicks {
    private record Entry(BiPredicate<Level, BlockPos> matches, Runnable code) {
    }

    private static final Map<String, Entry> ENTRIES = new ConcurrentHashMap<>();

    private BlockRightClicks() {
    }

    public static void register() {
        UseBlockCallback.EVENT.register((player, level, hand, hitResult) -> {
            if (!level.isClientSide() && !player.isSpectator() && hand == InteractionHand.MAIN_HAND) {
                BlockPos pos = hitResult.getBlockPos();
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

    public static void init(String id, TagKey<Block> tag, Runnable code) {
        ENTRIES.put(id, new Entry((level, clicked) -> level.getBlockState(clicked).is(tag), code));
    }
    public static void init(String id, Runnable code) {
    ENTRIES.put(id, new Entry((level, clicked) -> true, code));
    }

    public static boolean remove(String id) {
        return ENTRIES.remove(id) != null;
    }
}