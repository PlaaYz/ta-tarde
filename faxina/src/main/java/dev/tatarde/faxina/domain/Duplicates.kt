package dev.tatarde.faxina.domain

import java.io.File
import java.io.RandomAccessFile
import java.security.MessageDigest

object Duplicates {
    const val MIN_SIZE = 50 * 1024L
    private const val EDGE = 64 * 1024

    fun find(files: List<FileInfo>, onProgress: (Int) -> Unit = {}): List<DupGroup> {
        val groups = ArrayList<DupGroup>()
        var done = 0
        files.asSequence()
            .filter { it.size >= MIN_SIZE }
            .groupBy { it.size }
            .values.filter { it.size > 1 }
            .forEach { sameSize ->
                sameSize.groupBy { quickHash(it) }.values.filter { it.size > 1 }.forEach { sameEdges ->
                    sameEdges.groupBy { fullHash(it) }.values.filter { it.size > 1 }.forEach { same ->
                        val keep = same.sortedWith(KEEP_ORDER).first()
                        groups += DupGroup(keep, same.filter { it !== keep })
                    }
                }
                done += sameSize.size
                onProgress(done)
            }
        return groups.sortedByDescending { g -> g.extras.sumOf { it.size } }
    }

    /** Keep the copy outside "Sent", then the oldest, then the shortest path. */
    private val KEEP_ORDER = compareBy<FileInfo>({ it.inSent }, { it.modified }, { it.path.length }, { it.path })

    private fun quickHash(f: FileInfo): String = runCatching {
        val md = MessageDigest.getInstance("SHA-256")
        RandomAccessFile(File(f.path), "r").use { raf ->
            val buf = ByteArray(EDGE)
            val head = raf.read(buf).coerceAtLeast(0)
            md.update(buf, 0, head)
            if (raf.length() > EDGE * 2) {
                raf.seek(raf.length() - EDGE)
                val tail = raf.read(buf).coerceAtLeast(0)
                md.update(buf, 0, tail)
            }
        }
        md.digest().toHex()
    }.getOrElse { "err:${f.path}" } // unreadable files never group

    private fun fullHash(f: FileInfo): String = runCatching {
        val md = MessageDigest.getInstance("SHA-256")
        File(f.path).inputStream().buffered(256 * 1024).use { s ->
            val buf = ByteArray(256 * 1024)
            while (true) {
                val n = s.read(buf)
                if (n < 0) break
                md.update(buf, 0, n)
            }
        }
        md.digest().toHex()
    }.getOrElse { "err:${f.path}" }

    private fun ByteArray.toHex() = joinToString("") { "%02x".format(it) }
}
