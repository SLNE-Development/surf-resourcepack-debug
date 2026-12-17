package dev.slne.surf.packdebug.mixin;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import dev.slne.surf.packdebug.PackDebug;
import org.spongepowered.asm.mixin.Mixin;
import com.mojang.blaze3d.platform.NativeImage;
import java.nio.ByteBuffer;

@Mixin(NativeImage.class)
abstract class ImageMixin {
    @WrapMethod(method = "read(Ljava/nio/ByteBuffer;)Lcom/mojang/blaze3d/platform/NativeImage;")
    private static NativeImage surfImage(ByteBuffer data,
            Operation<NativeImage> original) {
        try (var timer = PackDebug.time("image.decode")) {
            return original.call(data);
        }
    }
}
