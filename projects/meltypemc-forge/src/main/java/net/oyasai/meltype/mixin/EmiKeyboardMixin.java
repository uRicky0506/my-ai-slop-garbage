package net.oyasai.meltype.mixin;

import net.minecraft.client.KeyboardHandler;
import net.oyasai.meltype.MeltypeClient;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

// EMI は Forge の ScreenEvent より前に入力を消費する。開発名と 1.20.1 の SRG 名を併記。
@Mixin(value = KeyboardHandler.class, priority = 900)
abstract class EmiKeyboardMixin {
    @Inject(method = {"keyPress(JIIII)V", "m_90893_(JIIII)V"}, at = @At("HEAD"), cancellable = true, remap = false)
    private void meltypeKey(long window, int key, int scan, int action, int mods, CallbackInfo ci) {
        if ((action == 1 || action == 2) && MeltypeClient.INSTANCE.emiKey(window, key, scan, mods)) ci.cancel();
    }

    @Inject(method = {"charTyped(JII)V", "m_90889_(JII)V"}, at = @At("HEAD"), cancellable = true, remap = false)
    private void meltypeChar(long window, int code, int mods, CallbackInfo ci) {
        if (MeltypeClient.INSTANCE.emiChar(window, code)) ci.cancel();
    }
}
