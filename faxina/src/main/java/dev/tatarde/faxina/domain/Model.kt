package dev.tatarde.faxina.domain

import java.io.File

enum class Root(val label: String) { DOWNLOAD("Downloads"), WHATSAPP("WhatsApp") }

enum class Kind { IMAGE, VIDEO, AUDIO, VOICE, DOC, APK, ARCHIVE, OTHER }

data class FileInfo(val path: String, val size: Long, val modified: Long, val root: Root) {
    val name: String get() = path.substringAfterLast('/')
    val ext: String get() = name.substringAfterLast('.', "").lowercase()
    private val segments: List<String> get() = path.split('/')
    val inSent: Boolean get() = "Sent" in segments
    val inStatuses: Boolean get() = ".Statuses" in segments

    val kind: Kind get() = when {
        segments.any { it.endsWith("Voice Notes") } -> Kind.VOICE
        ext in IMAGE -> Kind.IMAGE
        ext in VIDEO -> Kind.VIDEO
        ext in AUDIO -> Kind.AUDIO
        ext in APK -> Kind.APK
        ext in ARCHIVE -> Kind.ARCHIVE
        ext in DOC -> Kind.DOC
        else -> Kind.OTHER
    }

    companion object {
        val IMAGE = setOf("jpg", "jpeg", "png", "webp", "gif", "heic", "heif", "bmp")
        val VIDEO = setOf("mp4", "3gp", "mkv", "webm", "mov", "avi")
        val AUDIO = setOf("mp3", "m4a", "aac", "opus", "ogg", "wav", "amr", "flac")
        val APK = setOf("apk", "xapk", "apks", "apkm")
        val ARCHIVE = setOf("zip", "rar", "7z", "tar", "gz")
        val DOC = setOf("pdf", "doc", "docx", "xls", "xlsx", "ppt", "pptx", "txt", "csv", "odt")
    }
}

data class ScanRoot(val dir: File, val root: Root)

data class DupGroup(val keep: FileInfo, val extras: List<FileInfo>)

enum class Category(val label: String, val description: String, val preselected: Boolean) {
    DUPLICATES("Cópias repetidas", "O mesmo arquivo salvo mais de uma vez. Uma cópia sempre fica.", true),
    STATUSES("Status vistos", "Status do WhatsApp que tu já viu e ficaram guardados.", true),
    INSTALLERS("Instaladores", "Arquivos .apk em Downloads. O app instalado não é afetado.", true),
    BIG_VIDEOS("Vídeos grandes do WhatsApp", "Vídeos recebidos ou enviados com 16 MB ou mais.", false),
    SENT("Enviados por ti", "Cópias do que tu mandou no WhatsApp. O original costuma estar na galeria.", false),
    OLD_WHATSAPP("Mídia antiga do WhatsApp", "Fotos, vídeos e arquivos com mais de 90 dias.", false),
    OLD_VOICE("Áudios de voz antigos", "Mensagens de voz com mais de 60 dias.", false),
    ARCHIVES("Compactados", "Arquivos .zip, .rar e .7z em Downloads.", false),
    OLD_DOWNLOADS("Downloads antigos", "Qualquer coisa em Downloads com mais de 60 dias.", false),
}

data class CategoryResult(val category: Category, val files: List<FileInfo>) {
    val total: Long get() = files.sumOf { it.size }
}

data class DeleteResult(val deleted: List<String>, val freed: Long, val failed: List<String>)
