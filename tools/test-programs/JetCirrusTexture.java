/*
 * Parts of this file are translated from Create: Atmospherics' shaders (assets/aeronauticswinds/shaders/include/fx_noise.glsl,
 * shaders/include/fx_pixel.glsl and shaders/core/aw_jet.fsh): the hash, value noise and fbm, the jet cirrus density,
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
 * usage: JetCirrusTexture <out png> [preview png]
 * Bakes Create: Atmospherics' jet stream cirrus (shaders/core/aw_jet.fsh) into a texture a shader pack can draw:
 * the same fbm veil + fibres + ripple density, the same 4x4 Bayer dither and power-of-two opacity steps
 * (fx_pixel.glsl awStepAlpha), evaluated for the event's full strength (vertex alpha 0.5).
 *   U: along the jet, 16 shader u-units (1024 blocks) per repeat, one texel = 2 blocks; tiles seamlessly.
 *   V: across one lane, v = -1 .. 1.
 * The noise is the shader's value noise with its lattice wrapped in u (frequencies nudged to whole numbers of
 * cells per repeat: 0.35 -> 0.375, 0.9 -> 0.875, ripple 7.0 -> 2*pi*18/16).
 */
public class JetCirrusTexture {
  static final int W = 512, H = 32;
  static final double PERIOD = 16.0;
  static final float[] BAYER = {0, 8, 2, 10, 12, 4, 14, 6, 3, 11, 1, 9, 15, 7, 13, 5};

  static double fract(double x) { return x - Math.floor(x); }

  static double hash(double x, double y) {
    double px = fract(x * 123.34), py = fract(y * 456.21);
    double d = px * (px + 45.32) + py * (py + 45.32);
    px += d; py += d;
    return fract(px * py);
  }

  /** value noise; the lattice repeats every wrapX cells in x */
  static double noise(double x, double y, int wrapX) {
    double ix = Math.floor(x), iy = Math.floor(y), fx = x - ix, fy = y - iy;
    double ux = fx * fx * (3 - 2 * fx), uy = fy * fy * (3 - 2 * fy);
    double x0 = Math.floorMod((long) ix, (long) wrapX), x1 = Math.floorMod((long) ix + 1, (long) wrapX);
    double a = hash(x0, iy), b = hash(x1, iy), c = hash(x0, iy + 1), d = hash(x1, iy + 1);
    return (a + (b - a) * ux) + ((c + (d - c) * ux) - (a + (b - a) * ux)) * uy;
  }

  static double fbm(double x, double y, int wrapX) {
    double v = 0, a = 0.5;
    for (int i = 0; i < 5; i++) {
      v += a * noise(x, y, wrapX);
      x = x * 2 + 17.1; y = y * 2.03 + 9.7; wrapX *= 2;
      a *= 0.5;
    }
    return v;
  }

  static double smoothstep(double e0, double e1, double x) {
    double t = Math.max(0, Math.min(1, (x - e0) / (e1 - e0)));
    return t * t * (3 - 2 * t);
  }

  static double seam(double b) { return 0.5 + (b - 0.5) * 0.5; }

  static double stepAlpha(double a, double b) {
    if (a <= 0.004) return 0;
    if (a < 0.0625) return a * 16 > seam(b) ? 0.0625 : 0;
    return Math.pow(2, Math.min(0, Math.floor(Math.log(a) / Math.log(2) + seam(b))));
  }

  static double density(double u, double v) {
    double veil = fbm(u * 0.375, v * 1.4, 6);
    double fibres = fbm(u * 0.875, v * 7.0 + veil * 2.0, 14);
    double ripple = 0.78 + 0.22 * Math.sin(u * (2 * Math.PI * 18 / PERIOD) + veil * 6.0 + v * 1.5);
    return smoothstep(0.38, 0.72, veil * 0.75 + fibres * 0.45) * Math.exp(-v * v * 1.6) * ripple;
  }

  public static void main(String[] args) throws Exception {
    BufferedImage img = new BufferedImage(W, H, BufferedImage.TYPE_INT_ARGB);
    double sum = 0;
    for (int y = 0; y < H; y++) for (int x = 0; x < W; x++) {
      double u = (x + 0.5) / W * PERIOD, v = -1 + (y + 0.5) / H * 2;
      double b = (BAYER[(x & 3) + (y & 3) * 4] + 0.5) / 16.0;
      double a = Math.min(1.0, stepAlpha(Math.max(0, Math.min(1, density(u, v) * 0.5)), b) / 0.5);
      sum += a;
      img.setRGB(x, y, ((int) Math.round(a * 255) << 24) | 0xFFFFFF);
    }
    File out = new File(args[0]); out.getParentFile().mkdirs();
    ImageIO.write(img, "png", out);
    System.out.printf("jet cirrus texture %dx%d, mean opacity %.3f -> %s%n", W, H, sum / (W * H), out);
    if (args.length > 1) { // what it looks like over a sky colour, enlarged
      int s = 4;
      BufferedImage pv = new BufferedImage(W * s, H * s * 3, BufferedImage.TYPE_INT_RGB);
      for (int y = 0; y < H * s * 3; y++) for (int x = 0; x < W * s; x++) {
        int a = img.getRGB(x / s, (y / s) % H) >>> 24;
        double t = a / 255.0 * 0.5;
        int r = (int) (0x4a + (0xf2 - 0x4a) * t), g = (int) (0x7f + (0xf7 - 0x7f) * t), bl = (int) (0xd0 + (0xff - 0xd0) * t);
        pv.setRGB(x, y, (r << 16) | (g << 8) | bl);
      }
      ImageIO.write(pv, "png", new File(args[1]));
    }
  }
}
