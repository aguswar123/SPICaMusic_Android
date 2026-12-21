package me.spica27.spicamusic.addons.fonts;

import java.io.ByteArrayOutputStream;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;

/**
 * Turns an OpenType font with CFF outlines (a typical .otf) into a TrueType font (glyf outlines),
 * so {@link WeightAxisMaker} can work with it. Every glyph keeps its number, so the layout tables
 * (GSUB, GPOS, cmap, hmtx) stay as they are.
 *
 * <p>CFF outlines use cubic curves and TrueType uses quadratic curves, so each cubic curve is
 * replaced by a few quadratic ones (the error stays about half a font unit). Plain Java without
 * Android classes, so it can be tested on a computer. Returns null for anything it cannot read
 * (CFF2 variable fonts, fonts using the old accent-composing endchar).
 */
public final class CffToTrueType {
    private CffToTrueType() {}

    /** True for a font that has CFF outlines. */
    public static boolean isCff(byte[] f) {
        return f.length > 12 && (f[0] == 'O' && f[1] == 'T' && f[2] == 'T' && f[3] == 'O');
    }

    /** The TrueType version of this font, or null when it cannot be converted. */
    public static byte[] convert(byte[] font) {
        try {
            return new Conv(font).run();
        } catch (RuntimeException e) {
            return null;
        }
    }

    private static int tag(String s) {
        return (s.charAt(0) << 24) | (s.charAt(1) << 16) | (s.charAt(2) << 8) | s.charAt(3);
    }

    /** One glyph outline: contours of points. Coordinates are TrueType ints, on = on the curve. */
    private static final class Outline {
        final List<int[]> xs = new ArrayList<>();
        final List<int[]> ys = new ArrayList<>();
        final List<boolean[]> ons = new ArrayList<>();
    }

    private static final class Index {
        int count;
        int[] off = new int[1]; // absolute start of each object, plus the end
        int end;
    }

    private static final class Conv {
        final byte[] f;
        int cffStart;
        int numGlyphs;
        int upem;
        Index gsubrs;
        Index charStrings;
        // per font dict (CID fonts have several)
        final List<Index> localSubrs = new ArrayList<>();
        int[] fdSelect;
        double scale = 1.0;

        Conv(byte[] f) {
            this.f = f;
        }

        int u8(int p) {
            return f[p] & 0xFF;
        }

        int u16(int p) {
            return (u8(p) << 8) | u8(p + 1);
        }

        long u32(int p) {
            return ((long) u16(p) << 16) | u16(p + 2);
        }

        Index readIndex(int p) {
            Index ix = new Index();
            ix.count = u16(p);
            if (ix.count == 0) {
                ix.end = p + 2;
                ix.off = new int[] {p + 2};
                return ix;
            }
            int offSize = u8(p + 2);
            int offStart = p + 3;
            int dataStart = offStart + (ix.count + 1) * offSize - 1;
            ix.off = new int[ix.count + 1];
            for (int i = 0; i <= ix.count; i++) {
                int v = 0;
                for (int k = 0; k < offSize; k++) v = (v << 8) | u8(offStart + i * offSize + k);
                ix.off[i] = dataStart + v;
            }
            ix.end = ix.off[ix.count];
            return ix;
        }

        /** Operators of a DICT: key = operator (12 x = 1200 + x), value = operands. */
        Map<Integer, double[]> readDict(int start, int end) {
            Map<Integer, double[]> m = new HashMap<>();
            List<Double> ops = new ArrayList<>();
            int p = start;
            while (p < end) {
                int b = u8(p++);
                if (b <= 21) {
                    int op = b;
                    if (b == 12) op = 1200 + u8(p++);
                    double[] a = new double[ops.size()];
                    for (int i = 0; i < a.length; i++) a[i] = ops.get(i);
                    m.put(op, a);
                    ops.clear();
                } else if (b == 28) {
                    ops.add((double) (short) u16(p));
                    p += 2;
                } else if (b == 29) {
                    ops.add((double) (int) u32(p));
                    p += 4;
                } else if (b == 30) {
                    StringBuilder sb = new StringBuilder();
                    boolean done = false;
                    while (!done && p < end) {
                        int v = u8(p++);
                        for (int nib : new int[] {v >> 4, v & 15}) {
                            if (nib <= 9) sb.append((char) ('0' + nib));
                            else if (nib == 10) sb.append('.');
                            else if (nib == 11) sb.append('E');
                            else if (nib == 12) sb.append("E-");
                            else if (nib == 14) sb.append('-');
                            else if (nib == 15) {
                                done = true;
                                break;
                            }
                        }
                    }
                    ops.add(Double.parseDouble(sb.toString()));
                } else if (b >= 32 && b <= 246) {
                    ops.add((double) (b - 139));
                } else if (b >= 247 && b <= 250) {
                    ops.add((double) ((b - 247) * 256 + u8(p++) + 108));
                } else if (b >= 251 && b <= 254) {
                    ops.add((double) (-(b - 251) * 256 - u8(p++) - 108));
                } else {
                    throw new IllegalStateException("bad dict");
                }
            }
            return m;
        }

        Index privateSubrs(Map<Integer, double[]> fontDict) {
            double[] pr = fontDict.get(18);
            if (pr == null || pr.length < 2) return null;
            int size = (int) pr[0];
            int off = cffStart + (int) pr[1];
            Map<Integer, double[]> priv = readDict(off, off + size);
            double[] sub = priv.get(19);
            if (sub == null) return null;
            return readIndex(off + (int) sub[0]);
        }

        byte[] run() {
            if (!isCff(f)) return null;
            int n = u16(4);
            Map<Integer, int[]> tables = new TreeMap<>(Integer::compareUnsigned);
            for (int i = 0; i < n; i++) {
                int p = 12 + 16 * i;
                tables.put((int) u32(p), new int[] {(int) u32(p + 8), (int) u32(p + 12)});
            }
            if (!tables.containsKey(tag("CFF ")) || !tables.containsKey(tag("head")) || !tables.containsKey(tag("maxp"))) return null;
            if (tables.containsKey(tag("CFF2")) || tables.containsKey(tag("glyf"))) return null;
            cffStart = tables.get(tag("CFF "))[0];
            upem = u16(tables.get(tag("head"))[0] + 18);
            numGlyphs = u16(tables.get(tag("maxp"))[0] + 4);

            // CFF header, Name INDEX, Top DICT INDEX, String INDEX, Global Subr INDEX
            int hdrSize = u8(cffStart + 2);
            Index names = readIndex(cffStart + hdrSize);
            Index tops = readIndex(names.end);
            Index strings = readIndex(tops.end);
            gsubrs = readIndex(strings.end);
            Map<Integer, double[]> top = readDict(tops.off[0], tops.off[1]);
            double[] cs = top.get(17);
            if (cs == null) return null;
            double[] ctype = top.get(1206);
            if (ctype != null && ctype[0] != 2) return null;
            charStrings = readIndex(cffStart + (int) cs[0]);
            if (charStrings.count < numGlyphs) return null;
            double[] fm = top.get(1207);
            if (fm != null && fm.length == 6 && fm[0] > 0) scale = upem * fm[0];

            double[] fdArr = top.get(1236);
            if (fdArr != null) {
                Index fds = readIndex(cffStart + (int) fdArr[0]);
                for (int i = 0; i < fds.count; i++) {
                    localSubrs.add(privateSubrs(readDict(fds.off[i], fds.off[i + 1])));
                }
                double[] fsel = top.get(1237);
                fdSelect = new int[numGlyphs];
                if (fsel != null) {
                    int p = cffStart + (int) fsel[0];
                    int fmt = u8(p);
                    if (fmt == 0) {
                        for (int g = 0; g < numGlyphs; g++) fdSelect[g] = u8(p + 1 + g);
                    } else if (fmt == 3) {
                        int nr = u16(p + 1);
                        for (int r = 0; r < nr; r++) {
                            int first = u16(p + 3 + 3 * r);
                            int fd = u8(p + 5 + 3 * r);
                            int next = u16(p + 3 + 3 * (r + 1));
                            for (int g = first; g < next && g < numGlyphs; g++) fdSelect[g] = fd;
                        }
                    } else {
                        return null;
                    }
                }
            } else {
                localSubrs.add(privateSubrs(top));
            }

            ByteArrayOutputStream glyf = new ByteArrayOutputStream();
            int[] loca = new int[numGlyphs + 1];
            int maxPoints = 0;
            int maxContours = 0;
            int[] bbox = {Integer.MAX_VALUE, Integer.MAX_VALUE, Integer.MIN_VALUE, Integer.MIN_VALUE};
            Integer[] glyphXMin = new Integer[numGlyphs];
            for (int g = 0; g < numGlyphs; g++) {
                loca[g] = glyf.size();
                Outline o;
                try {
                    Index local = localSubrs.get(fdSelect != null ? Math.min(fdSelect[g], localSubrs.size() - 1) : 0);
                    o = interpret(g, local);
                } catch (RuntimeException e) {
                    o = new Outline(); // a glyph that cannot be read stays empty
                }
                if (o.xs.isEmpty()) continue;
                int[] ends = new int[o.xs.size()];
                int total = 0;
                for (int c = 0; c < ends.length; c++) {
                    total += o.xs.get(c).length;
                    ends[c] = total - 1;
                }
                int[] px = new int[total];
                int[] py = new int[total];
                boolean[] on = new boolean[total];
                int k = 0;
                for (int c = 0; c < ends.length; c++) {
                    int[] cx = o.xs.get(c);
                    int[] cy = o.ys.get(c);
                    boolean[] co = o.ons.get(c);
                    // TrueType outer contours run clockwise, CFF ones run counter-clockwise: reverse.
                    for (int i = 0; i < cx.length; i++) {
                        int j = i == 0 ? 0 : cx.length - i;
                        px[k] = cx[j];
                        py[k] = cy[j];
                        on[k] = co[j];
                        k++;
                    }
                }
                maxPoints = Math.max(maxPoints, total);
                maxContours = Math.max(maxContours, ends.length);
                int[] gb = new int[4];
                WeightAxisMaker.Maker.encodeSimple(glyf, ends, px, py, on, gb);
                glyphXMin[g] = gb[0];
                bbox[0] = Math.min(bbox[0], gb[0]);
                bbox[1] = Math.min(bbox[1], gb[1]);
                bbox[2] = Math.max(bbox[2], gb[2]);
                bbox[3] = Math.max(bbox[3], gb[3]);
                while (glyf.size() % 4 != 0) glyf.write(0);
            }
            loca[numGlyphs] = glyf.size();
            ByteArrayOutputStream locaOut = new ByteArrayOutputStream();
            for (int v : loca) WeightAxisMaker.Maker.w32(locaOut, v);

            ByteArrayOutputStream maxp = new ByteArrayOutputStream();
            WeightAxisMaker.Maker.w32(maxp, 0x00010000L);
            WeightAxisMaker.Maker.w16(maxp, numGlyphs);
            WeightAxisMaker.Maker.w16(maxp, maxPoints);
            WeightAxisMaker.Maker.w16(maxp, maxContours);
            WeightAxisMaker.Maker.w16(maxp, 0);
            WeightAxisMaker.Maker.w16(maxp, 0);
            WeightAxisMaker.Maker.w16(maxp, 2); // zones
            for (int i = 0; i < 8; i++) WeightAxisMaker.Maker.w16(maxp, 0);

            Map<Integer, byte[]> out = new TreeMap<>(Integer::compareUnsigned);
            for (Map.Entry<Integer, int[]> e : tables.entrySet()) {
                int t = e.getKey();
                if (t == tag("CFF ") || t == tag("VORG") || t == tag("DSIG") || t == tag("maxp")) continue;
                out.put(t, Arrays.copyOfRange(f, e.getValue()[0], e.getValue()[0] + e.getValue()[1]));
            }
            out.put(tag("maxp"), maxp.toByteArray());
            // TrueType places a glyph by its left side bearing, so it must be the outline's left edge.
            int[] hhea = tables.get(tag("hhea"));
            int[] hmtx = tables.get(tag("hmtx"));
            if (hhea != null && hmtx != null) {
                int numHM = u16(hhea[0] + 34);
                ByteArrayOutputStream hm = new ByteArrayOutputStream();
                for (int g = 0; g < numGlyphs; g++) {
                    int origLsb = (short) u16(g < numHM ? hmtx[0] + 4 * g + 2 : hmtx[0] + 4 * numHM + 2 * (g - numHM));
                    int lsb = glyphXMin[g] != null ? glyphXMin[g] : origLsb;
                    if (g < numHM) WeightAxisMaker.Maker.w16(hm, u16(hmtx[0] + 4 * g));
                    WeightAxisMaker.Maker.w16(hm, lsb);
                }
                out.put(tag("hmtx"), hm.toByteArray());
            }
            out.put(tag("glyf"), glyf.toByteArray());
            out.put(tag("loca"), locaOut.toByteArray());
            byte[] head = out.get(tag("head"));
            head[50] = 0;
            head[51] = 1; // long loca offsets
            if (bbox[0] != Integer.MAX_VALUE) {
                for (int i = 0; i < 4; i++) {
                    head[36 + 2 * i] = (byte) (bbox[i] >> 8);
                    head[37 + 2 * i] = (byte) bbox[i];
                }
            }
            return WeightAxisMaker.Maker.writeFont(out, 0x00010000);
        }

        // ---------- Type 2 charstring interpreter ----------

        final class State {
            final double[] st = new double[96];
            int sp;
            double x;
            double y;
            int stems;
            boolean widthDone;
            boolean ended;
            int depth;
            Index local;
            final List<List<double[]>> contours = new ArrayList<>(); // each: segments {type, ...}
            List<double[]> cur;
            double sx;
            double sy;
        }

        int bias(int count) {
            return count < 1240 ? 107 : count < 33900 ? 1131 : 32768;
        }

        Outline interpret(int g, Index local) {
            State s = new State();
            s.local = local;
            run(s, charStrings.off[g], charStrings.off[g + 1]);
            closeContour(s);
            return toOutline(s);
        }

        void closeContour(State s) {
            if (s.cur != null && !s.cur.isEmpty()) s.contours.add(s.cur);
            s.cur = null;
        }

        void moveTo(State s, double dx, double dy) {
            closeContour(s);
            s.x += dx;
            s.y += dy;
            s.sx = s.x;
            s.sy = s.y;
            s.cur = new ArrayList<>();
            s.cur.add(new double[] {0, s.x, s.y});
        }

        void lineTo(State s, double dx, double dy) {
            if (s.cur == null) moveTo(s, 0, 0);
            s.x += dx;
            s.y += dy;
            s.cur.add(new double[] {1, s.x, s.y});
        }

        void curveTo(State s, double d1x, double d1y, double d2x, double d2y, double d3x, double d3y) {
            if (s.cur == null) moveTo(s, 0, 0);
            double c1x = s.x + d1x;
            double c1y = s.y + d1y;
            double c2x = c1x + d2x;
            double c2y = c1y + d2y;
            s.x = c2x + d3x;
            s.y = c2y + d3y;
            s.cur.add(new double[] {2, c1x, c1y, c2x, c2y, s.x, s.y});
        }

        /** Drops the width (first argument) when this is the first stack clearing operator and it is present. */
        void takeWidth(State s, boolean present) {
            if (!s.widthDone) {
                s.widthDone = true;
                if (present && s.sp > 0) {
                    System.arraycopy(s.st, 1, s.st, 0, s.sp - 1);
                    s.sp--;
                }
            }
        }

        void run(State s, int start, int end) {
            if (s.depth > 10) throw new IllegalStateException("subr depth");
            int p = start;
            while (p < end && !s.ended) {
                int b = u8(p++);
                if (b >= 32 || b == 28) {
                    double v;
                    if (b == 28) {
                        v = (short) u16(p);
                        p += 2;
                    } else if (b <= 246) {
                        v = b - 139;
                    } else if (b <= 250) {
                        v = (b - 247) * 256 + u8(p++) + 108;
                    } else if (b <= 254) {
                        v = -(b - 251) * 256 - u8(p++) - 108;
                    } else {
                        v = (int) u32(p) / 65536.0;
                        p += 4;
                    }
                    if (s.sp >= s.st.length) throw new IllegalStateException("stack");
                    s.st[s.sp++] = v;
                    continue;
                }
                double[] a = s.st;
                int n = s.sp;
                switch (b) {
                    case 1: case 3: case 18: case 23: // stems
                        takeWidth(s, n % 2 != 0);
                        s.stems += s.sp / 2;
                        s.sp = 0;
                        break;
                    case 19: case 20: // hintmask, cntrmask (an implicit vstem comes first)
                        takeWidth(s, n % 2 != 0);
                        s.stems += s.sp / 2;
                        s.sp = 0;
                        p += (s.stems + 7) / 8;
                        break;
                    case 21: // rmoveto
                        takeWidth(s, n > 2);
                        moveTo(s, a[s.sp - 2], a[s.sp - 1]);
                        s.sp = 0;
                        break;
                    case 22: // hmoveto
                        takeWidth(s, n > 1);
                        moveTo(s, a[s.sp - 1], 0);
                        s.sp = 0;
                        break;
                    case 4: // vmoveto
                        takeWidth(s, n > 1);
                        moveTo(s, 0, a[s.sp - 1]);
                        s.sp = 0;
                        break;
                    case 5: // rlineto
                        for (int i = 0; i + 1 < n; i += 2) lineTo(s, a[i], a[i + 1]);
                        s.sp = 0;
                        break;
                    case 6: case 7: { // hlineto, vlineto
                        boolean horizontal = b == 6;
                        for (int i = 0; i < n; i++) {
                            if (horizontal) lineTo(s, a[i], 0);
                            else lineTo(s, 0, a[i]);
                            horizontal = !horizontal;
                        }
                        s.sp = 0;
                        break;
                    }
                    case 8: // rrcurveto
                        for (int i = 0; i + 5 < n; i += 6) curveTo(s, a[i], a[i + 1], a[i + 2], a[i + 3], a[i + 4], a[i + 5]);
                        s.sp = 0;
                        break;
                    case 24: { // rcurveline
                        int i = 0;
                        for (; i + 6 <= n - 2; i += 6) curveTo(s, a[i], a[i + 1], a[i + 2], a[i + 3], a[i + 4], a[i + 5]);
                        lineTo(s, a[i], a[i + 1]);
                        s.sp = 0;
                        break;
                    }
                    case 25: { // rlinecurve
                        int i = 0;
                        for (; i + 2 <= n - 6; i += 2) lineTo(s, a[i], a[i + 1]);
                        curveTo(s, a[i], a[i + 1], a[i + 2], a[i + 3], a[i + 4], a[i + 5]);
                        s.sp = 0;
                        break;
                    }
                    case 26: { // vvcurveto
                        int i = 0;
                        double dx1 = 0;
                        if (n % 4 == 1) dx1 = a[i++];
                        for (; i + 3 < n; i += 4) {
                            curveTo(s, dx1, a[i], a[i + 1], a[i + 2], 0, a[i + 3]);
                            dx1 = 0;
                        }
                        s.sp = 0;
                        break;
                    }
                    case 27: { // hhcurveto
                        int i = 0;
                        double dy1 = 0;
                        if (n % 4 == 1) dy1 = a[i++];
                        for (; i + 3 < n; i += 4) {
                            curveTo(s, a[i], dy1, a[i + 1], a[i + 2], a[i + 3], 0);
                            dy1 = 0;
                        }
                        s.sp = 0;
                        break;
                    }
                    case 30: case 31: { // vhcurveto, hvcurveto
                        boolean horizontal = b == 31;
                        int i = 0;
                        while (i + 4 <= n) {
                            double last = (n - i == 5) ? a[i + 4] : 0;
                            if (horizontal) curveTo(s, a[i], 0, a[i + 1], a[i + 2], last, a[i + 3]);
                            else curveTo(s, 0, a[i], a[i + 1], a[i + 2], a[i + 3], last);
                            horizontal = !horizontal;
                            i += 4;
                        }
                        s.sp = 0;
                        break;
                    }
                    case 10: case 29: { // callsubr, callgsubr
                        Index ix = b == 10 ? s.local : gsubrs;
                        if (ix == null || s.sp < 1) throw new IllegalStateException("subr");
                        int idx = (int) a[--s.sp] + bias(ix.count);
                        if (idx < 0 || idx >= ix.count) throw new IllegalStateException("subr index");
                        s.depth++;
                        run(s, ix.off[idx], ix.off[idx + 1]);
                        s.depth--;
                        break;
                    }
                    case 11: // return
                        return;
                    case 14: // endchar
                        if (n == 4 || n == 5) throw new IllegalStateException("seac not supported");
                        takeWidth(s, n == 1);
                        s.ended = true;
                        break;
                    case 12: {
                        int b2 = u8(p++);
                        flex(s, b2);
                        break;
                    }
                    default:
                        throw new IllegalStateException("operator " + b);
                }
            }
        }

        void flex(State s, int op) {
            double[] a = s.st;
            int n = s.sp;
            switch (op) {
                case 34: // hflex
                    curveTo(s, a[0], 0, a[1], a[2], a[3], 0);
                    curveTo(s, a[4], 0, a[5], -a[2], a[6], 0);
                    break;
                case 35: // flex
                    curveTo(s, a[0], a[1], a[2], a[3], a[4], a[5]);
                    curveTo(s, a[6], a[7], a[8], a[9], a[10], a[11]);
                    break;
                case 36: // hflex1
                    curveTo(s, a[0], a[1], a[2], a[3], a[4], 0);
                    curveTo(s, a[5], 0, a[6], a[7], a[8], -(a[1] + a[3] + a[7]));
                    break;
                case 37: { // flex1
                    double dx = a[0] + a[2] + a[4] + a[6] + a[8];
                    double dy = a[1] + a[3] + a[5] + a[7] + a[9];
                    curveTo(s, a[0], a[1], a[2], a[3], a[4], a[5]);
                    if (Math.abs(dx) > Math.abs(dy)) curveTo(s, a[6], a[7], a[8], a[9], a[10], -dy);
                    else curveTo(s, a[6], a[7], a[8], a[9], -dx, a[10]);
                    break;
                }
                default:
                    throw new IllegalStateException("escape " + op);
            }
            s.sp = 0;
        }

        // ---------- cubic to quadratic ----------

        Outline toOutline(State s) {
            Outline o = new Outline();
            double tol = Math.max(0.3, upem / 2000.0);
            for (List<double[]> seg : s.contours) {
                if (seg.size() < 2) continue;
                List<double[]> pts = new ArrayList<>(); // x, y, on
                double[] first = seg.get(0);
                pts.add(new double[] {first[1], first[2], 1});
                double px = first[1];
                double py = first[2];
                for (int i = 1; i < seg.size(); i++) {
                    double[] g = seg.get(i);
                    if (g[0] == 1) {
                        pts.add(new double[] {g[1], g[2], 1});
                        px = g[1];
                        py = g[2];
                    } else {
                        cubicToQuads(px, py, g[1], g[2], g[3], g[4], g[5], g[6], tol, pts);
                        px = g[5];
                        py = g[6];
                    }
                }
                // the contour closes by itself: drop a last point that sits on the first one
                double[] lastP = pts.get(pts.size() - 1);
                if (pts.size() > 1 && lastP[2] == 1 && Math.abs(lastP[0] - first[1]) < 1e-6 && Math.abs(lastP[1] - first[2]) < 1e-6) {
                    pts.remove(pts.size() - 1);
                }
                if (pts.size() < 3) continue;
                int[] xs = new int[pts.size()];
                int[] ys = new int[pts.size()];
                boolean[] on = new boolean[pts.size()];
                for (int i = 0; i < xs.length; i++) {
                    xs[i] = (int) Math.round(pts.get(i)[0] * scale);
                    ys[i] = (int) Math.round(pts.get(i)[1] * scale);
                    on[i] = pts.get(i)[2] == 1;
                }
                o.xs.add(xs);
                o.ys.add(ys);
                o.ons.add(on);
            }
            return o;
        }

        /** Adds quadratic pieces (off curve, on curve, ...) for one cubic. */
        void cubicToQuads(double x0, double y0, double x1, double y1, double x2, double y2, double x3, double y3, double tol, List<double[]> out) {
            int[] tries = {1, 2, 3, 4, 6, 8, 12, 16};
            int pieces = tries[tries.length - 1];
            for (int k : tries) {
                if (quadError(x0, y0, x1, y1, x2, y2, x3, y3, k) <= tol) {
                    pieces = k;
                    break;
                }
            }
            double[] c = {x0, y0, x1, y1, x2, y2, x3, y3};
            for (int i = 0; i < pieces; i++) {
                double[] sub = subCubic(c, i / (double) pieces, (i + 1) / (double) pieces);
                double qx = (-sub[0] + 3 * sub[2] + 3 * sub[4] - sub[6]) / 4;
                double qy = (-sub[1] + 3 * sub[3] + 3 * sub[5] - sub[7]) / 4;
                out.add(new double[] {qx, qy, 0});
                out.add(new double[] {sub[6], sub[7], 1});
            }
        }

        /** The part of a cubic between t0 and t1, as a new cubic. */
        double[] subCubic(double[] c, double t0, double t1) {
            double[] a = split(c, t1, true);
            double u = t0 / t1;
            return t1 == 0 ? a : split(a, u, false);
        }

        /** De Casteljau split at t; returns the left part (left = true) or the right part. */
        double[] split(double[] c, double t, boolean left) {
            double[] p = c.clone();
            double[][] pts = new double[4][2];
            for (int i = 0; i < 4; i++) {
                pts[i][0] = p[2 * i];
                pts[i][1] = p[2 * i + 1];
            }
            double[][] l = new double[4][2];
            double[][] r = new double[4][2];
            double[][] cur = pts;
            l[0] = cur[0];
            r[3] = cur[3];
            double[][] lvl1 = new double[3][2];
            for (int i = 0; i < 3; i++) for (int k = 0; k < 2; k++) lvl1[i][k] = cur[i][k] + (cur[i + 1][k] - cur[i][k]) * t;
            double[][] lvl2 = new double[2][2];
            for (int i = 0; i < 2; i++) for (int k = 0; k < 2; k++) lvl2[i][k] = lvl1[i][k] + (lvl1[i + 1][k] - lvl1[i][k]) * t;
            double[] lvl3 = new double[2];
            for (int k = 0; k < 2; k++) lvl3[k] = lvl2[0][k] + (lvl2[1][k] - lvl2[0][k]) * t;
            l[1] = lvl1[0];
            l[2] = lvl2[0];
            l[3] = lvl3;
            r[0] = lvl3;
            r[1] = lvl2[1];
            r[2] = lvl1[2];
            double[][] res = left ? l : r;
            double[] o = new double[8];
            for (int i = 0; i < 4; i++) {
                o[2 * i] = res[i][0];
                o[2 * i + 1] = res[i][1];
            }
            return o;
        }

        /** The biggest gap between the cubic and the quadratic pieces that replace it. */
        double quadError(double x0, double y0, double x1, double y1, double x2, double y2, double x3, double y3, int pieces) {
            double[] c = {x0, y0, x1, y1, x2, y2, x3, y3};
            double worst = 0;
            for (int i = 0; i < pieces; i++) {
                double[] sub = subCubic(c, i / (double) pieces, (i + 1) / (double) pieces);
                double qx = (-sub[0] + 3 * sub[2] + 3 * sub[4] - sub[6]) / 4;
                double qy = (-sub[1] + 3 * sub[3] + 3 * sub[5] - sub[7]) / 4;
                for (double t : new double[] {0.25, 0.5, 0.75}) {
                    double u = 1 - t;
                    double bx = u * u * u * sub[0] + 3 * u * u * t * sub[2] + 3 * u * t * t * sub[4] + t * t * t * sub[6];
                    double by = u * u * u * sub[1] + 3 * u * u * t * sub[3] + 3 * u * t * t * sub[5] + t * t * t * sub[7];
                    double cx = u * u * sub[0] + 2 * u * t * qx + t * t * sub[6];
                    double cy = u * u * sub[1] + 2 * u * t * qy + t * t * sub[7];
                    worst = Math.max(worst, Math.hypot(bx - cx, by - cy));
                }
            }
            return worst;
        }
    }
}
