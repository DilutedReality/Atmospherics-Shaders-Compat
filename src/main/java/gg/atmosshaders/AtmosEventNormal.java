package gg.atmosshaders;

import com.enzonic.aeronauticswinds.client.PackSafe;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import org.joml.Vector3f;

/**
 * Create: Atmospherics event quad currently being drawn (render thread only). Set by AtmosEventNormalsMixin around
 * RareEventRenderer$Draw.quad/quad4, read by the PackSafe.elements redirect and by AtmosPixelEmu.
 *
 * Two directions are kept:
 * - ax/ay/az: which way the surface really faces (absolute values), for the pixel grid of AtmosPixelEmu;
 * - x/y/z: the normal handed to the shader pack. Atmospherics draws its weather shapes unlit, in colours it has
 *   already shaded itself (cloud undersides, pouches, roll clouds, walls of dust). A shader pack lights whatever it is
 *   given by its normal, so every face turned away from the sun came out near-black (cloud decks seen from below were
 *   dark navy slabs). The pack is therefore told every event surface faces the sun (at night the moon): it then
 *   lights all of them evenly, with its own colour of daylight, dusk or moonlight, and the shading stays the mod's own.
 */
public final class AtmosEventNormal {
  public static boolean active;
  public static float x, y = 1, z;
  public static float ax, ay = 1, az;

  private static long lightAt;
  private static float ux, uy = 1, uz;

  private AtmosEventNormal() {}

  /** Corners in world space. */
  public static void set(double x0, double y0, double z0, double x1, double y1, double z1,
                         double x2, double y2, double z2, double x3, double y3, double z3,
                         double cx, double cy, double cz) {
    // diagonals of the quad: robust even when one edge is degenerate (funnel tips)
    double dx = x2 - x0, dy = y2 - y0, dz = z2 - z0, bx = x3 - x1, by = y3 - y1, bz = z3 - z1;
    double nx = dy * bz - dz * by, ny = dz * bx - dx * bz, nz = dx * by - dy * bx;
    double len = Math.sqrt(nx * nx + ny * ny + nz * nz);
    if (len < 1e-9) { ax = 0; ay = 1; az = 0; }
    else { ax = (float) Math.abs(nx / len); ay = (float) Math.abs(ny / len); az = (float) Math.abs(nz / len); }
    light();
    x = ux; y = uy; z = uz;
    active = true;
  }

  /** Direction to the sun, or to the moon while the sun is down (refreshed every few milliseconds). */
  private static void light() {
    long now = System.nanoTime();
    if (now - lightAt < 5_000_000L) return;
    lightAt = now;
    try {
      ClientLevel level = Minecraft.getInstance().level;
      if (level == null) return;
      float angle = level.getSunAngle(1.0f); // 0 at noon; the sun rises in the east (+x)
      Vector3f sun = PackSafe.tilt(new Vector3f((float) -Math.sin(angle), (float) Math.cos(angle), 0f)); // the pack's sun path tilt
      if (sun.y < 0) sun.negate();
      // Near sunrise and sunset the pack swaps sun for moon (opposite sides of the sky) at a moment of its own, and its
      // light is faint then anyway: lean the normal toward straight up, which both lights graze equally.
      float w = Math.max(0f, Math.min(1f, (sun.y - 0.05f) / 0.30f));
      w = w * w * (3 - 2 * w);
      sun.set(sun.x * w, 1 - w + sun.y * w, sun.z * w).normalize();
      ux = sun.x; uy = sun.y; uz = sun.z;
    } catch (Throwable ignored) {}
  }

  public static void clear() { active = false; }
}
