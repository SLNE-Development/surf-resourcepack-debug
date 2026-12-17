package dev.slne.surf.packdebug.mixin;

import dev.slne.surf.packdebug.PackDebug;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(targets = "com.mojang.renderpearl.backend.vulkan.VulkanDevice")
abstract class VulkanMixin {
    @Inject(method = "compilePipeline", at = @At("HEAD"))
    private void surfPipeline(@org.spongepowered.asm.mixin.injection.Coerce Object info, CallbackInfoReturnable<?> ci) {
        String name = null;
        try {
            name = (String) info.getClass().getMethod("name").invoke(info);
        } catch (ReflectiveOperationException | RuntimeException ignored) {
            // The CreateInfo record moved between 26.3 and 26.4.
        }
        PackDebug.compiling("Vulkan pipeline", name);
    }

    @Inject(method = "compilePipeline", at = @At("RETURN"))
    private void surfReturn(CallbackInfoReturnable<?> ci) { PackDebug.compiled(); }
}
