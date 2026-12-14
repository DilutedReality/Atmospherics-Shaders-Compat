package gg.atmosshaders.mixin;

import com.enzonic.aeronauticswinds.client.IrisCloudCompat;
import com.enzonic.aeronauticswinds.weather.event.RareEvent;
import gg.atmosshaders.AtmosJetCirrus;
import net.minecraft.client.Camera;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Coerce;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Jet stream cirrus under a shader pack: while VoyageRenderer.jetCirrus emits its strips, their corners go to
 * AtmosJetCirrus (the real cloud pattern as a texture) instead of the mod's shader-pack fallback. See AtmosJetCirrus.
 * (jetCirrus(SpectacleRenderer$Fx, Camera, RareEvent, double time, double strength, float daylight))
 */
@Mixin(targets = "com.enzonic.aeronauticswinds.client.VoyageRenderer", remap = false)
public abstract class AtmosJetCirrusMixin {
  @Inject(method = "jetCirrus", at = @At("HEAD"), remap = false)
  private static void gg$cirrusBegin(@Coerce Object fx, Camera camera, RareEvent rare, double time, double s, float daylight, CallbackInfo ci) {
    if (IrisCloudCompat.isShaderPackInUse()) AtmosJetCirrus.begin(time);
  }

  @Inject(method = "jetCirrus", at = @At("RETURN"), remap = false)
  private static void gg$cirrusEnd(@Coerce Object fx, Camera camera, RareEvent rare, double time, double s, float daylight, CallbackInfo ci) {
    if (AtmosJetCirrus.active) AtmosJetCirrus.end();
  }
}
