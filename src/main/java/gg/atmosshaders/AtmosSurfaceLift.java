package gg.atmosshaders;

import com.enzonic.aeronauticswinds.ocean.waves.OceanSurface;
import com.enzonic.aeronauticswinds.ocean.waves.OceanWaves;
import net.minecraft.client.Minecraft;
import net.minecraft.world.level.Level;

import java.util.HashMap;

/**
 * Create: Atmospherics sea events that sit on the water (maelstrom, Doldrums' painted sea, Sargasso weed mats, Milky
 * Sea glow) are drawn at a fixed height around sea level, but Atmospherics' own ocean waves move the water surface up
 * and down (also inside shader packs), and a maelstrom sinks a funnel into water blocks that stay there. Under a shader
 * pack the water then covers them. While one of these events is drawn under a shader pack, each vertex follows the
 * real wave surface (OceanSurface.surfaceY) and is kept at least {@link #ABOVE} above it. Render thread only.
 */
public final class AtmosSurfaceLift {
  public static final double ABOVE = 0.1;
  public static boolean active;
  /** true while a maelstrom is drawn (with or without shaders): its driftwood boxes are left out (owner's choice). */
  public static boolean maelstrom;
  private static final OceanWaves.Sample SCRATCH = new OceanWaves.Sample();
  /** surface height per block column, this frame. */
  private static final HashMap<Long, Double> CACHE = new HashMap<>();

  private AtmosSurfaceLift() {}

  /** Start of Atmospherics' event pass: the waves have moved. */
  public static void newFrame() {
    CACHE.clear();
  }

  public static double lift(double x, double y, double z) {
    if (!active) return y;
    try {
      Level level = Minecraft.getInstance().level;
      if (level == null) return y;
      double rest = OceanWaves.seaSurface();
      double surface = surface(level, x, z, rest);
      return Math.max(y + (surface - rest), surface + ABOVE);
    } catch (Throwable t) {
      return y;
    }
  }

  private static double surface(Level level, double x, double z, double rest) {
    int bx = (int) Math.floor(x), bz = (int) Math.floor(z);
    long key = ((long) bx << 32) ^ (bz & 0xffffffffL);
    Double cached = CACHE.get(key);
    if (cached != null) return cached;
    double s = OceanSurface.surfaceY(level, bx + 0.5, bz + 0.5, SCRATCH);
    if (Double.isNaN(s)) s = rest;
    if (CACHE.size() > 20000) CACHE.clear();
    CACHE.put(key, s);
    return s;
  }
}
