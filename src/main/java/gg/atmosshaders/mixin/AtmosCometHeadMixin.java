package gg.atmosshaders.mixin;

import com.enzonic.aeronauticswinds.client.IrisCloudCompat;
import com.enzonic.aeronauticswinds.weather.event.RareEvent;
import com.enzonic.aeronauticswinds.weather.event.RareEventType;
import gg.atmosshaders.AtmosPixelEmu;
import gg.atmosshaders.AtmosSkyPass;
import net.minecraft.client.Camera;
import net.minecraft.client.multiplayer.ClientLevel;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Coerce;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Sky events under a shader pack (Great Comet, meteor showers, rainbows, halos, red sprites, noctilucent clouds, ...).
 * Atmospherics draws them in the sky pass when a pack is on, but packs that build their own sky (MakeUp) show nothing
 * drawn there, and Complementary lost the comet's head. Under a shader pack they are treated as world-pass events for
 * the event loop instead (except the solar eclipse, which has its own pack path), skipped in the sky pass, and drawn
 * self-lit (AtmosPixelEmu.skyEvent) so the pack does not darken them at night.
 */
@Mixin(targets = "com.enzonic.aeronauticswinds.client.RareEventRenderer", remap = false)
public abstract class AtmosCometHeadMixin {
  @Redirect(method = "onRenderStage", remap = false, at = @At(value = "FIELD", opcode = 180 /* GETFIELD */, remap = false,
      target = "Lcom/enzonic/aeronauticswinds/weather/event/RareEventType;place:Lcom/enzonic/aeronauticswinds/weather/event/RareEventType$Place;"))
  private static RareEventType.Place gg$skyInWorld(RareEventType type) {
    if (type.place == RareEventType.Place.SKY && type != RareEventType.SOLAR_ECLIPSE && IrisCloudCompat.isShaderPackInUse())
      return RareEventType.Place.ANY;
    return type.place;
  }

  /**
   * World-pass events are skipped when they are further away than their size. Sky events show everywhere, as they do
   * without a shader pack. (Only this distance check asks for the radius there, and without a pack they never reach it.)
   */
  @Redirect(method = "onRenderStage", remap = false, at = @At(value = "INVOKE", remap = false,
      target = "Lcom/enzonic/aeronauticswinds/weather/event/RareEvent;radius()F"))
  private static float gg$skyAtAnyDistance(RareEvent event) {
    return event.type().place == RareEventType.Place.SKY ? 1.0E9F : event.radius();
  }

  @Inject(method = "drawOne", at = @At("HEAD"), cancellable = true, remap = false)
  private static void gg$skyEventStart(@Coerce Object draw, ClientLevel level, Camera camera, RareEvent rare, double time, float partial,
                                       double s, float daylight, CallbackInfo ci) {
    AtmosPixelEmu.skyEvent = false;
    RareEventType kind = rare.type();
    // events that make their own light: drawn self-lit under a shader pack (lit by the pack they were dark at night)
    AtmosPixelEmu.selfLit = IrisCloudCompat.isShaderPackInUse() && (kind == RareEventType.FIRE_WHIRL || kind == RareEventType.BALL_LIGHTNING
        || kind == RareEventType.FLYING_DUTCHMAN || kind == RareEventType.MILKY_SEA);
    if (!IrisCloudCompat.isShaderPackInUse() || rare.type().place != RareEventType.Place.SKY || rare.type() == RareEventType.SOLAR_ECLIPSE) return;
    if (AtmosSkyPass.active) ci.cancel(); // drawn in the world pass instead
    else {
      AtmosPixelEmu.skyEvent = true;
      // the comet's head hides behind solid clouds (see AtmosCloudOcclusion)
      gg.atmosshaders.AtmosCloudOcclusion.active = rare.type() == RareEventType.GREAT_COMET && gg.atmosshaders.AtmosCloudOcclusion.wanted();
    }
  }

  @Inject(method = "drawOne", at = @At("RETURN"), remap = false)
  private static void gg$skyEventEnd(CallbackInfo ci) {
    AtmosPixelEmu.skyEvent = false;
    AtmosPixelEmu.selfLit = false;
    gg.atmosshaders.AtmosCloudOcclusion.active = false;
  }

  @Inject(method = "renderSkyInSkyPass", at = @At("HEAD"), remap = false)
  private static void gg$skyStart(CallbackInfo ci) { AtmosSkyPass.active = true; }

  @Inject(method = "renderSkyInSkyPass", at = @At("RETURN"), remap = false)
  private static void gg$skyEnd(CallbackInfo ci) { AtmosSkyPass.active = false; }
}
