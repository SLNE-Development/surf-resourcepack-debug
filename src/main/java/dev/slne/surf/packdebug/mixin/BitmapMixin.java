package dev.slne.surf.packdebug.mixin;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import dev.slne.surf.packdebug.PackDebug;
import org.spongepowered.asm.mixin.Mixin;
import net.minecraft.client.gui.font.providers.BitmapProvider.Definition;
import com.mojang.blaze3d.font.GlyphProvider;
import net.minecraft.server.packs.resources.ResourceManager;

@Mixin(Definition.class)
abstract class BitmapMixin {
    @WrapMethod(method = "load")
    private GlyphProvider surfBitmap(ResourceManager resources,
            Operation<GlyphProvider> original) {
        try (var timer = PackDebug.fontPhase("font.bitmapLoad", "texture=" + ((Definition) (Object) this).file())) {
            return original.call(resources);
        }
    }
}
