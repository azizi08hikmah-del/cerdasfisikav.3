package com.example.data

import com.example.sync.GoogleDriveMediaManager

data class ParsedOptionContent(
    val text: String,
    val imageUri: String
) {
    val hasImage: Boolean get() = imageUri.isNotBlank()
    val hasText: Boolean get() = text.isNotBlank()
    val isNotBlank: Boolean get() = hasText || hasImage

    fun summaryLabel(): String = when {
        hasText && hasImage -> "$text [Gambar]"
        hasImage -> "[Gambar]"
        else -> text
    }
}

/**
 * Encodes optional option image URIs inside the existing `options: List<String>` field
 * so Firestore rules, Room tables, and offline SyncBundles remain 100% compatible.
 *
 * Formats supported when decoding:
 * - Plain text: `"10 m/s"`
 * - Image only: `"[[IMG:https://...]]"`
 * - Text + image: `"10 m/s\n[[IMG:https://...]]"`
 * - Bare image/Drive URL pasted via CSV/Copas: `"https://drive.google.com/file/d/.../view"` or `"https://.../grafik.png"`
 */
object QuestionOptionCodec {
    private const val IMG_PREFIX = "[[IMG:"
    private const val IMG_SUFFIX = "]]"
    private val IMG_TAG_REGEX = Regex("""\[\[IMG:(.*?)]]""", RegexOption.DOT_MATCHES_ALL)
    private val IMAGE_EXT_REGEX = Regex("""\.(jpg|jpeg|png|webp|gif|bmp)(\?.*|#.*)?$""", RegexOption.IGNORE_CASE)

    fun encode(rawText: String, rawImageUri: String): String {
        val cleanText = rawText.trim()
        val cleanImg = GoogleDriveMediaManager.normalizeShareableMediaUrl(rawImageUri).trim().take(500)
        return when {
            cleanImg.isBlank() -> cleanText
            cleanText.isBlank() -> "$IMG_PREFIX$cleanImg$IMG_SUFFIX"
            else -> "$cleanText\n$IMG_PREFIX$cleanImg$IMG_SUFFIX"
        }
    }

    fun decode(rawOption: String): ParsedOptionContent {
        val trimmed = rawOption.trim()
        if (trimmed.isEmpty()) return ParsedOptionContent(text = "", imageUri = "")

        val match = IMG_TAG_REGEX.find(trimmed)
        if (match != null) {
            val img = GoogleDriveMediaManager.normalizeShareableMediaUrl(match.groupValues[1]).trim()
            val text = trimmed.removeRange(match.range).trim()
            return ParsedOptionContent(text = text, imageUri = img)
        }

        if (isStandaloneImageUri(trimmed)) {
            return ParsedOptionContent(
                text = "",
                imageUri = GoogleDriveMediaManager.normalizeShareableMediaUrl(trimmed)
            )
        }

        return ParsedOptionContent(text = trimmed, imageUri = "")
    }

    fun extractImageUri(rawOption: String): String? =
        decode(rawOption).imageUri.takeIf { it.isNotBlank() }

    fun hasAnyImage(options: List<String>): Boolean =
        options.any { decode(it).hasImage }

    fun rewriteImageUri(rawOption: String, rewriter: (String) -> String): String {
        val parsed = decode(rawOption)
        if (!parsed.hasImage) return rawOption
        val updatedUri = rewriter(parsed.imageUri)
        if (updatedUri == parsed.imageUri) return rawOption
        return encode(parsed.text, updatedUri)
    }

    private fun isStandaloneImageUri(value: String): Boolean {
        if ('\n' in value || ' ' in value) return false
        if (value.startsWith("file://", ignoreCase = true) && value.contains("/media_uploads/")) {
            return true
        }
        if (value.startsWith("http://", ignoreCase = true) || value.startsWith("https://", ignoreCase = true)) {
            if (GoogleDriveMediaManager.extractGoogleDriveFileId(value) != null) return true
            if (IMAGE_EXT_REGEX.containsMatchIn(value)) return true
        }
        return false
    }
}
