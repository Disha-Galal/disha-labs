package com.disha.audioplayer.core

private val separators = Regex("[_\\s]+")
private val extension =
    Regex("(?i)\\.(mp3|m4a|aac|wav|flac|ogg|opus|mp4|mkv|webm|3gp|mov|avi|m4v|ts)$")
private val volume = Regex("(?i)^(primary|external_primary|[0-9a-f]{4}-[0-9a-f]{4}):")
private val unknown = setOf("", "<unknown>", "unknown", "null", "unknown artist", "unknown album")

fun tag(value: String?): String? =
    value?.trim()?.takeUnless {
        it.lowercase() in unknown || it.startsWith('/') || volume.containsMatchIn(it) || "://" in it
    }

private fun leaf(value: String) =
    value
        .trim()
        .trimEnd('/', '\\')
        .substringAfterLast('/')
        .substringAfterLast('\\')
        .replace(volume, "")

fun folderLabel(path: String): String = tag(leaf(path).replace(separators, " ")) ?: "Disha Media"

fun trackLabel(title: String?, filename: String): String {
    val base = leaf(filename).replace(extension, "")
    val clean = tag(title)?.replace(extension, "")
    if (!clean.isNullOrBlank() && !clean.equals(base, true) && '/' !in clean && '\\' !in clean)
        return clean
    return tag(base.replace(separators, " ")) ?: "Disha Media"
}
