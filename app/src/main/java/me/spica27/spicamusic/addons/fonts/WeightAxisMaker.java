package me.spica27.spicamusic.addons.fonts;

import java.io.ByteArrayOutputStream;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;

/**
 * Turns a normal (single weight) TrueType font into a variable font with a weight axis, so any
 * weight between {@link #MIN_WEIGHT} and {@link #MAX_WEIGHT} can be drawn smoothly.
 *
 * <p>The original outlines stay as they are (they are the font's own weight). Two extra "masters"
 * are written as glyph variations (the gvar table): a bolder one (every outline moved outward) and
 * a lighter one (moved inward). The idea is the same as FreeType's outline emboldening, but it is
 * stored in the font, so the weight can change smoothly and the system draws it like any variable
 * font. Spacing changes with the weight, so the gaps between letters stay the same.
 *
 * <p>This is an approximation. A designed bold is always better. It works with TrueType outlines
 * (.ttf with a glyf table). Fonts with CFF outlines (some .otf) and fonts that are already
 * variable are not changed: {@link #make} returns null for them.
 *
 * <p>Plain Java without Android classes, so it can be tested on a computer.
 */
public final class WeightAxisMaker {
    public static final int MIN_WEIGHT = 100;
    public static final int MAX_WEIGHT = 900;

    // Outline move per side, in em, at the end of the axis (limits). Bold: stems get thicker by 2 x this.
    private static final double BOLD_MIN_EM = 0.020;
    private static final double BOLD_MAX_EM = 0.035;
    private static final double BOLD_DEFAULT_EM = 0.030;
    private static final double LIGHT_MAX_EM = 0.035;
    // A corner is never pushed further than this many times the move (very sharp corners).
    private static final double MITER_LIMIT = 2.0;

    private WeightAxisMaker() {}

    /**
     * One normal font file at the given weight (100 to 900): the same outlines as the variable font
     * would have at that weight, but as a plain static font that every Android version loads.
     * Returns null when this font cannot be changed.
     */
    public static byte[] instance(byte[] font, int weight) {
        try {
            byte[] ttf = prepared(font);
            return ttf == null ? null : new Maker(ttf).makeInstance(weight);
        } catch (RuntimeException e) {
            return null;
        }
    }

    /** The variable font bytes, or null when this font cannot be changed. */
    public static byte[] make(byte[] font) {
        try {
            byte[] ttf = prepared(font);
            return ttf == null ? null : new Maker(ttf).build();
        } catch (RuntimeException e) {
            return null;
        }
    }

    /** The font as a TrueType font (CFF outlines are converted), or null when that is not possible. */
    public static byte[] toTrueType(byte[] font) {
        try {
            return prepared(font);
        } catch (RuntimeException e) {
            return null;
        }
    }

    /** The font as TrueType: a font with CFF outlines (some .otf) is converted first. */
    private static byte[] prepared(byte[] font) {
        return CffToTrueType.isCff(font) ? CffToTrueType.convert(font) : font;
    }

    private static int tag(String s) {
        return (s.charAt(0) << 24) | (s.charAt(1) << 16) | (s.charAt(2) << 8) | s.charAt(3);
    }

    private static final class Table {
        final int offset;
        final int length;

        Table(int offset, int length) {
            this.offset = offset;
            this.length = length;
        }
    }

    static final class Maker {
        final byte[] f;
        final Map<Integer, Table> tables = new TreeMap<>(Integer::compareUnsigned);
        int numGlyphs;
        int upem;
        int locaFormat;
        int numHMetrics;
        int defaultWeight;
        int[] loca;
        int glyfOffset;
        int hmtxOffset;
        double eBold;
        double eLight;

        Maker(byte[] font) {
            this.f = font;
        }

        int u8(int p) {
            return f[p] & 0xFF;
        }

        int u16(int p) {
            return ((f[p] & 0xFF) << 8) | (f[p + 1] & 0xFF);
        }

        int s16(int p) {
            return (short) u16(p);
        }

        long u32(int p) {
            return ((long) u16(p) << 16) | u16(p + 2);
        }

        byte[] build() {
            if (!prepare()) return null;
            byte[][] glyphData = new byte[numGlyphs][];
            for (int g = 0; g < numGlyphs; g++) glyphData[g] = glyphVariations(g, eBold, eLight);
            byte[] gvar = buildGvar(glyphData, eLight != 0);
            byte[] fvar = buildFvar();
            return assemble(fvar, gvar);
        }

        boolean prepare() {
            if (f.length < 12) return false;
            int sfnt = (int) u32(0);
            // 0x00010000 = TrueType, 'true' = old Apple TrueType. 'OTTO' (CFF) and 'ttcf' are not supported.
            if (sfnt != 0x00010000 && sfnt != tag("true")) return false;
            int n = u16(4);
            for (int i = 0; i < n; i++) {
                int p = 12 + 16 * i;
                tables.put((int) u32(p), new Table((int) u32(p + 8), (int) u32(p + 12)));
            }
            for (String need : new String[] {"glyf", "loca", "head", "maxp", "hhea", "hmtx"}) {
                if (!tables.containsKey(tag(need))) return false;
            }
            if (tables.containsKey(tag("fvar")) || tables.containsKey(tag("gvar")) || tables.containsKey(tag("CFF "))) return false;

            int head = tables.get(tag("head")).offset;
            upem = u16(head + 18);
            locaFormat = s16(head + 50);
            numGlyphs = u16(tables.get(tag("maxp")).offset + 4);
            numHMetrics = u16(tables.get(tag("hhea")).offset + 34);
            hmtxOffset = tables.get(tag("hmtx")).offset;
            glyfOffset = tables.get(tag("glyf")).offset;
            if (upem < 16 || numGlyphs < 1 || numHMetrics < 1) return false;
            int wc = 400;
            Table os2 = tables.get(tag("OS/2"));
            if (os2 != null && os2.length >= 6) wc = u16(os2.offset + 4);
            // The font's own weight is the default of the axis. Keep room on both sides.
            defaultWeight = Math.max(MIN_WEIGHT + 100, Math.min(MAX_WEIGHT - 100, wc));

            Table locaT = tables.get(tag("loca"));
            loca = new int[numGlyphs + 1];
            for (int g = 0; g <= numGlyphs; g++) {
                loca[g] = locaFormat == 0 ? u16(locaT.offset + 2 * g) * 2 : (int) u32(locaT.offset + 4 * g);
            }

            // Measure how thick the strokes are, so thin weights never eat the thinnest lines.
            double stem = measureStem();
            double thin = measureThinnest(stem);
            eBold = (stem > 0 ? Math.max(BOLD_MIN_EM * upem, Math.min(BOLD_MAX_EM * upem, 0.33 * stem)) : BOLD_DEFAULT_EM * upem);
            eLight = thin > 0 ? -Math.min(LIGHT_MAX_EM * upem, 0.35 * thin) : -0.010 * upem;
            return true;
        }

        /** Outline move per side for a weight (0 = the font's own weight). */
        double moveAt(int weight) {
            int w = Math.max(MIN_WEIGHT, Math.min(MAX_WEIGHT, weight));
            if (w == defaultWeight) return 0;
            if (w > defaultWeight) return eBold * (w - defaultWeight) / (double) (MAX_WEIGHT - defaultWeight);
            return eLight * (defaultWeight - w) / (double) (defaultWeight - MIN_WEIGHT);
        }

        /** Points of a simple glyph (x, y), contour end indexes, or the component count of a composite. */
        final class Glyph {
            int[] x = new int[0];
            int[] y = new int[0];
            int[] ends = new int[0];
            boolean[] on = new boolean[0];
            int points; // outline points, or components for a composite
            boolean composite;
            int compEnd; // composite: end of the component records (relative to the glyph start)
            int lastFlagsAt; // composite: where the flags of the last component are (relative)
        }

        Glyph readGlyph(int g) {
            Glyph r = new Glyph();
            int start = loca[g];
            int end = loca[g + 1];
            if (end <= start) return r;
            int p = glyfOffset + start;
            int nC = s16(p);
            p += 10;
            if (nC < 0) {
                r.composite = true;
                int flags;
                do {
                    r.lastFlagsAt = p - (glyfOffset + start);
                    flags = u16(p);
                    p += 4;
                    p += (flags & 0x0001) != 0 ? 4 : 2;
                    if ((flags & 0x0008) != 0) p += 2;
                    else if ((flags & 0x0040) != 0) p += 4;
                    else if ((flags & 0x0080) != 0) p += 8;
                    r.points++;
                } while ((flags & 0x0020) != 0);
                r.compEnd = p - (glyfOffset + start);
                return r;
            }
            if (nC == 0) return r;
            r.ends = new int[nC];
            for (int i = 0; i < nC; i++) {
                r.ends[i] = u16(p);
                p += 2;
            }
            int np = r.ends[nC - 1] + 1;
            int instr = u16(p);
            p += 2 + instr;
            int[] flags = new int[np];
            for (int i = 0; i < np; ) {
                int fl = u8(p++);
                flags[i++] = fl;
                if ((fl & 0x08) != 0) {
                    int rep = u8(p++);
                    while (rep-- > 0 && i < np) flags[i++] = fl;
                }
            }
            r.x = new int[np];
            r.y = new int[np];
            r.on = new boolean[np];
            for (int i = 0; i < np; i++) r.on[i] = (flags[i] & 1) != 0;
            int v = 0;
            for (int i = 0; i < np; i++) {
                int fl = flags[i];
                if ((fl & 0x02) != 0) {
                    int d = u8(p++);
                    v += (fl & 0x10) != 0 ? d : -d;
                } else if ((fl & 0x10) == 0) {
                    v += s16(p);
                    p += 2;
                }
                r.x[i] = v;
            }
            v = 0;
            for (int i = 0; i < np; i++) {
                int fl = flags[i];
                if ((fl & 0x04) != 0) {
                    int d = u8(p++);
                    v += (fl & 0x20) != 0 ? d : -d;
                } else if ((fl & 0x20) == 0) {
                    v += s16(p);
                    p += 2;
                }
                r.y[i] = v;
            }
            r.points = np;
            return r;
        }

        int originalLsb(int g) {
            if (g < numHMetrics) return s16(hmtxOffset + 4 * g + 2);
            return s16(hmtxOffset + 4 * numHMetrics + 2 * (g - numHMetrics));
        }

        byte[] makeInstance(int weight) {
            if (!prepare()) return null;
            double e = moveAt(weight);
            ByteArrayOutputStream glyf = new ByteArrayOutputStream();
            int[] newLoca = new int[numGlyphs + 1];
            int[] adv = new int[numHMetrics];
            int[] lsbs = new int[numGlyphs];
            int gxMin = Integer.MAX_VALUE;
            int gyMin = Integer.MAX_VALUE;
            int gxMax = Integer.MIN_VALUE;
            int gyMax = Integer.MIN_VALUE;
            for (int g = 0; g < numGlyphs; g++) {
                newLoca[g] = glyf.size();
                Glyph gl = readGlyph(g);
                int a = advance(g);
                int newAdv = Math.max(0, a + (a > 0 ? (int) Math.max(Math.round(2 * e), -a) : 0));
                lsbs[g] = originalLsb(g);
                int start = loca[g];
                int end = loca[g + 1];
                if (end > start) {
                    if (gl.composite) {
                        int base = glyfOffset + start;
                        byte[] bytes = Arrays.copyOfRange(f, base, base + gl.compEnd);
                        // No instructions after the components: the hinting tables are not kept.
                        int fl = ((bytes[gl.lastFlagsAt] & 0xFF) << 8) | (bytes[gl.lastFlagsAt + 1] & 0xFF);
                        fl &= ~0x0100;
                        bytes[gl.lastFlagsAt] = (byte) (fl >> 8);
                        bytes[gl.lastFlagsAt + 1] = (byte) fl;
                        glyf.write(bytes, 0, bytes.length);
                        int xMin = s16(base + 2);
                        int yMin = s16(base + 4);
                        int xMax = s16(base + 6);
                        int yMax = s16(base + 8);
                        gxMin = Math.min(gxMin, xMin);
                        gyMin = Math.min(gyMin, yMin);
                        gxMax = Math.max(gxMax, xMax);
                        gyMax = Math.max(gyMax, yMax);
                    } else if (gl.points > 0) {
                        int[][] d = deltas(gl, a, e);
                        int n = gl.points;
                        int[] nx = new int[n];
                        int[] ny = new int[n];
                        int xMin = Integer.MAX_VALUE;
                        int yMin = Integer.MAX_VALUE;
                        int xMax = Integer.MIN_VALUE;
                        int yMax = Integer.MIN_VALUE;
                        for (int i = 0; i < n; i++) {
                            nx[i] = gl.x[i] + d[0][i];
                            ny[i] = gl.y[i] + d[1][i];
                            xMin = Math.min(xMin, nx[i]);
                            yMin = Math.min(yMin, ny[i]);
                            xMax = Math.max(xMax, nx[i]);
                            yMax = Math.max(yMax, ny[i]);
                        }
                        int[] bb = new int[4];
                        encodeSimple(glyf, gl.ends, nx, ny, gl.on, bb);
                        xMin = bb[0];
                        yMin = bb[1];
                        xMax = bb[2];
                        yMax = bb[3];
                        lsbs[g] = xMin;
                        gxMin = Math.min(gxMin, xMin);
                        gyMin = Math.min(gyMin, yMin);
                        gxMax = Math.max(gxMax, xMax);
                        gyMax = Math.max(gyMax, yMax);
                    }
                    while (glyf.size() % 4 != 0) glyf.write(0);
                }
                if (g < numHMetrics) adv[g] = newAdv;
            }
            newLoca[numGlyphs] = glyf.size();

            ByteArrayOutputStream locaOut = new ByteArrayOutputStream();
            for (int v : newLoca) w32(locaOut, v);
            ByteArrayOutputStream hmtx = new ByteArrayOutputStream();
            for (int g = 0; g < numHMetrics; g++) {
                w16(hmtx, adv[g]);
                w16(hmtx, lsbs[g]);
            }
            for (int g = numHMetrics; g < numGlyphs; g++) w16(hmtx, lsbs[g]);

            Map<Integer, byte[]> out = new TreeMap<>(Integer::compareUnsigned);
            for (Map.Entry<Integer, Table> en : tables.entrySet()) {
                int t = en.getKey();
                if (t == tag("DSIG") || t == tag("hdmx") || t == tag("LTSH") || t == tag("VDMX")
                        || t == tag("fpgm") || t == tag("prep") || t == tag("cvt ")) continue;
                out.put(t, Arrays.copyOfRange(f, en.getValue().offset, en.getValue().offset + en.getValue().length));
            }
            out.put(tag("glyf"), glyf.toByteArray());
            out.put(tag("loca"), locaOut.toByteArray());
            out.put(tag("hmtx"), hmtx.toByteArray());
            byte[] head = out.get(tag("head"));
            head[50] = 0; // long loca offsets
            head[51] = 1;
            if (gxMin != Integer.MAX_VALUE) {
                head[36] = (byte) (gxMin >> 8);
                head[37] = (byte) gxMin;
                head[38] = (byte) (gyMin >> 8);
                head[39] = (byte) gyMin;
                head[40] = (byte) (gxMax >> 8);
                head[41] = (byte) gxMax;
                head[42] = (byte) (gyMax >> 8);
                head[43] = (byte) gyMax;
            }
            byte[] os2 = out.get(tag("OS/2"));
            if (os2 != null && os2.length >= 6) {
                os2[4] = (byte) (weight >> 8);
                os2[5] = (byte) weight;
            }
            return writeFont(out, 0x00010000);
        }

        /** Glyph index of a character, or 0. Reads the cmap (formats 4 and 12). */
        int glyphFor(int cp) {
            Table t = tables.get(tag("cmap"));
            if (t == null) return 0;
            int n = u16(t.offset + 2);
            int best = -1;
            int bestRank = -1;
            for (int i = 0; i < n; i++) {
                int rec = t.offset + 4 + 8 * i;
                int pid = u16(rec);
                int eid = u16(rec + 2);
                int rank = (pid == 3 && eid == 10) ? 4 : (pid == 3 && eid == 1) ? 3 : (pid == 0) ? 2 : -1;
                if (rank > bestRank) {
                    bestRank = rank;
                    best = t.offset + (int) u32(rec + 4);
                }
            }
            if (best < 0) return 0;
            int format = u16(best);
            if (format == 4) {
                int segX2 = u16(best + 6);
                int endPos = best + 14;
                int startPos = endPos + segX2 + 2;
                int deltaPos = startPos + segX2;
                int rangePos = deltaPos + segX2;
                for (int i = 0; i < segX2 / 2; i++) {
                    if (u16(endPos + 2 * i) >= cp) {
                        int start = u16(startPos + 2 * i);
                        if (start > cp) return 0;
                        int delta = u16(deltaPos + 2 * i);
                        int ro = u16(rangePos + 2 * i);
                        if (ro == 0) return (cp + delta) & 0xFFFF;
                        int g = u16(rangePos + 2 * i + ro + 2 * (cp - start));
                        return g == 0 ? 0 : (g + delta) & 0xFFFF;
                    }
                }
                return 0;
            }
            if (format == 12) {
                long groups = u32(best + 12);
                for (long i = 0; i < groups; i++) {
                    int gp = best + 16 + 12 * (int) i;
                    long a = u32(gp);
                    long b = u32(gp + 4);
                    if (cp >= a && cp <= b) return (int) (u32(gp + 8) + (cp - a));
                }
            }
            return 0;
        }

        /** Widths of the filled parts where a horizontal (alongX = true) line crosses the outline. */
        List<Double> crossings(Glyph gl, boolean horizontalLine, double pos) {
            List<Double> hits = new ArrayList<>();
            int start = 0;
            for (int c = 0; c < gl.ends.length; c++) {
                int end = gl.ends[c];
                for (int i = start; i <= end; i++) {
                    int j = i == end ? start : i + 1;
                    double a1 = horizontalLine ? gl.y[i] : gl.x[i];
                    double a2 = horizontalLine ? gl.y[j] : gl.x[j];
                    if ((a1 <= pos) == (a2 <= pos)) continue;
                    double b1 = horizontalLine ? gl.x[i] : gl.y[i];
                    double b2 = horizontalLine ? gl.x[j] : gl.y[j];
                    hits.add(b1 + (pos - a1) * (b2 - b1) / (a2 - a1));
                }
                start = end + 1;
            }
            java.util.Collections.sort(hits);
            List<Double> widths = new ArrayList<>();
            if (hits.size() % 2 != 0) return widths;
            for (int i = 0; i + 1 < hits.size(); i += 2) {
                double w = hits.get(i + 1) - hits.get(i);
                if (w > 0) widths.add(w);
            }
            return widths;
        }

        double minOf(List<Double> l) {
            double m = 0;
            for (double v : l) if (m == 0 || v < m) m = v;
            return m;
        }

        /** Thickness of a vertical stem (the letter l or I), in font units, or 0 when unknown. */
        double measureStem() {
            for (int cp : new int[] {0x6C, 0x49}) {
                int g = glyphFor(cp);
                if (g <= 0 || g >= numGlyphs) continue;
                Glyph gl = readGlyph(g);
                if (gl.composite || gl.points == 0) continue;
                int minY = Integer.MAX_VALUE;
                int maxY = Integer.MIN_VALUE;
                for (int v : gl.y) {
                    minY = Math.min(minY, v);
                    maxY = Math.max(maxY, v);
                }
                double w = minOf(crossings(gl, true, (minY + maxY) / 2.0 + 0.5));
                if (w > upem * 0.01 && w < upem * 0.3) return w;
            }
            return 0;
        }

        /** The thinnest regular stroke: the stem, or the top and bottom of the letter o (thin in serif fonts). */
        double measureThinnest(double stem) {
            double thin = stem;
            int g = glyphFor(0x6F);
            if (g > 0 && g < numGlyphs) {
                Glyph gl = readGlyph(g);
                if (!gl.composite && gl.points > 0) {
                    int minX = Integer.MAX_VALUE;
                    int maxX = Integer.MIN_VALUE;
                    for (int v : gl.x) {
                        minX = Math.min(minX, v);
                        maxX = Math.max(maxX, v);
                    }
                    double w = minOf(crossings(gl, false, (minX + maxX) / 2.0 + 0.5));
                    if (w > upem * 0.004 && w < upem * 0.3 && (thin == 0 || w < thin)) thin = w;
                }
            }
            return thin;
        }

        int advance(int g) {
            int i = Math.min(g, numHMetrics - 1);
            return u16(hmtxOffset + 4 * i);
        }

        /** The serialized glyph variation data of one glyph, or null when it has none. */
        byte[] glyphVariations(int g, double eBold, double eLight) {
            Glyph gl = readGlyph(g);
            int adv = advance(g);
            int[][] bold = deltas(gl, adv, eBold);
            int[][] light = eLight != 0 ? deltas(gl, adv, eLight) : null;
            List<int[][]> tuples = new ArrayList<>();
            List<Integer> peaks = new ArrayList<>();
            if (!allZero(bold)) {
                tuples.add(bold);
                peaks.add(0);
            }
            if (light != null && !allZero(light)) {
                tuples.add(light);
                peaks.add(1);
            }
            if (tuples.isEmpty()) return null;

            List<byte[]> datas = new ArrayList<>();
            for (int[][] t : tuples) {
                ByteArrayOutputStream o = new ByteArrayOutputStream();
                packDeltas(o, t[0]);
                packDeltas(o, t[1]);
                datas.add(o.toByteArray());
            }
            ByteArrayOutputStream out = new ByteArrayOutputStream();
            int headerSize = 4 + 4 * tuples.size();
            w16(out, 0x8000 | tuples.size()); // shared point numbers follow the headers
            w16(out, headerSize);
            for (int i = 0; i < tuples.size(); i++) {
                w16(out, datas.get(i).length);
                w16(out, peaks.get(i)); // shared tuple index, no flags: uses the shared point numbers
            }
            out.write(0); // shared point numbers: 0 = all points
            for (byte[] d : datas) out.write(d, 0, d.length);
            if (out.size() % 2 != 0) out.write(0);
            return out.toByteArray();
        }

        boolean allZero(int[][] d) {
            for (int[] a : d) for (int v : a) if (v != 0) return false;
            return true;
        }

        /** Per point (x, y) delta for the outline moved by [e] per side, plus the 4 phantom points. */
        int[][] deltas(Glyph gl, int advance, double e) {
            int n = gl.points;
            double[] dx = new double[n + 4];
            double[] dy = new double[n + 4];
            if (!gl.composite && n > 0) {
                // Which side is "out": the biggest contour is an outer one.
                double bestArea = 0;
                int start = 0;
                for (int c = 0; c < gl.ends.length; c++) {
                    double a = area(gl, start, gl.ends[c]);
                    if (Math.abs(a) > Math.abs(bestArea)) bestArea = a;
                    start = gl.ends[c] + 1;
                }
                // Clockwise outer contour (TrueType): the fill is on the right, out is the left side.
                double side = bestArea < 0 ? 1.0 : -1.0;
                start = 0;
                for (int c = 0; c < gl.ends.length; c++) {
                    int end = gl.ends[c];
                    moveContour(gl, start, end, e, side, dx, dy);
                    start = end + 1;
                }
                // Keep the left side bearing: all points move right by e (e is negative for lighter).
                for (int i = 0; i < n; i++) dx[i] += e;
            }
            // Phantom points: 0 left, 1 right (advance), 2 top, 3 bottom.
            if (advance > 0) dx[n + 1] = Math.max(2 * e, -advance); // no change for zero width marks, never below 0
            int[][] r = new int[2][n + 4];
            for (int i = 0; i < n + 4; i++) {
                r[0][i] = (int) Math.round(dx[i]);
                r[1][i] = (int) Math.round(dy[i]);
            }
            return r;
        }

        double area(Glyph gl, int s, int e) {
            double a = 0;
            for (int i = s; i <= e; i++) {
                int j = i == e ? s : i + 1;
                a += (double) gl.x[i] * gl.y[j] - (double) gl.x[j] * gl.y[i];
            }
            return a / 2;
        }

        void moveContour(Glyph gl, int s, int e, double amount, double side, double[] dx, double[] dy) {
            int cnt = e - s + 1;
            if (cnt < 3) return;
            for (int k = 0; k < cnt; k++) {
                int i = s + k;
                // nearest different points before and after
                int pk = -1;
                int nk = -1;
                for (int t = 1; t < cnt; t++) {
                    int j = s + ((k - t) % cnt + cnt) % cnt;
                    if (gl.x[j] != gl.x[i] || gl.y[j] != gl.y[i]) {
                        pk = j;
                        break;
                    }
                }
                for (int t = 1; t < cnt; t++) {
                    int j = s + (k + t) % cnt;
                    if (gl.x[j] != gl.x[i] || gl.y[j] != gl.y[i]) {
                        nk = j;
                        break;
                    }
                }
                if (pk < 0 || nk < 0) continue;
                double ax = gl.x[i] - gl.x[pk];
                double ay = gl.y[i] - gl.y[pk];
                double bx = gl.x[nk] - gl.x[i];
                double by = gl.y[nk] - gl.y[i];
                double la = Math.hypot(ax, ay);
                double lb = Math.hypot(bx, by);
                ax /= la;
                ay /= la;
                bx /= lb;
                by /= lb;
                // Out-facing normals of the two edges (left of the direction, or right).
                double n1x = -ay * side;
                double n1y = ax * side;
                double n2x = -by * side;
                double n2y = bx * side;
                double cos = n1x * n2x + n1y * n2y;
                double sx;
                double sy;
                if (1 + cos < 1e-6) {
                    sx = n1x * amount;
                    sy = n1y * amount;
                } else {
                    double k2 = amount / (1 + cos);
                    sx = (n1x + n2x) * k2;
                    sy = (n1y + n2y) * k2;
                }
                double mag = Math.hypot(sx, sy);
                double limit = MITER_LIMIT * Math.abs(amount);
                if (mag > limit && mag > 0) {
                    sx *= limit / mag;
                    sy *= limit / mag;
                }
                dx[i] += sx;
                dy[i] += sy;
            }
        }

        /** Writes one simple glyph (no instructions, compact coordinates). bbox = xMin, yMin, xMax, yMax. */
        static void encodeSimple(ByteArrayOutputStream glyf, int[] ends, int[] nx, int[] ny, boolean[] on, int[] bbox) {
            int n = nx.length;
            int xMin = Integer.MAX_VALUE;
            int yMin = Integer.MAX_VALUE;
            int xMax = Integer.MIN_VALUE;
            int yMax = Integer.MIN_VALUE;
            for (int i = 0; i < n; i++) {
                xMin = Math.min(xMin, nx[i]);
                yMin = Math.min(yMin, ny[i]);
                xMax = Math.max(xMax, nx[i]);
                yMax = Math.max(yMax, ny[i]);
            }
            bbox[0] = xMin;
            bbox[1] = yMin;
            bbox[2] = xMax;
            bbox[3] = yMax;
            w16(glyf, ends.length);
            w16(glyf, xMin);
            w16(glyf, yMin);
            w16(glyf, xMax);
            w16(glyf, yMax);
            for (int en : ends) w16(glyf, en);
            w16(glyf, 0); // no instructions
            int[] fl = new int[n];
            int[] ddx = new int[n];
            int[] ddy = new int[n];
            int px = 0;
            int py = 0;
            for (int i = 0; i < n; i++) {
                ddx[i] = nx[i] - px;
                ddy[i] = ny[i] - py;
                px = nx[i];
                py = ny[i];
                int fv = on[i] ? 1 : 0;
                if (ddx[i] == 0) fv |= 0x10;
                else if (ddx[i] >= -255 && ddx[i] <= 255) fv |= 0x02 | (ddx[i] > 0 ? 0x10 : 0);
                if (ddy[i] == 0) fv |= 0x20;
                else if (ddy[i] >= -255 && ddy[i] <= 255) fv |= 0x04 | (ddy[i] > 0 ? 0x20 : 0);
                fl[i] = fv;
            }
            for (int i = 0; i < n; ) {
                int run = 1;
                while (i + run < n && fl[i + run] == fl[i] && run < 256) run++;
                if (run > 1) {
                    glyf.write(fl[i] | 0x08);
                    glyf.write(run - 1);
                } else {
                    glyf.write(fl[i]);
                }
                i += run;
            }
            for (int i = 0; i < n; i++) {
                if ((fl[i] & 0x02) != 0) glyf.write(Math.abs(ddx[i]));
                else if ((fl[i] & 0x10) == 0) w16(glyf, ddx[i]);
            }
            for (int i = 0; i < n; i++) {
                if ((fl[i] & 0x04) != 0) glyf.write(Math.abs(ddy[i]));
                else if ((fl[i] & 0x20) == 0) w16(glyf, ddy[i]);
            }
        }

        static boolean fitsByte(int v) {
            return v >= -128 && v <= 127;
        }

        static void packDeltas(ByteArrayOutputStream o, int[] v) {
            int n = v.length;
            int i = 0;
            while (i < n) {
                if (v[i] == 0) {
                    int j = i;
                    while (j < n && v[j] == 0 && j - i < 64) j++;
                    o.write(0x80 | (j - i - 1));
                    i = j;
                } else if (fitsByte(v[i])) {
                    int j = i;
                    while (j < n && j - i < 64 && fitsByte(v[j])) j++;
                    o.write(j - i - 1);
                    for (int k = i; k < j; k++) o.write(v[k] & 0xFF);
                    i = j;
                } else {
                    int j = i;
                    while (j < n && j - i < 64 && !fitsByte(v[j])) j++;
                    o.write(0x40 | (j - i - 1));
                    for (int k = i; k < j; k++) {
                        o.write((v[k] >> 8) & 0xFF);
                        o.write(v[k] & 0xFF);
                    }
                    i = j;
                }
            }
        }

        static void w16(ByteArrayOutputStream o, int v) {
            o.write((v >> 8) & 0xFF);
            o.write(v & 0xFF);
        }

        static void w32(ByteArrayOutputStream o, long v) {
            o.write((int) ((v >> 24) & 0xFF));
            o.write((int) ((v >> 16) & 0xFF));
            o.write((int) ((v >> 8) & 0xFF));
            o.write((int) (v & 0xFF));
        }

        byte[] buildGvar(byte[][] glyphData, boolean hasLight) {
            int sharedCount = hasLight ? 2 : 1;
            int headerSize = 20;
            int offsetsSize = 4 * (numGlyphs + 1);
            int sharedSize = 2 * sharedCount;
            int dataStart = headerSize + offsetsSize + sharedSize;
            ByteArrayOutputStream o = new ByteArrayOutputStream();
            w16(o, 1); // major
            w16(o, 0); // minor
            w16(o, 1); // axis count
            w16(o, sharedCount);
            w32(o, headerSize + offsetsSize); // shared tuples offset
            w16(o, numGlyphs);
            w16(o, 1); // flags: long offsets
            w32(o, dataStart); // glyph variation data array offset
            long pos = 0;
            for (int g = 0; g < numGlyphs; g++) {
                w32(o, pos);
                if (glyphData[g] != null) pos += glyphData[g].length;
            }
            w32(o, pos);
            w16(o, 0x4000); // +1.0
            if (hasLight) w16(o, 0xC000); // -1.0
            for (int g = 0; g < numGlyphs; g++) {
                if (glyphData[g] != null) o.write(glyphData[g], 0, glyphData[g].length);
            }
            return o.toByteArray();
        }

        byte[] buildFvar() {
            ByteArrayOutputStream o = new ByteArrayOutputStream();
            w16(o, 1);
            w16(o, 0);
            w16(o, 16); // axes array offset
            w16(o, 2); // reserved
            w16(o, 1); // axis count
            w16(o, 20); // axis size
            w16(o, 0); // instance count
            w16(o, 8); // instance size
            o.write('w');
            o.write('g');
            o.write('h');
            o.write('t');
            w32(o, (long) MIN_WEIGHT << 16);
            w32(o, (long) defaultWeight << 16);
            w32(o, (long) MAX_WEIGHT << 16);
            w16(o, 0); // flags
            w16(o, 256); // axis name id
            return o.toByteArray();
        }

        byte[] assemble(byte[] fvar, byte[] gvar) {
            Map<Integer, byte[]> out = new TreeMap<>(Integer::compareUnsigned);
            for (Map.Entry<Integer, Table> e : tables.entrySet()) {
                int t = e.getKey();
                // Tables that no longer match the changed outlines are dropped.
                if (t == tag("DSIG") || t == tag("hdmx") || t == tag("LTSH") || t == tag("VDMX")) continue;
                out.put(t, Arrays.copyOfRange(f, e.getValue().offset, e.getValue().offset + e.getValue().length));
            }
            out.put(tag("fvar"), fvar);
            out.put(tag("gvar"), gvar);
            return writeFont(out, 0x00010000);
        }

        static byte[] writeFont(Map<Integer, byte[]> out, int sfntVersion) {
            int n = out.size();
            int entrySelector = 0;
            while ((1 << (entrySelector + 1)) <= n) entrySelector++;
            int searchRange = (1 << entrySelector) * 16;
            int pos = 12 + 16 * n;
            Map<Integer, Integer> offsets = new HashMap<>();
            for (Map.Entry<Integer, byte[]> e : out.entrySet()) {
                offsets.put(e.getKey(), pos);
                pos += (e.getValue().length + 3) & ~3;
            }
            byte[] file = new byte[pos];
            java.nio.ByteBuffer b = java.nio.ByteBuffer.wrap(file);
            b.putInt(sfntVersion);
            b.putShort((short) n);
            b.putShort((short) searchRange);
            b.putShort((short) entrySelector);
            b.putShort((short) (n * 16 - searchRange));
            int headTag = tag("head");
            int p = 12;
            for (Map.Entry<Integer, byte[]> e : out.entrySet()) {
                byte[] d = e.getValue();
                int off = offsets.get(e.getKey());
                System.arraycopy(d, 0, file, off, d.length);
                if (e.getKey() == headTag && d.length >= 12) {
                    file[off + 8] = 0;
                    file[off + 9] = 0;
                    file[off + 10] = 0;
                    file[off + 11] = 0;
                }
            }
            for (Map.Entry<Integer, byte[]> e : out.entrySet()) {
                int off = offsets.get(e.getKey());
                int len = e.getValue().length;
                long sum = checksum(file, off, (len + 3) & ~3);
                b.position(p);
                b.putInt(e.getKey());
                b.putInt((int) sum);
                b.putInt(off);
                b.putInt(len);
                p += 16;
            }
            long total = checksum(file, 0, file.length);
            long adj = (0xB1B0AFBAL - total) & 0xFFFFFFFFL;
            int headOff = offsets.get(headTag);
            file[headOff + 8] = (byte) (adj >> 24);
            file[headOff + 9] = (byte) (adj >> 16);
            file[headOff + 10] = (byte) (adj >> 8);
            file[headOff + 11] = (byte) adj;
            return file;
        }

        static long checksum(byte[] d, int off, int len) {
            long s = 0;
            for (int i = 0; i < len; i += 4) {
                long v = 0;
                for (int k = 0; k < 4; k++) {
                    v = (v << 8) | (off + i + k < d.length ? d[off + i + k] & 0xFF : 0);
                }
                s = (s + v) & 0xFFFFFFFFL;
            }
            return s;
        }
    }
}
