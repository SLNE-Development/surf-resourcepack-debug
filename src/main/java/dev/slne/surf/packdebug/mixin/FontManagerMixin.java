package dev.slne.surf.packdebug.mixin;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.mojang.blaze3d.font.GlyphProvider;
import dev.slne.surf.packdebug.PackDebug;
import net.minecraft.client.gui.font.FontManager;
import net.minecraft.resources.Identifier;
import net.minecraft.server.packs.resources.Resource;
import org.spongepowered.asm.mixin.Mixin;

import java.util.List;

@Mixin(FontManager.class)
abstract class FontManagerMixin {
    @WrapMethod(method = "loadResourceStack")
    private static List<?> surfLoadFont(List<Resource> resources, Identifier id, Operation<List<?>> original) {
        try (var timer = PackDebug.fontPhase("font.parse", "font=" + id)) {
            return original.call(resources, id);
        }
    }

    @WrapMethod(method = "finalizeProviderLoading")
    private void surfFinalize(List<GlyphProvider.Conditional> providers, GlyphProvider.Conditional fallback,
                              Operation<Void> original) {
        try (var timer = PackDebug.fontPhase("font.finalize", "providers=" + providers.size())) {
            original.call(providers, fallback);
        }
    }
}
