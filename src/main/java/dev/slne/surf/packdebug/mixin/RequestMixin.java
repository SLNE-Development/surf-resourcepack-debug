package dev.slne.surf.packdebug.mixin;

import dev.slne.surf.packdebug.PackDebug;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin({net.minecraft.client.resources.server.DownloadedPackSource.class})
abstract class RequestMixin {
    @Inject(method = "loadRequestedPacks", at = @At("HEAD"))
    private void surfSelected(java.util.List<net.minecraft.client.resources.server.PackReloadConfig.IdAndPath> packsToLoad,
            org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable<?> ci) {
        PackDebug.mark("reading selected packs=" + packsToLoad.size());
        for (var pack : packsToLoad) PackDebug.fingerprint(pack.path());
    }

    @Inject(method = {"onRecovery", "onRecoveryFailure", "onReloadSuccess"}, at = @At("HEAD"))
    private void surfFeedback(CallbackInfo ci) {
        PackDebug.mark(ci.getId());
    }

    @Inject(method = "pushPack", at = @At("HEAD"))
    private void surfRequest(java.util.UUID id, java.net.URL url, String hash, CallbackInfo ci) {
        PackDebug.request(hash);
    }
}
