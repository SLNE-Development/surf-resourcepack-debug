package dev.slne.surf.packdebug.mixin;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import dev.slne.surf.packdebug.PackDebug;
import org.spongepowered.asm.mixin.Mixin;
import com.mojang.renderpearl.frontend.FrontendCommandEncoder;
import com.mojang.renderpearl.api.textures.GpuTexture;
import java.nio.ByteBuffer;

@Mixin(FrontendCommandEncoder.class)
abstract class UploadMixin {
    @WrapMethod(method = "writeToTexture(Lcom/mojang/renderpearl/api/textures/GpuTexture;Ljava/nio/ByteBuffer;IIIIII)V")
    private void surfUpload(GpuTexture texture, ByteBuffer data, int a, int b, int c, int d, int e, int f,
            Operation<Void> original) {
        try (var timer = PackDebug.time("texture.submit")) {
            original.call(texture, data, a, b, c, d, e, f);
        }
    }
}
