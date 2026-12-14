package com.example

import androidx.compose.ui.graphics.Color
import com.example.model.ComicEntry
import com.example.model.ReaderProfile
import com.example.model.ReadingStatus
import com.example.ui.screens.computeReadingStatistics
import com.example.ui.screens.diaryEntriesByMonth
import java.util.Calendar
import java.util.TimeZone
import org.junit.Assert.assertEquals
import org.junit.Test

class ReadingStatsCalendarTest {
    @Test
    fun annualMetricsExcludeOtherYearsAndUseTheCalendarTimeZone() {
        val calendar = Calendar.getInstance(TimeZone.getTimeZone("America/Sao_Paulo")).apply {
            clear()
            set(2028, Calendar.FEBRUARY, 29, 23, 30)
        }
        val stats = computeReadingStatistics(
            comics = listOf(
                comic("other-year", "2027-02-27"),
                comic("prior-day", "2028-02-28"),
                comic("leap-day", "2028-02-29"),
                comic("invalid", "2028-02-30"),
                comic("future", "2028-03-01"),
                comic("legacy", "").copy(addedAt = "2028-02-29T23:00:00"),
                comic("in-progress", "2028-02-29").copy(status = ReadingStatus.READING, currentPage = 10)
            ),
            profile = ReaderProfile(),
            accentColor = Color.Red,
            secondaryColor = Color.Cyan,
            calendar = calendar
        )

        assertEquals(2028, stats.year)
        assertEquals(2, stats.comicsReadThisYear)
        assertEquals(2, stats.monthlyBuckets[Calendar.FEBRUARY].comicsRead)
        assertEquals(0, stats.monthlyBuckets[Calendar.MARCH].comicsRead)
        assertEquals(1, stats.recordedCompletionsToday)
        assertEquals(2, stats.recordedCompletionsThisWeek)
    }

    @Test
    fun sundayRetainsThePreviousDecemberInTheSameWeek() {
        val calendar = Calendar.getInstance(TimeZone.getTimeZone("UTC")).apply {
            clear()
            set(2028, Calendar.JANUARY, 2, 12, 0)
        }
        val stats = computeReadingStatistics(
            comics = listOf(
                comic("previous-week", "2027-12-26"),
                comic("monday", "2027-12-27"),
                comic("sunday", "2028-01-02")
            ),
            profile = ReaderProfile(dailyPagesGoal = 0),
            accentColor = Color.Red,
            secondaryColor = Color.Cyan,
            calendar = calendar
        )

        assertEquals(1, stats.comicsReadThisYear)
        assertEquals(2, stats.recordedCompletionsThisWeek)
        assertEquals(5, stats.dailyPagesGoal)
    }

    @Test
    fun diaryKeepsDistinctYearsAndUsesTheLastRecordedDateForRereads() {
        val grouped = diaryEntriesByMonth(listOf(
            comic("last-year", "2027-02-28"),
            comic("leap-reread", "2028-02-29").copy(rereadCount = 2),
            comic("invalid", "2028-02-30"),
            comic("queued", "2028-03-01").copy(status = ReadingStatus.WANT_TO_READ)
        ))

        assertEquals(listOf("Fevereiro de 2028", "Fevereiro de 2027", "Sem data"), grouped.map { it.key })
        assertEquals(listOf("leap-reread" to "29", "last-year" to "28", "invalid" to "—"),
            grouped.flatMap { it.value }.map { (comic, day) -> comic.id to day })
    }

    private fun comic(id: String, date: String) = ComicEntry(
        id = id, externalId = id, title = id, authors = "", publisher = "", pageCount = 20, readDate = date
    )
}
