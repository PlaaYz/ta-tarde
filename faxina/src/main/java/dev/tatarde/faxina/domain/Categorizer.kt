package dev.tatarde.faxina.domain

object Categorizer {
    private const val DAY = 86_400_000L
    const val BIG_VIDEO = 16L * 1024 * 1024

    /** Non-empty categories, biggest first. A file may appear in several categories. */
    fun categorize(files: List<FileInfo>, dups: List<DupGroup>, now: Long): List<CategoryResult> {
        fun older(f: FileInfo, days: Int) = now - f.modified > days * DAY
        val wa = files.filter { it.root == Root.WHATSAPP }
        val dl = files.filter { it.root == Root.DOWNLOAD }

        val map = mapOf(
            Category.DUPLICATES to dups.flatMap { it.extras },
            Category.STATUSES to wa.filter { it.inStatuses },
            Category.INSTALLERS to dl.filter { it.kind == Kind.APK },
            Category.BIG_VIDEOS to wa.filter { it.kind == Kind.VIDEO && it.size >= BIG_VIDEO },
            Category.SENT to wa.filter { it.inSent },
            Category.OLD_WHATSAPP to wa.filter { !it.inStatuses && older(it, 90) },
            Category.OLD_VOICE to wa.filter { it.kind == Kind.VOICE && older(it, 60) },
            Category.ARCHIVES to dl.filter { it.kind == Kind.ARCHIVE },
            Category.OLD_DOWNLOADS to dl.filter { older(it, 60) },
        )
        return map.map { (c, l) -> CategoryResult(c, l.sortedByDescending { it.size }) }
            .filter { it.files.isNotEmpty() }
            .sortedByDescending { it.total }
    }

    /** Total size of the union of [results] — a file in two categories counts once. */
    fun reclaimable(results: List<CategoryResult>): Long =
        results.flatMap { it.files }.distinctBy { it.path }.sumOf { it.size }
}
