package me.spica27.spicamusic.storage.impl.scanner;

import java.io.IOException;
import java.nio.ByteBuffer;
import java.nio.channels.FileChannel;
import java.nio.charset.StandardCharsets;

/**
 * Reads the real codec and bit depth from the headers of an audio file: FLAC, WAV, AIFF and MP4
 * (m4a). TagLib gives no bit depth and the MIME type of an m4a does not name its codec.
 *
 * <p>Only a few header bytes are read, at fixed positions, so the channel's own position does not
 * move. Atmos is detected in Dolby Digital Plus (E-AC-3 JOC) only; TrueHD and AC-4 are reported
 * without it. Written in Java so it can be tested on a plain JVM.
 */
public final class AudioFormatProbe {
    /** Stored codec name of Dolby Digital Plus with Atmos. */
    public static final String ATMOS = "EAC3-JOC";

    private static final int MAX_BOXES = 2000;

    private AudioFormatProbe() {
    }

    public static final class Result {
        public final String codec;
        /** 0 when the format has no bit depth (lossy) or it is not known. */
        public final int bitDepth;

        Result(String codec, int bitDepth) {
            this.codec = codec;
            this.bitDepth = bitDepth;
        }
    }

    /** null when the format is not one of the above or the file cannot be read. */
    public static Result probe(FileChannel file) {
        try {
            long start = 0;
            ByteBuffer head = read(file, 0, 10);
            // An ID3v2 tag may come before the audio (seen on some FLAC files).
            if (text(head, 0, 3).equals("ID3")) {
                long size = ((head.get(6) & 0x7F) << 21) | ((head.get(7) & 0x7F) << 14)
                        | ((head.get(8) & 0x7F) << 7) | (head.get(9) & 0x7F);
                start = 10 + size + ((head.get(5) & 0x10) != 0 ? 10 : 0);
            }
            head = read(file, start, 12);
            String magic = text(head, 0, 4);
            if (magic.equals("fLaC")) {
                return new Result("FLAC", flacBits(file, start + 8));
            }
            if (magic.equals("RIFF") && text(head, 8, 4).equals("WAVE")) {
                return wave(file, start + 12);
            }
            if (magic.equals("FORM") && text(head, 8, 4).startsWith("AIF")) {
                return aiff(file, start + 12);
            }
            if (text(head, 4, 4).equals("ftyp")) {
                return mp4(file, 0, file.size(), 0, new int[] {0});
            }
            return null;
        } catch (IOException | RuntimeException e) {
            return null;
        }
    }

    /** Bits per sample from a FLAC STREAMINFO block starting at [streamInfo]. */
    private static int flacBits(FileChannel file, long streamInfo) throws IOException {
        ByteBuffer b = read(file, streamInfo + 12, 2);
        return (((b.get(0) & 0x01) << 4) | ((b.get(1) & 0xF0) >>> 4)) + 1;
    }

    private static Result wave(FileChannel file, long at) throws IOException {
        long end = file.size();
        for (int i = 0; i < MAX_BOXES && at + 8 <= end; i++) {
            ByteBuffer h = read(file, at, 8);
            long size = Integer.reverseBytes(h.getInt(4)) & 0xFFFFFFFFL;
            if (text(h, 0, 4).equals("fmt ")) {
                ByteBuffer f = read(file, at + 8, 16);
                int tag = Short.reverseBytes(f.getShort(0)) & 0xFFFF;
                // PCM, float and "extensible". Compressed WAV files are left alone.
                if (tag != 1 && tag != 3 && tag != 0xFFFE) {
                    return null;
                }
                return new Result("WAV", Short.reverseBytes(f.getShort(14)) & 0xFFFF);
            }
            at += 8 + size + (size & 1);
        }
        return null;
    }

    private static Result aiff(FileChannel file, long at) throws IOException {
        long end = file.size();
        for (int i = 0; i < MAX_BOXES && at + 8 <= end; i++) {
            ByteBuffer h = read(file, at, 8);
            long size = h.getInt(4) & 0xFFFFFFFFL;
            if (text(h, 0, 4).equals("COMM")) {
                return new Result("AIFF", read(file, at + 14, 2).getShort(0) & 0xFFFF);
            }
            at += 8 + size + (size & 1);
        }
        return null;
    }

    /** Walks the boxes of [from, to) down to the sample descriptions; media data is skipped. */
    private static Result mp4(FileChannel file, long from, long to, int depth, int[] seen) throws IOException {
        long at = from;
        while (at + 8 <= to && seen[0]++ < MAX_BOXES) {
            ByteBuffer h = read(file, at, 8);
            long size = h.getInt(0) & 0xFFFFFFFFL;
            String type = text(h, 4, 4);
            int header = 8;
            if (size == 1) {
                size = read(file, at + 8, 8).getLong(0);
                header = 16;
            } else if (size == 0) {
                size = to - at;
            }
            if (size < header || size > to - at) {
                return null;
            }
            Result found = null;
            if (depth < 6 && (type.equals("moov") || type.equals("trak") || type.equals("mdia")
                    || type.equals("minf") || type.equals("stbl"))) {
                found = mp4(file, at + header, at + size, depth + 1, seen);
            } else if (type.equals("stsd")) {
                // Version, flags and entry count, then the entries.
                found = sampleEntry(file, at + header + 8, at + size);
            }
            if (found != null) {
                return found;
            }
            at += size;
        }
        return null;
    }

    private static Result sampleEntry(FileChannel file, long at, long to) throws IOException {
        if (at + 36 > to) {
            return null;
        }
        ByteBuffer e = read(file, at, 36);
        long end = Math.min(to, at + (e.getInt(0) & 0xFFFFFFFFL));
        String type = text(e, 4, 4);
        int version = e.getShort(16) & 0xFFFF;
        long children = at + 36 + (version == 1 ? 16 : version == 2 ? 36 : 0);
        switch (type) {
            case "alac": {
                long config = child(file, children, end, "alac", 0);
                return new Result("ALAC", config < 0 ? 0 : read(file, config + 17, 1).get(0) & 0xFF);
            }
            case "fLaC": {
                long config = child(file, children, end, "dfLa", 0);
                // Box header, version and flags, block header, then STREAMINFO.
                return new Result("FLAC", config < 0 ? 0 : flacBits(file, config + 16));
            }
            case "mp4a":
                return new Result("AAC", 0);
            case "ac-3":
                return new Result("AC3", 0);
            case "ec-3": {
                long config = child(file, children, end, "dec3", 0);
                return new Result(config >= 0 && hasJoc(file, config) ? ATMOS : "EAC3", 0);
            }
            case "mlpa":
                return new Result("TrueHD", 0);
            case "ac-4":
                return new Result("AC4", 0);
            default:
                // Video or another track: the walk goes on.
                return null;
        }
    }

    /** Position of a child box, also inside a QuickTime "wave" box; -1 when there is none. */
    private static long child(FileChannel file, long at, long to, String type, int depth) throws IOException {
        for (int i = 0; i < 32 && at + 8 <= to; i++) {
            ByteBuffer h = read(file, at, 8);
            long size = h.getInt(0) & 0xFFFFFFFFL;
            if (size < 8 || size > to - at) {
                return -1;
            }
            String name = text(h, 4, 4);
            if (name.equals(type)) {
                return at;
            }
            if (name.equals("wave") && depth == 0) {
                long inner = child(file, at + 8, at + size, type, 1);
                if (inner >= 0) {
                    return inner;
                }
            }
            at += size;
        }
        return -1;
    }

    /** The "flag_ec3_extension_type_a" (Joint Object Coding) of an EC3SpecificBox. */
    private static boolean hasJoc(FileChannel file, long box) throws IOException {
        int length = Math.min(read(file, box, 4).getInt(0) - 8, 64);
        if (length < 2) {
            return false;
        }
        ByteBuffer b = read(file, box + 8, length);
        int[] bit = {0};
        bits(b, bit, 13); // data_rate
        int substreams = bits(b, bit, 3) + 1;
        for (int i = 0; i < substreams; i++) {
            bits(b, bit, 19); // fscod .. reserved
            int dependent = bits(b, bit, 4);
            bits(b, bit, dependent > 0 ? 9 : 1);
        }
        if (length * 8 - bit[0] < 8) {
            return false;
        }
        bits(b, bit, 7); // reserved
        return bits(b, bit, 1) == 1;
    }

    private static int bits(ByteBuffer b, int[] bit, int count) {
        int value = 0;
        for (int i = 0; i < count; i++, bit[0]++) {
            value = (value << 1) | ((b.get(bit[0] / 8) >> (7 - bit[0] % 8)) & 1);
        }
        return value;
    }

    private static ByteBuffer read(FileChannel file, long at, int length) throws IOException {
        ByteBuffer buffer = ByteBuffer.allocate(length);
        while (buffer.hasRemaining()) {
            if (file.read(buffer, at + buffer.position()) < 0) {
                throw new IOException("Unexpected end of file");
            }
        }
        return buffer;
    }

    private static String text(ByteBuffer b, int at, int length) {
        return new String(b.array(), at, length, StandardCharsets.ISO_8859_1);
    }
}
