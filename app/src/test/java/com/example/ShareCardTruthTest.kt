package com.example

import com.example.model.ComicEntry
import com.example.model.ComicMoment
import com.example.model.ReadingStatus
import com.example.ui.components.ShareGoalPeriod
import com.example.ui.components.SocialShareCardType
import com.example.ui.components.SocialShareRequest
import com.example.ui.components.resolveShareCardFacts
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ShareCardTruthTest {
    private val comic = ComicEntry("catalog-b", "edition-b", "Dupla edição", authors = "Pessoa autora", publisher = "Editora")
    private val request = SocialShareRequest(comic = comic, sessionOwner = "reader-a")

    private fun facts(library: List<ComicEntry>, request: SocialShareRequest = this.request, owner: String? = "reader-a") =
        resolveShareCardFacts(request, owner, library, yearlyGoal = 12, year = 2026, month = 12)

    @Test fun editionIdentityWinsOverSimilarCatalogMetadata() {
        val another = comic.copy(externalId = "edition-a", rating = 5f, currentPage = 160, readDate = "2026-12-03")
        val result = facts(listOf(another))!!
        assertEquals(SocialShareCardType.COMIC, result.type)
        assertEquals("Pessoa autora", result.detail)
        assertNull(result.rating)
        assertNull(result.progress)
        assertFalse(result.description.contains("Concluída"))
        val registered = comic.copy(id = "local-edition-b", rating = 3.5f, readDate = "2026-12-04")
        assertEquals(3.5f, facts(listOf(another, registered))!!.rating)
    }

    @Test fun aCompletedReadingShowsOnlyValidRatings() {
        listOf(0f, -0.5f, 5.5f, Float.NaN, Float.POSITIVE_INFINITY, Float.NEGATIVE_INFINITY).forEach { rating ->
            val result = facts(listOf(comic.copy(rating = rating)))!!
            assertEquals(SocialShareCardType.COMPLETED_READING, result.type)
            assertNull(result.rating)
            assertFalse(result.description.contains("Nota"))
        }
        listOf(.5f, 3.5f, 5f).forEach { rating ->
            assertEquals(rating, facts(listOf(comic.copy(rating = rating)))!!.rating)
        }
        assertTrue(facts(listOf(comic.copy(rating = 3.5f)))!!.description.contains("Nota 3,5 de 5"))
    }

    @Test fun queueAndActiveReadingNeverBecomeCompleted() {
        val queue = facts(listOf(comic.copy(status = ReadingStatus.WANT_TO_READ, readDate = "2026-12-13")))!!
        assertEquals(SocialShareCardType.COMIC, queue.type)
        assertEquals("Quero ler", queue.progress)
        assertNull(queue.rating)

        val reading = comic.copy(status = ReadingStatus.READING, currentPage = 32, pageCount = 0, moments = listOf(ComicMoment("moment", 11, note = "Trecho real")))
        val unknown = facts(listOf(reading))!!
        assertEquals(SocialShareCardType.EPIC_MOMENT, unknown.type)
        assertEquals("Página 32", unknown.progress)
        assertNull(unknown.quote)
        assertEquals("Página 32 de 64 · 50%", facts(listOf(reading.copy(pageCount = 64)))!!.progress)
        assertEquals("Página 32", facts(listOf(reading.copy(pageCount = 10)))!!.progress)
        val moment = facts(listOf(reading), request.copy(initialCardType = SocialShareCardType.EPIC_MOMENT, initialMomentId = "moment"))!!
        assertEquals("Trecho real", moment.quote)
        assertEquals("Página 11", moment.progress)
    }

    @Test fun ownerChangeInvalidatesTheWholeShareRequest() {
        assertNull(facts(listOf(comic.copy(rating = 5f)), owner = "reader-b"))
        assertNull(facts(emptyList(), owner = null))
        assertEquals(SocialShareCardType.COMIC, facts(emptyList(), request.copy(sessionOwner = "reader-b"), "reader-b")!!.type)
    }

    @Test fun goalsUseDatedRecordsFromTheSelectedPeriodWithNoSampleWork() {
        val entries = listOf(
            comic.copy(readDate = "2026-12-10", pageCount = 100),
            comic.copy(id = "earlier", readDate = "2026-08-10", pageCount = 200),
            comic.copy(id = "other-year", readDate = "2025-12-10", pageCount = 90),
            comic.copy(id = "undated", readDate = "", pageCount = 80),
            comic.copy(id = "queue", status = ReadingStatus.WANT_TO_READ, readDate = "2026-12-10", pageCount = 80)
        )
        val goal = request.copy(initialCardType = SocialShareCardType.GOAL_SUMMARY)
        val annual = facts(entries, goal)!!
        assertEquals("Metas de 2026", annual.title)
        assertEquals("300 páginas registradas", annual.goals?.pageSummary)
        assertEquals(17, annual.goals?.progressPercent)
        val monthly = facts(entries, goal.copy(initialGoalPeriod = ShareGoalPeriod.MONTHLY.name))!!
        assertEquals("Dezembro de 2026", monthly.title)
        assertEquals("100 páginas registradas", monthly.goals?.pageSummary)
        assertNull(monthly.goals?.progressPercent)
        val empty = facts(emptyList(), SocialShareRequest())!!
        assertEquals(SocialShareCardType.GOAL_SUMMARY, empty.type)
        assertEquals("0 páginas registradas", empty.goals?.pageSummary)
        assertNull(empty.rating)
        assertFalse(annual.description.contains(comic.title))
    }
}
