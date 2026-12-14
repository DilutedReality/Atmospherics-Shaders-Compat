package gg.atmosshaders.mixin;

import com.enzonic.aeronauticswinds.client.IrisCloudCompat;
import gg.atmosshaders.AtmosSurfaceLift;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Sargasso weed mats and the Milky Sea glow under a shader pack: lie on the moving water surface (AtmosSurfaceLift). */
@Mixin(targets = "com.enzonic.aeronauticswinds.client.VoyageRenderer", remap = false)
public abstract class AtmosVoyageSeaMixin {
  @Inject(method = {"sargasso", "milkySea"}, at = @At("HEAD"), remap = false)
  private static void gg$seaStart(CallbackInfo ci) {
    AtmosSurfaceLift.active = IrisCloudCompat.isShaderPackInUse();
  }

  @Inject(method = {"sargasso", "milkySea"}, at = @At("RETURN"), remap = false)
  private static void gg$seaEnd(CallbackInfo ci) {
    AtmosSurfaceLift.active = false;
  }
}
