package gg.atmosshaders.mixin;

import com.enzonic.aeronauticswinds.client.ShaderPackClouds;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

/**
 * Photon keeps its own clouds. When a shader pack loads, Create: Atmospherics switches some packs' own clouds off
 * (ShaderPackClouds.options; for Photon its cumulus, altocumulus, cirrus, noctilucent and blocky clouds) and then draws
 * its weather clouds itself through the pack's entity program (PackSafeClouds, which only draws for a pack it changed).
 * Photon draws those as black blocks across the whole sky, day and night, with or without this mod. Under Photon the
 * pack's options are left as they are: Photon's own clouds show, and Atmospherics draws none of its own. Takes effect
 * when the pack loads. Every other pack is left as Atmospherics sets it.
 */
@Mixin(targets = "com.enzonic.aeronauticswinds.client.ShaderPackClouds", remap = false)
public abstract class AtmosPhotonCloudsMixin {
  @Shadow(remap = false)
  private static boolean wanted() { throw new AssertionError(); }

  @Redirect(method = "options", at = @At(value = "INVOKE", target = "Lcom/enzonic/aeronauticswinds/client/ShaderPackClouds;wanted()Z"), remap = false)
  private static boolean gg$keepPhotonClouds() {
    String pack = ShaderPackClouds.loaded(); // already set for this pack: lower case, letters and digits only
    if (pack != null && pack.contains("photon")) return false;
    return wanted();
  }
}
