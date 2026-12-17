package com.example.ae2be.mixin;

import appeng.parts.encoding.EncodingMode;
import com.example.ae2be.EncodingMenu;
import com.example.ae2be.SecondaryRequests;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Pseudo
@Mixin(targets = "yuuki1293.ae2peat.menu.PatternEncodingAccessTermMenu", remap = false)
public abstract class PeatMenuMixin implements EncodingMenu {
    @Unique private boolean ae2be$enabled;

    @Shadow public abstract EncodingMode getMode();

    @Override
    public boolean ae2be$isProcessing() {
        return getMode() == EncodingMode.PROCESSING;
    }

    @Override
    public boolean ae2be$isEnabled() {
        return ae2be$enabled;
    }

    @Override
    public void ae2be$setEnabled(boolean enabled) {
        ae2be$enabled = enabled;
    }

    @Inject(method = "encodeProcessingPattern", at = @At("RETURN"))
    private void ae2be$markPattern(CallbackInfoReturnable<ItemStack> callback) {
        SecondaryRequests.mark(callback.getReturnValue(), ae2be$enabled);
    }
}
