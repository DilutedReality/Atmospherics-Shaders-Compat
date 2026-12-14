package gg.atmosshaders;

/**
 * Colour for Create: Atmospherics tornado / waterspout funnels under a shader pack (render thread only).
 * Atmospherics' own tornado shader (dust, storm tint, shading) is bypassed by shader packs, and its shader-pack path
 * draws the funnel near-white, which the pack's storm fog turns flat lavender. While a twister funnel is being drawn,
 * each vertex gets a storm-grey funnel colour that turns dusty brown near the ground (land) or cool blue-grey (over
 * water), keeping Atmospherics' own light/dark variation.
 */
public final class AtmosFunnelTint {
  public static boolean active;
  /** true while a tornado/waterspout funnel is drawn under a shader pack: draw Atmospherics' real cube tornado instead. */
  public static boolean cubes;
  public static double groundY;
  public static float wet;
  /** true while any tornado/waterspout funnel is drawn (with or without shaders); wet/grade below are then current. */
  public static boolean twister;
  /** Fujita grade (1..5) of the twister being drawn. */
  public static double grade = 1;

  private AtmosFunnelTint() {}

  /**
   * Shader-pack cube tornado colour (multiplies Atmospherics' cube vertex colour divided by its ~0.42 base, so its
   * per-cube shading stays): land F1 light grey .. F5 dark storm grey; on water bright blue-white spray .. F5 heavy
   * blue-grey.
   */
  public static float[] packCubeColour(double grade, double wet) {
    float k = severity(grade), w = (float) Math.max(0, Math.min(1, wet));
    float g = lerp(0.80f, 0.30f, k);
    float r = lerp(g, lerp(0.86f, 0.40f, k), w), gg = lerp(g, lerp(0.91f, 0.46f, k), w), b = lerp(g * 1.04f, lerp(0.99f, 0.56f, k), w);
    return new float[] {r / 0.42f, gg / 0.42f, b / 0.42f};
  }

  /** 0 for F1 .. 1 for F5. */
  public static float severity(double grade) {
    return (float) Math.max(0, Math.min(1, (grade - 1) / 4.0));
  }

  /**
   * Colour multiplier for Atmospherics' cube tornado (TornadoRenderer), replacing its own: F1 light grey down to F5 dark
   * grey; waterspouts keep their bright spray tint at F1 and darken to a heavy blue-grey at F5.
   */
  public static float[] cubeColour(double grade, double wet, float daylight) {
    float k = severity(grade), w = (float) Math.max(0, Math.min(1, wet));
    float dry = lerp(0.72f, 0.26f, k);
    float spout = lerp(1.0f, 0.42f, k);
    return new float[] {lerp(dry, 2.7f * spout, w) * daylight, lerp(dry, 2.9f * spout, w) * daylight, lerp(dry * 1.04f, 3.15f * spout, w) * daylight};
  }

  /** in: Atmospherics' colour for this vertex (r, g, b); out: written back into rgb. */
  public static void tint(double y, float[] rgb) {
    double h = y - groundY;
    float dust = (float) Math.max(0, Math.min(1, 1 - h / 28.0)); // debris cloud in the lowest ~28 blocks
    // dry funnel: dark storm grey, dusty brown at the base
    float dr = lerp(0.40f, 0.50f, dust * 0.85f), dg = lerp(0.40f, 0.40f, dust * 0.85f), db = lerp(0.43f, 0.30f, dust * 0.85f);
    // waterspout: cool blue-grey, a little lighter
    float wr = 0.56f, wg = 0.61f, wb = 0.67f;
    float r = lerp(dr, wr, wet), g = lerp(dg, wg, wet), b = lerp(db, wb, wet);
    float shade = Math.max(0.6f, Math.min(1.15f, (rgb[0] + rgb[1] + rgb[2]) / 3f / 0.9f)); // keep Atmospherics' variation
    shade *= lerp(1.25f, 0.62f, severity(grade)); // F1 light grey .. F5 dark grey
    rgb[0] = Math.min(1, r * shade); rgb[1] = Math.min(1, g * shade); rgb[2] = Math.min(1, b * shade);
  }

  private static float lerp(float a, float b, float t) { return a + (b - a) * t; }
}
