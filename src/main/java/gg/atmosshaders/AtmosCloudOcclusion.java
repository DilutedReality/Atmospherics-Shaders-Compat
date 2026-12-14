package gg.atmosshaders;

import com.enzonic.aeronauticswinds.client.PackSafeClouds;
import com.enzonic.aeronauticswinds.client.ShaderPackClouds;
import com.enzonic.aeronauticswinds.client.WeatherCloudTexture;
import com.enzonic.aeronauticswinds.weather.CloudCoverage;
import net.minecraft.client.CloudStatus;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.world.phys.Vec3;

/**
 * Great Comet behind the clouds under a shader pack. Without shaders the comet sits in the sky pass, behind
 * everything, and shows in the gaps of the cloud deck. Under a pack it is drawn in the world pass (see
 * AtmosCometHeadMixin) about 280 blocks out, beyond Atmospherics' vanilla-style cloud deck, which then did not cover it.
 * Each comet vertex is faded by the deck's own cloud texture (WeatherCloudTexture.alphaAt) where the line of sight to it
 * crosses the deck, so it hides behind the clouds that are drawn and shows in their gaps.
 * Version 1.0 faded it by Atmospherics' cloud density map instead. That map is a broad average: on a cloudy night it
 * hid the comet in every direction, gaps included, under most packs.
 * Only while the deck is drawn (the game's clouds, or Atmospherics' deck through the pack's entity program): a pack
 * with its own clouds and no deck shows the comet whole. Not under Complementary Unbound (its clouds are see-through
 * and it looked right already). Render thread only.
 */
public final class AtmosCloudOcclusion {
  /** The deck is drawn as 8 x 8 chunks of 8 x 8 cells of 12 blocks around the camera: 384 blocks each way. */
  private static final double DECK_REACH = 384;
  /** The deck's texture sits 0.33 cells off in z (as in the game's own cloud code). */
  private static final double Z_SHIFT = 0.33 * 12.0;

  public static boolean active;
  private static long stamp = Long.MIN_VALUE;
  private static boolean deck;
  private static double height, driftX, driftZ, camX, camY, camZ;

  private AtmosCloudOcclusion() {}

  /** Whether comet occlusion applies to the current shader pack. */
  public static boolean wanted() {
    String pack = ShaderPackClouds.loaded();
    return pack == null || !pack.contains("unbound");
  }

  /** Visibility (0..1) of a point at camera-relative (dx, dy, dz). */
  public static float visible(double dx, double dy, double dz) {
    if (!active || dy <= 0) return 1f;
    try {
      Minecraft mc = Minecraft.getInstance();
      ClientLevel level = mc.level;
      if (level == null) return 1f;
      refresh(mc, level);
      if (!deck || camY >= height) return 1f;            // no deck drawn, or the camera is at or above it
      double t = (height - camY) / dy;
      double ox = dx * t, oz = dz * t;
      if (Math.abs(ox) > DECK_REACH || Math.abs(oz) > DECK_REACH) return 1f; // past the edge of the deck
      float a = WeatherCloudTexture.alphaAt(camX + ox, camZ + oz, driftX, driftZ);
      return 1f - Math.max(0f, Math.min(1f, a));
    } catch (Throwable t) {
      return 1f;
    }
  }

  /** Deck state, read once per frame (a comet is drawn within a few milliseconds). */
  private static void refresh(Minecraft mc, ClientLevel level) {
    long now = System.nanoTime();
    if (stamp != Long.MIN_VALUE && now - stamp < 4_000_000L) return;
    stamp = now;
    deck = false;
    float h = level.effects().getCloudHeight();
    if (Float.isNaN(h) || !WeatherCloudTexture.active()) return;
    // the pack keeps the game's clouds (Atmospherics paints them), or turns them off and Atmospherics draws its deck itself
    if (mc.options.getCloudsType() == CloudStatus.OFF && !PackSafeClouds.active()) return;
    if (AtmosPixelEmu.photon()) return; // no Atmospherics deck under Photon (AtmosPhotonCloudsMixin): nothing to hide behind
    float partial = mc.getTimer().getGameTimeDeltaPartialTick(false);
    driftX = CloudCoverage.getRenderDriftX(level, partial);
    driftZ = CloudCoverage.getRenderDriftZ(level, partial) - Z_SHIFT;
    Vec3 cam = mc.gameRenderer.getMainCamera().getPosition();
    camX = cam.x;
    camY = cam.y;
    camZ = cam.z;
    height = h;
    deck = true;
  }
}
