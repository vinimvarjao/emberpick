/*
 * Emberpick - a replacement home screen for Fire TV.
 * Copyright (C) 2026 Homestead contributors
 *
 * This program is free software: you can redistribute it and/or modify it under the terms
 * of the GNU General Public License as published by the Free Software Foundation, either
 * version 3 of the License, or (at your option) any later version. It is distributed in
 * the hope that it will be useful, but WITHOUT ANY WARRANTY; without even the implied
 * warranty of MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE. See the GNU General
 * Public License for more details. You should have received a copy of the GNU General
 * Public License along with this program. If not, see <https://www.gnu.org/licenses/>.
 */
import java.awt.*;
import java.awt.geom.*;
import java.awt.image.BufferedImage;
import java.io.File;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import javax.imageio.ImageIO;

/**
 * Generates the launcher icon and the Leanback banner, so the art lives in source rather than
 * as binaries. Emberpick and Timeline TV share one look: the app's near-black with its warm glow
 * in two corners, a mark in the accent colour with its subject cut out of it, and under it the
 * line of light that marks the focus in both apps. Only mark() and WORD differ.
 *
 * Run:  java tools/MakeArt.java <outDir>
 */
public final class MakeArt {

    private static final Color BG = new Color(0x141110), TEXT = new Color(0xF7F2EC);
    private static final Color ACCENT = new Color(0xFFAE45), TOP = new Color(0xFFC673), LOW = new Color(0xFF8A3A);

    /** "Emberpick" in Roboto Medium at size 1000, as outlines: the banner needs no font installed. */
    private static final String WORD = "M73 0L73 -711L534 -711L534 -612L196 -612L196 -415L488 -415L488 -318L196 -318L196 -99L538 "
            + "-99L538 0L73 0ZM846 -441Q774 -441 745 -383L745 0L627 0L627 -528L738 -528L741 -473Q797 -538 "
            + "894 -538Q999 -538 1039 -457Q1097 -538 1201 -538Q1282 -538 1328 -493Q1374 -448 1375 -345L1375"
            + " 0L1256 0L1256 -343Q1256 -401 1231 -421Q1205 -441 1161 -441Q1121 -441 1095 -419Q1069 -397 "
            + "1060 -362L1060 0L941 0L941 -342Q941 -397 915 -419Q890 -441 846 -441ZM1960 -259Q1960 -142 "
            + "1908 -66Q1855 10 1755 10Q1663 10 1610 -58L1604 0L1497 0L1497 -750L1615 -750L1615 -477Q1667 "
            + "-538 1754 -538Q1856 -538 1908 -463Q1960 -388 1960 -269L1960 -259ZM1724 -441Q1648 -441 1615 "
            + "-373L1615 -156Q1648 -87 1725 -87Q1791 -87 1816 -137Q1842 -186 1842 -269Q1842 -339 1817 "
            + "-390Q1792 -441 1724 -441ZM2496 -90Q2471 -53 2421 -21Q2372 10 2292 10Q2175 10 2107 -63Q2040 "
            + "-137 2040 -246L2040 -266Q2040 -391 2109 -464Q2178 -538 2279 -538Q2394 -538 2449 -465Q2505 "
            + "-392 2505 -277L2505 -227L2160 -227Q2164 -166 2201 -126Q2237 -85 2300 -85Q2381 -85 2432 "
            + "-151L2496 -90ZM2279 -443Q2230 -443 2200 -409Q2170 -375 2162 -314L2387 -314L2387 -323Q2385 "
            + "-369 2361 -406Q2338 -443 2279 -443ZM2825 -424Q2743 -424 2715 -361L2715 0L2597 0L2597 "
            + "-528L2710 -528L2713 -469Q2755 -538 2832 -538Q2856 -538 2874 -532L2873 -420Q2849 -424 2825 "
            + "-424ZM3206 10Q3119 10 3066 -47L3066 203L2948 203L2948 -528L3057 -528L3062 -475Q3115 -538 "
            + "3205 -538Q3305 -538 3358 -464Q3411 -390 3411 -269L3411 -259Q3411 -144 3358 -67Q3305 10 3206 "
            + "10ZM3171 -441Q3098 -441 3066 -380L3066 -147Q3099 -85 3172 -85Q3236 -85 3264 -137Q3293 -188 "
            + "3293 -259L3293 -269Q3293 -340 3264 -391Q3235 -441 3171 -441ZM3511 -666Q3511 -693 3529 "
            + "-711Q3547 -729 3579 -729Q3610 -729 3628 -711Q3646 -693 3646 -666Q3646 -639 3628 -621Q3610 "
            + "-603 3579 -603Q3547 -603 3529 -621Q3511 -639 3511 -666ZM3637 -528L3637 0L3519 0L3519 "
            + "-528L3637 -528ZM3984 -85Q4027 -85 4057 -111Q4087 -136 4089 -175L4201 -175Q4198 -98 4136 "
            + "-44Q4074 10 3985 10Q3863 10 3804 -68Q3745 -147 3745 -255L3745 -273Q3745 -381 3804 -460Q3864 "
            + "-538 3985 -538Q4081 -538 4140 -482Q4198 -427 4201 -339L4089 -339Q4087 -382 4060 -412Q4032 "
            + "-443 3984 -443Q3912 -443 3887 -389Q3863 -336 3863 -273L3863 -255Q3863 -191 3887 -138Q3911 "
            + "-85 3984 -85ZM4620 0L4463 -227L4410 -173L4410 0L4291 0L4291 -750L4410 -750L4410 -317L4447 "
            + "-364L4593 -528L4736 -528L4539 -309L4757 0L4620 0Z";

    public static void main(String[] a) throws Exception {
        File out = new File(a.length > 0 ? a[0] : ".");
        out.mkdirs();
        ImageIO.write(icon(192), "png", new File(out, "ic_launcher.png"));
        ImageIO.write(banner(640, 360), "png", new File(out, "banner.png"));
        System.out.println("wrote ic_launcher.png (192x192) and banner.png (640x360) to " + out);
    }

    private static BufferedImage icon(int s) {
        BufferedImage img = new BufferedImage(s, s, BufferedImage.TYPE_INT_ARGB);
        Graphics2D g = smooth(img);
        // The ground is drawn through the rounded shape, so the corners stay clear and smooth.
        g.setPaint(new TexturePaint(ground(s, s), new Rectangle(0, 0, s, s)));
        g.fill(new RoundRectangle2D.Float(0, 0, s, s, s * 0.44f, s * 0.44f));
        sign(g, s * 0.5f, s * 0.455f, s * 0.52f);
        g.dispose();
        return img;
    }

    private static BufferedImage banner(int w, int h) {
        BufferedImage img = ground(w, h);
        Graphics2D g = smooth(img);
        float size = h * 0.36f, gap = h * 0.13f;
        Shape word = path(WORD);
        Rectangle2D b = word.getBounds2D();
        double scale = Math.min(h * 0.20 / 1000 * 1.0, (w * 0.86 - size - gap) / b.getWidth());
        double left = (w - size - gap - b.getWidth() * scale) / 2;
        sign(g, (float) left + size / 2, h * 0.475f, size);
        AffineTransform t = new AffineTransform();
        // Capitals are 711 units tall: centred on the mark.
        t.translate(left + size + gap, h * 0.475 + 355 * scale);
        t.scale(scale, scale);
        t.translate(-b.getX(), 0);
        g.setColor(TEXT);
        g.fill(t.createTransformedShape(word));
        g.dispose();
        return img;
    }

    /** Near-black, warm in the top right corner and fainter and redder in the bottom left. */
    private static BufferedImage ground(int w, int h) {
        BufferedImage img = new BufferedImage(w, h, BufferedImage.TYPE_INT_RGB);
        for (int y = 0; y < h; y++) {
            for (int x = 0; x < w; x++) {
                double u = x / (double) w, v = y / (double) h;
                // A little noise hides the bands that slow, dark gradients leave.
                double n = ((x * 7919 + y * 104729 + x * y * 31) % 256 / 256.0 - 0.5) * 1.2;
                double warm = 0.75 * reach(1 - u, v), red = 0.45 * reach(u, 1 - v);
                int rgb = 0;
                for (int i = 16; i >= 0; i -= 8) {
                    double c = BG.getRGB() >> i & 255, acc = ACCENT.getRGB() >> i & 255;
                    c += (acc * 0.55 - c) * warm;
                    c += (acc * 0.35 + (0x7A1010 >> i & 255) * 0.65 - c) * red;
                    rgb |= (int) Math.max(0, Math.min(255, Math.round(c + n))) << i;
                }
                img.setRGB(x, y, rgb);
            }
        }
        return img;
    }

    private static double reach(double dx, double dy) {
        double d = 1 - Math.sqrt(dx * dx / 0.53 + dy * dy / 0.72);
        return d <= 0 ? 0 : d * Math.sqrt(d);
    }

    /** The mark, with a soft glow behind it and the line of light under it. */
    private static void sign(Graphics2D g, float cx, float cy, float size) {
        glow(g, cx, cy, size * 0.95f, size * 0.95f, 60);
        AffineTransform t = AffineTransform.getTranslateInstance(cx, cy);
        t.scale(size / 100, size / 100);
        Shape m = t.createTransformedShape(mark());
        g.setPaint(new GradientPaint(0, cy - size / 2, TOP, 0, cy + size / 2, LOW));
        g.fill(m);

        float y = cy + size * 0.69f, half = size * 0.36f, thick = size * 0.055f;
        glow(g, cx, y, half * 1.35f, size * 0.17f, 150);
        g.setColor(ACCENT);
        g.fill(new RoundRectangle2D.Float(cx - half, y - thick / 2, 2 * half, thick, thick, thick));
    }

    private static void glow(Graphics2D g, float cx, float cy, float rx, float ry, int alpha) {
        AffineTransform old = g.getTransform();
        g.translate(cx, cy);
        g.scale(rx, ry);
        int c = ACCENT.getRGB() & 0xFFFFFF;
        g.setPaint(new RadialGradientPaint(0, 0, 1, new float[] { 0f, .5f, 1f }, new Color[] {
                new Color(alpha << 24 | c, true), new Color(alpha / 3 << 24 | c, true), new Color(c, true) }));
        g.fill(new Rectangle2D.Float(-1, -1, 2, 2));
        g.setTransform(old);
    }

    /** A home with an ember burning in it, in a box of 100 centred on 0,0. */
    private static Shape mark() {
        Area house = rounded(path("M0 -39L36 -9L36 39L-36 39L-36 -9Z"), 11);
        Path2D flame = path("M3 -21C6 -7 23 0 23 18C23 31 13 38 0 38C-13 38 -23 31 -23 18"
                + "C-23 8 -17 3 -13 -5C-10 0 -9 3 -7 5C-4 -3 0 -11 3 -21Z");
        house.subtract(new Area(flame));
        return house;
    }

    /** A shape with its corners rounded by r. */
    private static Area rounded(Shape s, float r) {
        Area a = new Area(new BasicStroke(2 * r, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND).createStrokedShape(s));
        a.add(new Area(s));
        return a;
    }

    private static Path2D path(String d) {
        Path2D.Float p = new Path2D.Float(Path2D.WIND_NON_ZERO);
        Matcher m = Pattern.compile("([MLQCZ])([-0-9 ]*)").matcher(d);
        while (m.find()) {
            String[] s = m.group(2).trim().split(" +");
            float[] n = new float[6];
            for (int i = 0; i < s.length && !s[i].isEmpty(); i++) n[i] = Float.parseFloat(s[i]);
            switch (m.group(1).charAt(0)) {
                case 'M': p.moveTo(n[0], n[1]); break;
                case 'L': p.lineTo(n[0], n[1]); break;
                case 'Q': p.quadTo(n[0], n[1], n[2], n[3]); break;
                case 'C': p.curveTo(n[0], n[1], n[2], n[3], n[4], n[5]); break;
                default: p.closePath();
            }
        }
        return p;
    }

    private static Graphics2D smooth(BufferedImage img) {
        Graphics2D g = img.createGraphics();
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        g.setRenderingHint(RenderingHints.KEY_RENDERING, RenderingHints.VALUE_RENDER_QUALITY);
        g.setRenderingHint(RenderingHints.KEY_STROKE_CONTROL, RenderingHints.VALUE_STROKE_PURE);
        return g;
    }
}
