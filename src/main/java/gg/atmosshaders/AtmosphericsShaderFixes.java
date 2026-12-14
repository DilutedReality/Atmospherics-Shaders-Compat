package gg.atmosshaders;

import net.neoforged.fml.common.Mod;

/**
 * Atmospherics Shader Fixes: Create: Atmospherics' weather events under Iris shader packs, made to look like they do
 * without shaders. Everything is done by the client mixins in atmospherics_shader_fixes.mixins.json; this class only
 * registers the mod.
 */
@Mod(AtmosphericsShaderFixes.ID)
public final class AtmosphericsShaderFixes {
  public static final String ID = "atmospherics_shader_fixes";
}
