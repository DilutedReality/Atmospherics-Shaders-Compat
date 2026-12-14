/*
 * Parts of this file are translated from Create: Atmospherics' shaders (assets/aeronauticswinds/shaders/include/fx_pixel.glsl):
 * the 4x4 Bayer table, awSeam and awStepAlpha. Those parts are under this licence:
 *
 * MIT License
 *
 * Copyright (c) 2026 enzonic
 *
 * Permission is hereby granted, free of charge, to any person obtaining a copy
 * of this software and associated documentation files (the "Software"), to deal
 * in the Software without restriction, including without limitation the rights
 * to use, copy, modify, merge, publish, distribute, sublicense, and/or sell
 * copies of the Software, and to permit persons to whom the Software is
 * furnished to do so, subject to the following conditions:
 *
 * The above copyright notice and this permission notice shall be included in all
 * copies or substantial portions of the Software.
 *
 * THE SOFTWARE IS PROVIDED "AS IS", WITHOUT WARRANTY OF ANY KIND, EXPRESS OR
 * IMPLIED, INCLUDING BUT NOT LIMITED TO THE WARRANTIES OF MERCHANTABILITY,
 * FITNESS FOR A PARTICULAR PURPOSE AND NONINFRINGEMENT. IN NO EVENT SHALL THE
 * AUTHORS OR COPYRIGHT HOLDERS BE LIABLE FOR ANY CLAIM, DAMAGES OR OTHER
 * LIABILITY, WHETHER IN AN ACTION OF CONTRACT, TORT OR OTHERWISE, ARISING FROM,
 * OUT OF OR IN CONNECTION WITH THE SOFTWARE OR THE USE OR OTHER DEALINGS IN THE
 * SOFTWARE.
 */
import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.io.File;

/**
 * usage: PixelDitherTextures <out dir> <levels>
 * Writes pixel_00.png .. pixel_NN.png: 4x4 white tiles whose alpha is Create: Atmospherics' pixel-shader opacity for
 * that coverage level (aw_pixel.fsh / fx_pixel.glsl: 4x4 Bayer dither, awStepAlpha power-of-two steps). Drawn on a
 * world-aligned grid they reproduce the shaders-off pixel look with a plain texture a shader pack can render.
 */
public class PixelDitherTextures {
  static final float[] BAYER = {0, 8, 2, 10, 12, 4, 14, 6, 3, 11, 1, 9, 15, 7, 13, 5};

  static float seam(float b) { return 0.5f + (b - 0.5f) * 0.5f; }

  static float stepAlpha(float a, float b) {
    if (a <= 0.004f) return 0;
    if (a < 0.0625f) return a * 16 > seam(b) ? 0.0625f : 0;
    return (float) Math.pow(2, Math.min(0, Math.floor(Math.log(a) / Math.log(2) + seam(b))));
  }

  public static void main(String[] args) throws Exception {
    File out = new File(args[0]); out.mkdirs();
    int levels = Integer.parseInt(args[1]);
    for (int k = 0; k < levels; k++) {
      float a = (k + 0.5f) / levels;
      BufferedImage img = new BufferedImage(4, 4, BufferedImage.TYPE_INT_ARGB);
      for (int y = 0; y < 4; y++) for (int x = 0; x < 4; x++) {
        float b = (BAYER[x + y * 4] + 0.5f) / 16f;
        int al = Math.round(stepAlpha(a, b) * 255);
        img.setRGB(x, y, (al << 24) | 0xFFFFFF);
      }
      ImageIO.write(img, "png", new File(out, String.format("pixel_%02d.png", k)));
    }
  }
}
