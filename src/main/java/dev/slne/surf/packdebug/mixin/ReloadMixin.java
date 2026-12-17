package dev.slne.surf.packdebug.mixin;

import dev.slne.surf.packdebug.PackDebug;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin({net.minecraft.server.packs.resources.ReloadableResourceManager.class})
abstract class ReloadMixin {
    @org.spongepowered.asm.mixin.Shadow @org.spongepowered.asm.mixin.Final
    private net.minecraft.server.packs.PackType type;

    @Inject(method = "createReload", at = @At("HEAD"))
    private void surfBegin(java.util.concurrent.Executor backgroundExecutor, java.util.concurrent.Executor mainThreadExecutor,
                           java.util.concurrent.CompletableFuture<?> initialTask,
                           java.util.List<net.minecraft.server.packs.PackResources> resourcePacks, CallbackInfoReturnable<?> ci) {
        if (type == net.minecraft.server.packs.PackType.CLIENT_RESOURCES)
            PackDebug.begin(resourcePacks.size(), resourcePacks.stream().filter(p -> p.packId().startsWith("server/")).count());
    }

    @Inject(method = "createReload", at = @At("RETURN"))
    private void surfTrack(CallbackInfoReturnable<net.minecraft.server.packs.resources.ReloadInstance> ci) {
        if (type == net.minecraft.server.packs.PackType.CLIENT_RESOURCES) PackDebug.track(ci.getReturnValue());
    }
}
