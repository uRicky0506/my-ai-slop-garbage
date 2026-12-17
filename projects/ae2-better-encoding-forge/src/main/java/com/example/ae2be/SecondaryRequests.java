package com.example.ae2be;

import appeng.crafting.pattern.ProcessingPatternItem;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.item.ItemStack;

public final class SecondaryRequests {
    private static final String TAG = "ae2_be:secondary_requests";

    private SecondaryRequests() {}

    public static boolean isEnabled(CompoundTag tag) {
        return tag != null && tag.getBoolean(TAG);
    }

    public static void mark(ItemStack stack, boolean enabled) {
        if (enabled && stack != null && stack.getItem() instanceof ProcessingPatternItem) {
            stack.getOrCreateTag().putBoolean(TAG, true);
        }
    }
}
