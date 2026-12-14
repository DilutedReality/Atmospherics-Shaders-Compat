package gg.atmosshaders.mixin;

import com.enzonic.aeronauticswinds.client.IrisCloudCompat;
import net.minecraft.client.multiplayer.ClientLevel;
import org.joml.Vector3f;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

/**
 * Create: Atmospherics' fire rainbow (circumhorizontal arc) only appears while the sun stands higher than about 58
 * degrees. Under a shader pack the mod follows the pack's tilted sun path (PackSafe.tilt), and with Complementary's
 * tilt the sun never climbs past about 50 degrees: the event ran, was announced, and nothing was ever drawn.
 * Under a shader pack the arc is placed by the untilted sun instead (the height of the sun by the clock), so it shows
 * around midday like it does without shaders. Without shaders unchanged.
 */
@Mixin(targets = "com.enzonic.aeronauticswinds.client.RareEventRenderer", remap = false)
public abstract class AtmosFireRainbowMixin {
  @Redirect(method = "fireRainbow", remap = false, at = @At(value = "INVOKE", remap = false,
      target = "Lcom/enzonic/aeronauticswinds/client/RareEventRenderer;sun(Lnet/minecraft/client/multiplayer/ClientLevel;F)Lorg/joml/Vector3f;"))
  private static Vector3f gg$clockSun(ClientLevel level, float partial) {
    float angle = level.getTimeOfDay(partial) * (float) (Math.PI * 2);
    Vector3f plain = new Vector3f(-(float) Math.sin(angle), (float) Math.cos(angle), 0f).normalize();
    return IrisCloudCompat.isShaderPackInUse() ? plain : com.enzonic.aeronauticswinds.client.PackSafe.tilt(plain);
  }
}
