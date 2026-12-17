package com.example.ae2be.mixin;

import java.util.List;

import appeng.api.crafting.IPatternDetails;
import appeng.api.networking.crafting.ICraftingProvider;
import appeng.crafting.pattern.AEProcessingPattern;
import com.example.ae2be.OutputAlias;
import com.example.ae2be.SecondaryRequests;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(targets = "appeng.me.service.helpers.NetworkCraftingProviders$ProviderState", remap = false)
public abstract class ProviderStateMixin {
    @Shadow @Final private List<IPatternDetails> patterns;

    @Inject(method = "<init>", at = @At("RETURN"))
    private void ae2be$indexSecondaryOutputs(ICraftingProvider provider, CallbackInfo callback) {
        int originalSize = patterns.size();
        for (int index = 0; index < originalSize; index++) {
            if (patterns.get(index) instanceof AEProcessingPattern pattern
                    && SecondaryRequests.isEnabled(pattern.getDefinition().getTag())) {
                var outputs = pattern.getOutputs();
                for (int output = 1; output < outputs.length; output++) {
                    patterns.add(new OutputAlias(pattern, outputs[output]));
                }
            }
        }
    }
}
