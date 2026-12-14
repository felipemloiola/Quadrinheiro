package com.example.ui.components

import androidx.compose.runtime.Immutable
import com.example.model.ComicEntry
import com.example.model.ComicMoment
import com.example.model.ReadingStatus
import java.util.GregorianCalendar
import java.util.TimeZone
import kotlin.math.roundToInt

@Immutable
internal data class ShareCardFacts(
    val type: SocialShareCardType,
    val title: String,
    val detail: String? = null,
    val progress: String? = null,
    val rating: Float? = null,
    val quote: String? = null,
    val goals: ShareGoalFacts? = null
) {
    val description: String
        get() = listOfNotNull(
            type.label.takeUnless { type == SocialShareCardType.GOAL_SUMMARY },
            title, detail, progress, quote?.let { "“$it”" },
            rating?.let { "Nota ${it.toString().removeSuffix(".0").replace('.', ',')} de 5" },
            goals?.pageSummary, goals?.workSummary, goals?.progressPercent?.let { "$it% da meta" }
        ).joinToString(". ")
}

@Immutable
internal data class ShareGoalFacts(
    val pageSummary: String,
    val workSummary: String,
    val progressPercent: Int?
)

internal enum class ShareGoalPeriod(val label: String) {
    ANNUAL("Meta anual"), MONTHLY("Resumo do mês");

    companion object {
        fun fromRequest(value: String) = entries.firstOrNull { it.name == value } ?: ANNUAL
    }
}

/** An external ID identifies an edition. A conflicting external ID never borrows a local record. */
internal fun findShareReading(target: ComicEntry?, library: List<ComicEntry>): ComicEntry? {
    target ?: return null
    return library.firstOrNull {
        target.id.isNotBlank() && it.id == target.id &&
            (target.externalId.isBlank() || it.externalId.isBlank() || target.externalId == it.externalId)
    } ?: library.singleOrNull { target.externalId.isNotBlank() && it.externalId == target.externalId }
}

internal fun shareCardTypes(target: ComicEntry?, reading: ComicEntry?, hasRequestedMoment: Boolean = false): List<SocialShareCardType> = buildList {
    if (target != null) {
        when (reading?.status) {
            ReadingStatus.READ -> add(SocialShareCardType.COMPLETED_READING)
            ReadingStatus.READING -> add(SocialShareCardType.EPIC_MOMENT)
            else -> add(SocialShareCardType.COMIC)
        }
        if (SocialShareCardType.EPIC_MOMENT !in this && (reading?.moments.orEmpty().isNotEmpty() || hasRequestedMoment)) {
            add(SocialShareCardType.EPIC_MOMENT)
        }
    }
    add(SocialShareCardType.GOAL_SUMMARY)
}

internal fun resolveShareCardFacts(
    request: SocialShareRequest,
    sessionOwner: String?,
    library: List<ComicEntry>,
    yearlyGoal: Int,
    year: Int,
    month: Int,
    selectedType: SocialShareCardType = request.initialCardType,
    period: ShareGoalPeriod = ShareGoalPeriod.fromRequest(request.initialGoalPeriod),
    selectedMoment: ComicMoment? = null,
    showReadingProgress: Boolean = false
): ShareCardFacts? {
    if (sessionOwner == null || (request.sessionOwner != null && sessionOwner != request.sessionOwner)) return null
    val target = request.targetComic
    val reading = findShareReading(target, library)
    val requestedMoment = request.initialMomentId?.let { id ->
        reading?.moments?.firstOrNull { it.id == id }
            ?: target?.moments?.firstOrNull { it.id == id }
    }
    val types = shareCardTypes(target, reading, requestedMoment != null)
    val type = selectedType.takeIf { it in types } ?: types.first()
    if (type == SocialShareCardType.GOAL_SUMMARY || target == null) {
        val monthly = period == ShareGoalPeriod.MONTHLY
        val datedReads = library.asSequence()
            .filter { it.status == ReadingStatus.READ }
            .filter { comic -> parseShareDate(comic.readDate)?.let { it.year == year && (!monthly || it.month == month) } == true }
            .toList()
        val goal = yearlyGoal.takeIf { !monthly && it > 0 }
        return ShareCardFacts(
            type = SocialShareCardType.GOAL_SUMMARY,
            title = if (monthly) "${shareMonths[month - 1]} de $year" else "Metas de $year",
            goals = ShareGoalFacts(
                pageSummary = "${datedReads.sumOf { it.pageCount.coerceAtLeast(0).toLong() }} páginas registradas",
                workSummary = if (goal == null) "${datedReads.size} HQs concluídas" else "${datedReads.size} de $goal HQs concluídas",
                progressPercent = goal?.let { (datedReads.size.toFloat() / it * 100).roundToInt() }
            )
        )
    }

    val title = target.displayTitle.ifBlank { reading?.displayTitle.orEmpty() }.ifBlank { "HQ" }
    val rating = reading?.rating?.takeIf { it.isFinite() && it > 0f && it <= 5f }
    return when (type) {
        SocialShareCardType.COMIC -> ShareCardFacts(
            type, title,
            detail = target.authors.ifBlank { reading?.authors.orEmpty() }.ifBlank { null },
            progress = "Quero ler".takeIf { reading?.status == ReadingStatus.WANT_TO_READ },
            rating = rating
        )
        SocialShareCardType.COMPLETED_READING -> ShareCardFacts(
            type, title,
            detail = reading?.readDate?.let(::formatPortugueseCompletionDate)?.ifBlank { null },
            rating = rating
        )
        SocialShareCardType.EPIC_MOMENT -> {
            val activeReading = reading?.takeIf { it.status == ReadingStatus.READING }
            val savedMoment = selectedMoment?.takeIf { selected ->
                selected.id == requestedMoment?.id || reading?.moments.orEmpty().any { it.id == selected.id }
            } ?: requestedMoment ?: reading?.moments?.firstOrNull().takeUnless { reading?.status == ReadingStatus.READING }
            val moment = savedMoment.takeUnless { showReadingProgress && activeReading != null }
            val page = if (moment == null) activeReading?.currentPage else moment.page
            val total = activeReading?.pageCount?.takeIf { it > 0 }
            val progress = page?.takeIf { it > 0 }?.let {
                if (moment == null && total != null && it <= total) "Página $it de $total · ${(it.toDouble() / total * 100).roundToInt()}%"
                else "Página $it"
            }
            ShareCardFacts(type, title, "Lendo".takeIf { activeReading != null }, progress, rating, moment?.note?.trim()?.ifBlank { null })
        }
        SocialShareCardType.GOAL_SUMMARY -> error("As metas são resolvidas antes dos formatos de HQ")
    }
}

private val shareMonths = listOf(
    "Janeiro", "Fevereiro", "Março", "Abril", "Maio", "Junho",
    "Julho", "Agosto", "Setembro", "Outubro", "Novembro", "Dezembro"
)

private data class ShareDate(val year: Int, val month: Int, val day: Int)

private fun parseShareDate(rawDate: String): ShareDate? {
    val parts = rawDate.trim().take(10).split("-")
    if (parts.size != 3) return null
    val year = parts[0].toIntOrNull()?.takeIf { it in 1..9999 } ?: return null
    val month = parts[1].toIntOrNull()?.takeIf { it in 1..12 } ?: return null
    val day = parts[2].toIntOrNull()?.takeIf { it in 1..31 } ?: return null
    val calendar = GregorianCalendar(TimeZone.getTimeZone("UTC")).apply {
        clear()
        isLenient = false
        set(year, month - 1, day)
    }
    return try {
        calendar.timeInMillis
        ShareDate(year, month, day)
    } catch (_: IllegalArgumentException) {
        null
    }
}

fun formatPortugueseCompletionDate(rawDate: String): String = parseShareDate(rawDate)?.let {
    "Concluído em ${it.day} de ${shareMonths[it.month - 1]} de ${it.year}"
}.orEmpty()
