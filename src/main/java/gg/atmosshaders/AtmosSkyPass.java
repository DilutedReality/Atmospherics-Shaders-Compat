package gg.atmosshaders;

/** true while Create: Atmospherics draws its sky-pass events (RareEventRenderer.renderSkyInSkyPass). Render thread only. */
public final class AtmosSkyPass {
  public static boolean active;

  private AtmosSkyPass() {}
}
