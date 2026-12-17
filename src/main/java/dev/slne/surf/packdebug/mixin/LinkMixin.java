package dev.slne.surf.packdebug.mixin;

import dev.slne.surf.packdebug.PackDebug;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(targets = "com.mojang.renderpearl.backend.opengl.GlProgram")
abstract class LinkMixin {
    @Inject(method = "link", at = @At("HEAD"))
    private static void surfLink(java.util.List<?> compiledShaders, String debugLabel, CallbackInfoReturnable<?> ci) {
        PackDebug.compiling("GL link", debugLabel);
    }

    @Inject(method = "link", at = @At("RETURN"))
    private static void surfReturn(CallbackInfoReturnable<?> ci) { PackDebug.compiled(); }
}
