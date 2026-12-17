package com.example.ae2be.mixin;

import java.util.Collection;

import appeng.api.crafting.IPatternDetails;
import appeng.api.stacks.AEKey;
import appeng.me.service.helpers.NetworkCraftingProviders;
import com.example.ae2be.OutputAlias;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(value = NetworkCraftingProviders.class, remap = false)
public abstract class NetworkCraftingProvidersMixin {
    @Inject(method = "getCraftingFor", at = @At("RETURN"), cancellable = true)
    private void ae2be$resolveAliases(AEKey key, CallbackInfoReturnable<Collection<IPatternDetails>> callback) {
        var patterns = callback.getReturnValue();
        if (patterns.stream().anyMatch(OutputAlias.class::isInstance)) {
            callback.setReturnValue(patterns.stream()
                    .map(pattern -> pattern instanceof OutputAlias alias ? alias.pattern() : pattern)
                    .distinct().toList());
        }
    }
}
