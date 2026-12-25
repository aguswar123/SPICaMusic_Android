package me.spica27.spicamusic.addons.artwork

import java.io.File
import java.io.RandomAccessFile

/**
 * Apple's videos start their timestamps at about 10 seconds, so a player shows a frozen picture
 * for 10 seconds on every loop. This moves them to 0 by editing the fragment headers in place;
 * the pictures themselves are untouched. Other MP4 files are left as they are.
 */
internal object VideoStartFix {
    /** True when the file was changed. Safe to run again on a fixed file. */
    fun apply(file: File): Boolean =
        RandomAccessFile(file, "rw").use { raf ->
            val first = HashMap<Int, Long>()
            var changed = false
            var track = 0

            fun walk(
                from: Long,
                to: Long,
            ) {
                var at = from
                while (at + 8 <= to) {
                    raf.seek(at)
                    var size = raf.readInt().toLong() and 0xffffffffL
                    val type = ByteArray(4).also { raf.readFully(it) }.decodeToString()
                    var header = 8L
                    if (size == 1L) {
                        size = raf.readLong()
                        header = 16L
                    }
                    if (size < header || at + size > to) return
                    when (type) {
                        "moof", "traf" -> walk(at + header, at + size)
                        "tfhd" -> {
                            raf.seek(at + header + 4)
                            track = raf.readInt()
                        }
                        "tfdt" -> {
                            raf.seek(at + header)
                            val long = raf.read() == 1
                            val position = at + header + 4
                            raf.seek(position)
                            val time = if (long) raf.readLong() else raf.readInt().toLong() and 0xffffffffL
                            val start = first.getOrPut(track) { time }
                            if (start > 0L) {
                                val moved = (time - start).coerceAtLeast(0L)
                                raf.seek(position)
                                if (long) raf.writeLong(moved) else raf.writeInt(moved.toInt())
                                changed = true
                            }
                        }
                    }
                    at += size
                }
            }
            walk(0L, raf.length())
            changed
        }
}
