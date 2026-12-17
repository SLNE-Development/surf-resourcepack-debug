package dev.slne.surf.packdebug.mixin;

import dev.slne.surf.packdebug.PackDebug;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin({net.minecraft.client.renderer.ShaderManager.class,
        net.minecraft.client.gui.font.FontManager.class,
        net.minecraft.client.resources.model.ModelManager.class,
        net.minecraft.client.renderer.texture.TextureManager.class})
abstract class StageMixin {
    @Inject(method = "reload", at = @At("HEAD"))
    private void surfStart(CallbackInfoReturnable<?> ci) {
        PackDebug.mark("starting " + getClass().getSimpleName());
    }

    @Inject(method = "reload", at = @At("RETURN"))
    private void surfScheduled(CallbackInfoReturnable<java.util.concurrent.CompletableFuture<?>> ci) {
        PackDebug.stage(getClass().getSimpleName(), ci.getReturnValue());
    }
}
