package dev.slne.surf.packdebug.mixin;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import dev.slne.surf.packdebug.PackDebug;
import org.spongepowered.asm.mixin.Mixin;
import net.minecraft.client.gui.font.FontSet;
import com.mojang.blaze3d.font.GlyphProvider;
import net.minecraft.client.gui.font.FontOption;
import java.util.List;
import java.util.Set;

@Mixin(FontSet.class)
abstract class GlyphMixin {
    @WrapMethod(method = "selectProviders")
    private List<GlyphProvider> surfGlyph(List<GlyphProvider.Conditional> providers, Set<FontOption> options,
            Operation<List<GlyphProvider>> original) {
        try (var timer = PackDebug.time("font.selectProviders")) {
            return original.call(providers, options);
        }
    }
}
