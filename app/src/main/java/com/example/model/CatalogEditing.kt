package com.example.model

/** Catalog metadata never replaces the reader's evaluation, diary or progress. */
fun catalogEntryForEditing(candidate: ComicEntry, library: List<ComicEntry>): ComicEntry? {
    val owned = candidate.id.takeIf(String::isNotBlank)?.let { id -> library.firstOrNull { it.id == id } }
        ?: candidate.externalId.takeIf(String::isNotBlank)?.let { id -> library.firstOrNull { it.externalId == id } }
        ?: run {
            if (candidate.id.isNotBlank() || candidate.externalId.isNotBlank() || candidate.displayTitle.isBlank()) {
                return null
            }
            val title = com.example.data.PortugueseComicTranslator.canonicalWorkKey(candidate.displayTitle)
            library.singleOrNull {
                com.example.data.PortugueseComicTranslator.canonicalWorkKey(it.displayTitle) == title &&
                    (candidate.issueNumber <= 0 || it.issueNumber == candidate.issueNumber)
            }
        } ?: return null
    return owned.copy(
        coverUrl = candidate.coverUrl.ifBlank { owned.coverUrl },
        externalId = candidate.externalId.ifBlank { owned.externalId },
        publisher = candidate.publisher.ifBlank { owned.publisher },
        sourceLabel = candidate.sourceLabel.ifBlank { owned.sourceLabel }
    )
}
