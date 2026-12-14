package gg.atmosshaders.mixin;

import com.enzonic.aeronauticswinds.client.IrisCloudCompat;
import com.enzonic.aeronauticswinds.weather.event.RareEvent;
import com.enzonic.aeronauticswinds.weather.event.RareEventType;
import net.minecraft.client.Camera;
import net.minecraft.client.multiplayer.ClientLevel;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Coerce;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

/**
 * Create: Atmospherics draws every weather event (tornadoes, waterspouts, supercells, maelstroms, tsunamis, walls,
 * rings...) with its colours already darkened for the time of day, then a shader pack darkens them again with its own
 * night lighting. At dusk and night events came out as flat black shapes. With a shader pack on, events now keep at
 * least half of their daytime colour and the pack's lighting does the rest. Without shaders nothing changes.
 * (drawOne(Draw, ClientLevel, Camera, RareEvent, double frameTime, float partialTick, double distance, float daylight)
 * hands this daylight to every event's draw method.)
 *
 * Not for the events that use that same number as a switch for "is it dark yet": will-o'-the-wisps, foxfire, the red
 * aurora of a geomagnetic storm, the Milky Sea's horizon glow and the base of a gigantic jet only appear below about
 * half daylight, ice-fog halos grow in the dark and the desert mirage needs full day. Until 2.6.37 the lifted value
 * (never below 0.59) kept all of those switched off under a shader pack, all night.
 */
@Mixin(targets = "com.enzonic.aeronauticswinds.client.RareEventRenderer", remap = false)
public abstract class AtmosEventShaderLightMixin {
  @ModifyVariable(method = "drawOne", at = @At("HEAD"), argsOnly = true, ordinal = 1, remap = false)
  private static float gg$liftForShaders(float daylight, @Coerce Object draw, ClientLevel level, Camera camera, RareEvent rare) {
    if (!IrisCloudCompat.isShaderPackInUse()) return daylight;
    RareEventType type = rare.type();
    if (type == RareEventType.WILL_O_THE_WISP || type == RareEventType.FOXFIRE || type == RareEventType.GEOMAGNETIC_STORM
        || type == RareEventType.MILKY_SEA || type == RareEventType.GIGANTIC_JET || type == RareEventType.ICE_FOG
        || type == RareEventType.DESERT_MIRAGE) return daylight;
    return 0.5F + 0.5F * daylight;
  }
}
