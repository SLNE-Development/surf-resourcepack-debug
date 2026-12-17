package dev.slne.surf.packdebug.mixin;

import dev.slne.surf.packdebug.PackDebug;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin({net.minecraft.client.Minecraft.class})
abstract class FrameMixin {
    @Inject(method = "runTick", at = @At("HEAD"))
    private void surfFrame(CallbackInfo ci) { PackDebug.frame(); }
}
