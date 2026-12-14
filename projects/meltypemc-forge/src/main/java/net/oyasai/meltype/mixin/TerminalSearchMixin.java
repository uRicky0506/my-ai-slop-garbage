package net.oyasai.meltype.mixin;

import net.minecraft.client.gui.screens.Screen;
import net.oyasai.meltype.TerminalSearch;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

// AE2 15.4.11 は描画直前に一方の検索語を他方へコピーする。
// 外部検索専用モードはこの分岐を通らない。設定値自体には触れない。
@Pseudo
@Mixin(targets = "appeng.client.gui.me.common.MEStorageScreen", remap = false)
abstract class TerminalSearchMixin {
    @Inject(method = "updateSearch()V", at = @At(value = "INVOKE",
            target = "Lappeng/core/AEConfig;isSyncWithExternalSearch()Z"),
            cancellable = true, require = 0, remap = false)
    private void meltypeIndependentSearch(CallbackInfo ci) {
        if (TerminalSearch.INSTANCE.independent((Screen)(Object)this)) ci.cancel();
    }
}
