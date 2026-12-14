package gg.atmosshaders.mixin;

import com.enzonic.aeronauticswinds.client.IrisCloudCompat;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Create: Atmospherics draws its "spectacle" effects (Great Comet tails, light pillars, crepuscular rays, nacreous
 * clouds, Milky Sea glow, eclipse corona) with its own core shaders whenever those loaded (RareEventShaders.available),
 * without checking for a shader pack. Iris cannot run those shaders, so under a pack the effects came out empty (a
 * comet with no tail). Report them unavailable under a shader pack: SpectacleRenderer then takes Atmospherics'
 * shader-pack path (PACK_GLOW / PACK_CLOUD), which Iris renders. Without shaders unchanged.
 */
@Mixin(targets = "com.enzonic.aeronauticswinds.client.RareEventShaders", remap = false)
public abstract class AtmosSpectacleIrisMixin {
  @Inject(method = "available", at = @At("HEAD"), cancellable = true, remap = false)
  private static void gg$notUnderIris(CallbackInfoReturnable<Boolean> cir) {
    if (IrisCloudCompat.isShaderPackInUse()) cir.setReturnValue(false);
  }
}
