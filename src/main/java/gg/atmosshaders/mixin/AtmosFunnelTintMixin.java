package gg.atmosshaders.mixin;

import com.enzonic.aeronauticswinds.client.IrisCloudCompat;
import com.enzonic.aeronauticswinds.client.TwisterClient;
import com.enzonic.aeronauticswinds.weather.event.RareEvent;
import gg.atmosshaders.AtmosFunnelTint;
import gg.atmosshaders.AtmosPixelEmu;
import net.minecraft.client.Camera;
import net.minecraft.client.multiplayer.ClientLevel;
import org.joml.Vector3f;
import net.minecraft.world.level.levelgen.Heightmap;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Coerce;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Marks when a tornado / waterspout funnel is drawn under a shader pack, for the funnel tint (see AtmosFunnelTint). */
@Mixin(targets = "com.enzonic.aeronauticswinds.client.RareEventRenderer", remap = false)
public abstract class AtmosFunnelTintMixin {
  @Inject(method = "drawFunnel", at = @At("HEAD"), remap = false)
  private static void gg$funnelStart(@Coerce Object draw, ClientLevel level, RareEvent event, double time, double dist,
                                     float daylight, @Coerce Object kind, CallbackInfo ci) {
    AtmosFunnelTint.active = false;
    AtmosFunnelTint.cubes = false;
    AtmosFunnelTint.twister = false;
    if (kind == null || !"TWISTER".equals(kind.toString())) return;
    try {
      int x = (int) Math.floor(event.x(time)), z = (int) Math.floor(event.z(time));
      int top = level.getHeight(Heightmap.Types.MOTION_BLOCKING, x, z);
      AtmosFunnelTint.groundY = Math.max(level.getSeaLevel(), top);
      // standing on water (sea, lake, river): spray colours, never the brown dust of a land tornado
      boolean water = level.getFluidState(new net.minecraft.core.BlockPos(x, top - 1, z)).is(net.minecraft.tags.FluidTags.WATER);
      AtmosFunnelTint.wet = water ? 1f : (float) Math.max(0, Math.min(1, TwisterClient.wet(event, time)));
      AtmosFunnelTint.grade = event.grade(time);
      AtmosFunnelTint.twister = true;
      if (IrisCloudCompat.isShaderPackInUse()) {
        AtmosFunnelTint.active = true;
        AtmosFunnelTint.cubes = true;
      }
    } catch (Throwable ignored) { }
  }

  /** Lightning bolts of events (Catatumbo, thundersnow, ball lightning) are self-lit under a shader pack. */
  @Inject(method = "bolt", at = @At("HEAD"), remap = false)
  private static void gg$boltStart(CallbackInfo ci) { AtmosPixelEmu.boltDepth++; }

  @Inject(method = "bolt", at = @At("RETURN"), remap = false)
  private static void gg$boltEnd(CallbackInfo ci) { if (AtmosPixelEmu.boltDepth > 0) AtmosPixelEmu.boltDepth--; }

  /** A glow sprite under a shader pack: its rings get the sprite's coarse texel grid (see AtmosPixelEmu.glowTexel). */
  @Inject(method = "softGlow", at = @At("HEAD"), remap = false)
  private static void gg$glowStart(@Coerce Object draw, Camera camera, Vector3f centre, float radius, float r, float g, float b,
                                   float alpha, float core, CallbackInfo ci) {
    AtmosPixelEmu.glowTexel = IrisCloudCompat.isShaderPackInUse() ? AtmosPixelEmu.glowTexelSize(radius, centre.length()) : 0;
  }

  @Inject(method = "softGlow", at = @At("RETURN"), remap = false)
  private static void gg$glowEnd(CallbackInfo ci) {
    AtmosPixelEmu.glowTexel = 0;
  }

  /** Maelstrom and Doldrums under a shader pack: lie on the moving water surface (see AtmosSurfaceLift). */
  @Inject(method = {"maelstrom", "paintedOcean"}, at = @At("HEAD"), remap = false)
  private static void gg$seaStart(@Coerce Object draw, ClientLevel level, RareEvent event, double time, double s,
                                  float daylight, CallbackInfo ci) {
    gg.atmosshaders.AtmosSurfaceLift.active = IrisCloudCompat.isShaderPackInUse();
  }

  @Inject(method = {"maelstrom", "paintedOcean"}, at = @At("RETURN"), remap = false)
  private static void gg$seaEnd(CallbackInfo ci) {
    gg.atmosshaders.AtmosSurfaceLift.active = false;
  }

  /** Supercell: rain shaft under the cloud (see AtmosSupercellShaft). */
  @Inject(method = "supercellCloud", at = @At("HEAD"), remap = false)
  private static void gg$supercellOn(@Coerce Object draw, ClientLevel level, RareEvent event, double time, double s, float daylight,
                                     CallbackInfo ci) {
    try {
      gg.atmosshaders.AtmosSupercellShaft.begin(event.x(time), event.z(time), event.radius() * 0.32, event.headingX(), event.headingZ());
    } catch (Throwable t) {
      gg.atmosshaders.AtmosSupercellShaft.end();
    }
  }

  @Inject(method = "supercellCloud", at = @At("RETURN"), remap = false)
  private static void gg$supercellOff(CallbackInfo ci) { gg.atmosshaders.AtmosSupercellShaft.end(); }

  /** Maelstrom: no driftwood boxes (see AtmosEventNormalsMixin.gg$noDriftwood). */
  @Inject(method = "maelstrom", at = @At("HEAD"), remap = false)
  private static void gg$maelstromOn(CallbackInfo ci) { gg.atmosshaders.AtmosSurfaceLift.maelstrom = true; }

  @Inject(method = "maelstrom", at = @At("RETURN"), remap = false)
  private static void gg$maelstromOff(CallbackInfo ci) { gg.atmosshaders.AtmosSurfaceLift.maelstrom = false; }

  /** Start of Atmospherics' event pass; under a shader pack also the aurora, in the stage its world-pass effects use. */
  @Inject(method = "onRenderStage", at = @At("HEAD"), remap = false)
  private static void gg$newFrame(net.neoforged.neoforge.client.event.RenderLevelStageEvent event, CallbackInfo ci) {
    gg.atmosshaders.AtmosSurfaceLift.newFrame();
    try {
      if (!IrisCloudCompat.isShaderPackInUse()) return;
      var stage = com.enzonic.aeronauticswinds.client.PackSafe.deferredEntities()
          ? net.neoforged.neoforge.client.event.RenderLevelStageEvent.Stage.AFTER_BLOCK_ENTITIES
          : net.neoforged.neoforge.client.event.RenderLevelStageEvent.Stage.AFTER_WEATHER;
      if (event.getStage() == stage && !gg.atmosshaders.AtmosPixelEmu.makeUp()) // MakeUp: see AtmosAuroraOnceMixin
        gg.atmosshaders.AtmosAurora.draw(event.getCamera().getPosition(), event.getPartialTick().getGameTimeDeltaPartialTick(false));
    } catch (Throwable ignored) { }
  }

  /** End of Atmospherics' event pass: draw the emulated pixel quads queued this frame (see AtmosPixelEmu). */
  @Inject(method = "onRenderStage", at = @At("RETURN"), remap = false)
  private static void gg$flushPixelQuads(CallbackInfo ci) {
    gg.atmosshaders.AtmosPixelEmu.flush();
  }

  @Inject(method = "drawFunnel", at = @At("RETURN"), remap = false)
  private static void gg$funnelEnd(CallbackInfo ci) {
    AtmosFunnelTint.active = false;
    AtmosFunnelTint.cubes = false;
    AtmosFunnelTint.twister = false;
  }
}
