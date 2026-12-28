package gg.atmosshaders;

import java.lang.reflect.Field;

/**
 * Create: Atmospherics 2.1 draws the eclipse moon through PackSafe.elements with its new static flag PackSafe.unlit
 * set: no light and a downward normal, so the disc stays dark under a shader pack. Our PackSafe patches must leave
 * that branch alone. 2.0 has no such flag, so it is looked up once by name and counts as false when missing.
 */
public final class AtmosPackSafeUnlit {
  private static Field field;
  private static boolean looked;

  private AtmosPackSafeUnlit() {}

  public static boolean unlit() {
    if (!looked) {
      looked = true;
      try {
        Field f = Class.forName("com.enzonic.aeronauticswinds.client.PackSafe").getField("unlit");
        field = f.getType() == boolean.class ? f : null;
      } catch (Throwable t) {
        field = null;
      }
    }
    if (field == null) return false;
    try {
      return field.getBoolean(null);
    } catch (Throwable t) {
      return false;
    }
  }
}
