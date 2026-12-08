package dev.tatarde.faxina.domain

import java.io.File
import java.nio.file.Files
import java.nio.file.LinkOption

object Scanner {
    private val SKIP_DIRS = setOf("Databases", "Backups")

    /** Walks every root; [onProgress] gets the running file count. Symlinks are never followed. */
    fun scan(roots: List<ScanRoot>, onProgress: (Int) -> Unit = {}): List<FileInfo> {
        val out = ArrayList<FileInfo>()
        for (r in roots) {
            if (!r.dir.isDirectory) continue
            walk(r.dir, r.root, out, onProgress)
        }
        return out
    }

    private fun walk(dir: File, root: Root, out: MutableList<FileInfo>, onProgress: (Int) -> Unit) {
        val children = dir.listFiles() ?: return
        for (f in children) {
            if (Files.isSymbolicLink(f.toPath())) continue
            if (Files.isDirectory(f.toPath(), LinkOption.NOFOLLOW_LINKS)) {
                val n = f.name
                if (n in SKIP_DIRS) continue
                if (n.startsWith(".") && n != ".Statuses") continue
                walk(f, root, out, onProgress)
            } else if (f.isFile && f.name != ".nomedia" && f.length() > 0) {
                out += FileInfo(f.absolutePath, f.length(), f.lastModified(), root)
                if (out.size % 200 == 0) onProgress(out.size)
            }
        }
    }
}

object ScopeGuard {
    /** True only if [path] resolves (no symlink tricks) to a file strictly inside one of [roots]. */
    fun isAllowed(path: String, roots: List<File>): Boolean {
        val f = File(path)
        if (Files.isSymbolicLink(f.toPath())) return false
        val canon = runCatching { f.canonicalPath }.getOrNull() ?: return false
        if (canon.split('/').any { it == "Databases" || it == "Backups" }) return false
        return roots.any { r ->
            val rc = runCatching { r.canonicalPath }.getOrNull() ?: return@any false
            canon.startsWith("$rc/")
        }
    }
}

object Deleter {
    fun delete(paths: Collection<String>, roots: List<File>): DeleteResult {
        val deleted = ArrayList<String>()
        val failed = ArrayList<String>()
        var freed = 0L
        for (p in paths) {
            val f = File(p)
            if (!ScopeGuard.isAllowed(p, roots) || !f.isFile) { failed += p; continue }
            val size = f.length()
            if (f.delete()) { deleted += p; freed += size } else failed += p
        }
        return DeleteResult(deleted, freed, failed)
    }
}
