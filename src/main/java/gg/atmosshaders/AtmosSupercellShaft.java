package gg.atmosshaders;

/**
 * Create: Atmospherics' supercell rain shaft sits 1.4 storm radii ahead of the cloud, is wider (0.8 r) than the
 * cloud's underside (0.45 r) and reaches up to y 186, 36 blocks above that underside, so it stands beside the cloud
 * and pokes out through its flank. While a supercell cloud is drawn, the shaft's vertices are moved under the cloud:
 * centred just ahead of the middle, narrow enough to fit inside the underside, top tucked into the cloud base.
 * Render thread only.
 */
public final class AtmosSupercellShaft {
  private static final double BASE = 186.0, UNDERSIDE = BASE - 36.0;
  public static boolean active, shaftQuad;
  private static double ocx, ocz, ncx, ncz, scale;

  private AtmosSupercellShaft() {}

  public static void begin(double cx, double cz, double radius, double headingX, double headingZ) {
    ocx = cx + headingX * radius * 1.4; ocz = cz + headingZ * radius * 1.4;
    ncx = cx + headingX * radius * 0.15; ncz = cz + headingZ * radius * 0.15;
    scale = 0.38 / 0.8;
    active = true;
  }

  public static void end() { active = false; shaftQuad = false; }

  /** The shaft's quads run from the ground up to exactly y 186 (the cloud's rings never end there). */
  public static boolean isShaft(double y0, double y1, double y2, double y3) {
    return active && y2 == BASE && y3 == BASE && y0 == y1 && y0 < BASE - 1;
  }

  public static double x(double x) { return ncx + (x - ocx) * scale; }
  public static double z(double z) { return ncz + (z - ocz) * scale; }
  public static double y(double y) { return y == BASE ? UNDERSIDE + 0.5 : y; }
}
