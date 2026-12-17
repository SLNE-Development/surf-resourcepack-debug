package dev.slne.surf.packdebug.mixin;

import dev.slne.surf.packdebug.PackDebug;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(targets = "com.mojang.renderpearl.backend.opengl.GlPipelineRecompiler")
abstract class CompileMixin {
    @Inject(method = "compileShader", at = @At("HEAD"))
    private void surfCompile(String name, com.mojang.renderpearl.api.pipeline.ShaderType type,
                             String source, CallbackInfoReturnable<?> ci) {
        PackDebug.compiling("GL compile " + type + " chars=" + source.length(), name);
    }

    @Inject(method = "compileShader", at = @At("RETURN"))
    private void surfReturn(CallbackInfoReturnable<?> ci) { PackDebug.compiled(); }
}
