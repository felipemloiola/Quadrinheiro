package com.example.data

import android.content.Context
import android.os.Build
import android.os.Trace
import android.util.AtomicFile
import com.example.model.ComicEntry
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.sync.withPermit
import kotlinx.coroutines.withTimeoutOrNull
import org.json.JSONObject
import java.io.File
import kotlin.coroutines.coroutineContext

internal enum class EditorialShelfStatus { Loading, Ready, Partial, Empty, Failed }

internal enum class EditorialPageResult { Advanced, Exhausted, Retry }

internal interface ExploreEditorialSource {
    val titles: List<String>
    val shelves: StateFlow<Map<String, List<ComicEntry>>>
    fun currentPage(shelfTitle: String): Int = 0
    fun isExhausted(shelfTitle: String): Boolean = false
    val shelfStatuses: StateFlow<Map<String, EditorialShelfStatus>>
    suspend fun load(context: Context, retryShelf: String? = null)
    suspend fun loadMoreForShelf(context: Context, shelfTitle: String, page: Int): EditorialPageResult
}

/** Runs a bounded batch and delivers completed entries to one reducer. */
internal suspend fun <Seed, Entry : Any> publishEditorialWave(
    seeds: List<Seed>,
    fetch: suspend (Seed, suspend (Entry) -> Unit) -> Boolean,
    publish: suspend (Entry) -> Unit
): Boolean = coroutineScope {
    data class Event<T>(val entry: T? = null, val answered: Boolean? = null)
    val results = Channel<Event<Entry>>(seeds.size * 2)
    for (seed in seeds) launch {
        val answered = fetch(seed) { results.send(Event(entry = it)) }
        results.send(Event(answered = answered))
    }
    var completed = 0
    var allAnswered = true
    while (completed < seeds.size) {
        val event = results.receive()
        event.entry?.let { publish(it) }
        event.answered?.let {
            completed++
            allAnswered = allAnswered && it
        }
    }
    allAnswered
}

/** Editorial queries are independent from search/catalog pagination and personal taste. */
internal object EditorialDiscovery : ExploreEditorialSource {
    private const val MAX_CACHE_BYTES = 384 * 1024 // 384 KB

    val selections = linkedMapOf(
        "Para começar" to listOf(
            "Batman: Ano Um",
            "Watchmen",
            "Maus",
            "Sandman: Prelúdios e Noturnos",
            "V de Vingança",
            "Persépolis",
            "Marvels",
            "Grandes Astros: Superman",
            "Demolidor: A Queda de Murdock",
            "Homem-Aranha: Azul",
            "Reino do Amanhã",
            "Daytripper"
        ),
        "Universo DC & Vertigo" to listOf(
            "Batman: O Longo Dia das Bruxas",
            "Superman: As Quatro Estações",
            "Batman: O Cavaleiro das Trevas",
            "Batman: A Piada Mortal",
            "Batman: A Corte das Corujas",
            "Asilo Arkham",
            "A Saga do Monstro do Pântano",
            "Sandman: Estação das Brumas",
            "Lanterna Verde: A Noite Mais Densa",
            "Ponto de Ignição",
            "Superman: Entre a Foice e o Martelo",
            "Mulher-Maravilha: Hiketeia",
            "Hellblazer: Hábitos Perigosos",
            "Y: O Último Homem",
            "Supergirl: Mulher do Amanhã",
            "Liga da Justiça: A Nova Fronteira"
        ),
        "Universo Marvel" to listOf(
            "Marvels",
            "Homem-Aranha: Azul",
            "Demolidor: A Queda de Murdock",
            "Homem-Aranha: A Última Caçada de Kraven",
            "Guerra Civil",
            "Capitão América: O Soldado Invernal",
            "Wolverine: Velho Logan",
            "Surpreendentes X-Men",
            "X-Men: A Saga da Fênix Negra",
            "Planeta Hulk",
            "Gavião Arqueiro: Minha Vida Como Uma Arma",
            "Thor: O Carniceiro dos Deuses",
            "Homem de Ferro: Extremis",
            "Demolidor: O Homem Sem Medo",
            "Homem-Aranha: História de Vida",
            "Visão"
        ),
        "Mangás Essenciais" to listOf(
            "Berserk",
            "Akira",
            "Vagabond",
            "Monster",
            "Vinland Saga",
            "Uzumaki",
            "Pluto",
            "Fullmetal Alchemist",
            "Slam Dunk",
            "20th Century Boys",
            "Boa Noite Punpun",
            "Death Note",
            "One Piece",
            "Nausicaä do Vale do Vento"
        ),
        "Independentes & Autorais" to listOf(
            "Saga",
            "Invencível",
            "Hellboy: Sementes da Destruição",
            "Sin City: A Cidade do Pecado",
            "Blacksad",
            "The Walking Dead",
            "Paper Girls",
            "Scott Pilgrim Contra o Mundo",
            "Criminal",
            "Retalhos",
            "Fun Home",
            " Asterios Polyp".trim()
        ),
        "Quadrinhos Nacionais" to listOf(
            "Daytripper",
            "Turma da Mônica: Laços",
            "Turma da Mônica: Lições",
            "Astronauta: Magnetar",
            "Jeremias: Pele",
            "Angola Janga",
            "Cumbe",
            "Tungstênio",
            "Bidu: Caminhos",
            "Piteco: Ingá",
            "Dois Irmãos",
            "Arlindo"
        )
    )
    private val mutable = MutableStateFlow<Map<String, List<ComicEntry>>>(emptyMap())
    override val titles = selections.keys.toList()
    override val shelves = mutable.asStateFlow()
    private val statuses = MutableStateFlow(titles.associateWith { EditorialShelfStatus.Loading })
    override val shelfStatuses = statuses.asStateFlow()
    private val mutex = Mutex()
    private val traceIds = java.util.concurrent.atomic.AtomicInteger()
    private val permits = Semaphore(3)
    private val engine = MultiApiSearchEngine()
    private val inFlight = mutableMapOf<String, CompletableDeferred<Unit>>()
    private val attempted = mutableSetOf<String>()
    private var restored = false
    private val nextPages = java.util.concurrent.ConcurrentHashMap<String, Int>()
    private val pageLocks = titles.associateWith { Mutex() }

    override fun currentPage(shelfTitle: String): Int = nextPages[shelfTitle] ?: 0

    override fun isExhausted(shelfTitle: String): Boolean =
        currentPage(shelfTitle) >= (paginationQueries[shelfTitle]?.size ?: 0) * 2

    private val originalTitles = mapOf(
        "Batman: O Longo Dia das Bruxas" to "Batman The Long Halloween",
        "Superman: As Quatro Estações" to "Superman For All Seasons",
        "Batman: Ano Um" to "Batman Year One",
        "Batman: O Cavaleiro das Trevas" to "Batman The Dark Knight Returns",
        "Batman: A Piada Mortal" to "Batman The Killing Joke",
        "Batman: A Corte das Corujas" to "Batman The Court of Owls",
        "Asilo Arkham" to "Arkham Asylum",
        "A Saga do Monstro do Pântano" to "Saga of the Swamp Thing",
        "Sandman: Prelúdios e Noturnos" to "Sandman Preludes and Nocturnes",
        "Sandman: Estação das Brumas" to "Sandman Season of Mists",
        "Lanterna Verde: A Noite Mais Densa" to "Green Lantern Blackest Night",
        "Ponto de Ignição" to "Flashpoint",
        "Superman: Entre a Foice e o Martelo" to "Superman Red Son",
        "Grandes Astros: Superman" to "All-Star Superman",
        "Mulher-Maravilha: Hiketeia" to "Wonder Woman The Hiketeia",
        "Hellblazer: Hábitos Perigosos" to "Hellblazer Dangerous Habits",
        "Y: O Último Homem" to "Y The Last Man",
        "Supergirl: Mulher do Amanhã" to "Supergirl Woman of Tomorrow",
        "Liga da Justiça: A Nova Fronteira" to "DC The New Frontier",
        "Reino do Amanhã" to "Kingdom Come",
        "Homem-Aranha: Azul" to "Spider-Man Blue",
        "Homem-Aranha: A Última Caçada de Kraven" to "Spider-Man Kraven's Last Hunt",
        "Homem-Aranha: História de Vida" to "Spider-Man Life Story",
        "Demolidor: A Queda de Murdock" to "Daredevil Born Again",
        "Demolidor: O Homem Sem Medo" to "Daredevil The Man Without Fear",
        "Guerra Civil" to "Civil War",
        "Capitão América: O Soldado Invernal" to "Captain America Winter Soldier",
        "Wolverine: Velho Logan" to "Wolverine Old Man Logan",
        "Surpreendentes X-Men" to "Astonishing X-Men",
        "X-Men: A Saga da Fênix Negra" to "X-Men The Dark Phoenix Saga",
        "Planeta Hulk" to "Planet Hulk",
        "Gavião Arqueiro: Minha Vida Como Uma Arma" to "Hawkeye My Life as a Weapon",
        "Thor: O Carniceiro dos Deuses" to "Thor God Butcher",
        "Homem de Ferro: Extremis" to "Iron Man Extremis",
        "Visão" to "The Vision Tom King",
        "V de Vingança" to "V for Vendetta",
        "Boa Noite Punpun" to "Goodnight Punpun",
        "Nausicaä do Vale do Vento" to "Nausicaa of the Valley of the Wind",
        "Invencível" to "Invincible",
        "Hellboy: Sementes da Destruição" to "Hellboy Seed of Destruction",
        "Sin City: A Cidade do Pecado" to "Sin City The Hard Goodbye",
        "Retalhos" to "Blankets Craig Thompson"
    )

    private val paginationQueries = mapOf(
        "Para começar" to listOf("Graphic Novel Clássica", "Batman", "Watchmen"),
        "Universo DC & Vertigo" to listOf("DC Comics", "Vertigo", "Liga da Justiça", "Superman"),
        "Universo Marvel" to listOf("Marvel Comics", "X-Men", "Vingadores", "Demolidor"),
        "Mangás Essenciais" to listOf("Seinen Manga", "Naoki Urasawa", "Takehiko Inoue", "Osamu Tezuka"),
        "Independentes & Autorais" to listOf("Image Comics", "Dark Horse", "Ed Brubaker", "Jeff Lemire"),
        "Quadrinhos Nacionais" to listOf("MSP Graphic", "Fábio Moon Gabriel Bá", "Marcelo D'Salete", "Quadrinhos na Cia")
    )

    internal fun select(seed: String, items: List<ComicEntry>): ComicEntry? {
        val words = CatalogSearchPolicy.normalize(PortugueseComicTranslator.translateTitleToPtBr(seed))
            .split(' ').filter { it.length > 2 && it !in setOf("das", "dos", "the", "uma", "como") }
        return CatalogSearchPolicy.deduplicateByCanonicalWork(items, "PT")
            .filter { c ->
                val title = CatalogSearchPolicy.normalize(PortugueseComicTranslator.translateTitleToPtBr(c.displayTitle))
                (words.isNotEmpty() && words.all { title.contains(it) } &&
                    (words.size > 1 || title.startsWith(words.single()))) ||
                    originalTitles[seed]?.let { original ->
                        val raw = CatalogSearchPolicy.normalize(c.title)
                        CatalogSearchPolicy.normalize(original).split(' ').filter { it.length > 2 && it !in setOf("the", "for", "and") }.all(raw::contains)
                    } == true
            }.maxByOrNull { c ->
                (if (PortugueseComicTranslator.canonicalWorkKey(c.displayTitle) == PortugueseComicTranslator.canonicalWorkKey(seed)) 1000 else 0) +
                    (if (CatalogSearchPolicy.isPortugueseEdition(c)) 100 else 0) +
                    (if (c.coverUrl.isNotBlank()) 10 else 0) + (if (c.pageCount > 0) 5 else 0)
            }
    }

    private fun persistCache(file: AtomicFile) {
        runCatching {
            val json = JSONObject()
            val persistedPages = JSONObject()
            mutable.value.forEach { (key, comics) ->
                val encoded = PersonalizedDiscovery.encodeRecommendationsWithByteBudget(
                    comics.map { RecommendedComic(it, "Seleção editorial", 1, "EDITORIAL") },
                    maxItems = 48,
                    maxBytesUtf8 = 56 * 1024
                )
                json.put(key, encoded)
                if (org.json.JSONArray(encoded).length() == comics.size) persistedPages.put(key, currentPage(key))
            }
            json.put("_pages", persistedPages)
            val payload = json.toString().toByteArray(Charsets.UTF_8)
            if (payload.size <= MAX_CACHE_BYTES) {
                val output = file.startWrite()
                try { output.write(payload); file.finishWrite(output) }
                catch (error: Exception) { file.failWrite(output); throw error }
            }
        }
    }

    override suspend fun load(context: Context, retryShelf: String?) {
        val file = AtomicFile(File(context.filesDir, "discovery-editorial-v3.json"))
        mutex.withLock {
            if (!restored) {
                restored = true
                runCatching { File(context.filesDir, "discovery-editorial-v2.json").delete() }
                runCatching {
                    check(file.baseFile.length() <= MAX_CACHE_BYTES)
                    val bytes = file.openRead().use { it.readBytes() }
                    check(bytes.size <= MAX_CACHE_BYTES)
                    val json = JSONObject(String(bytes, Charsets.UTF_8))
                    val pages = json.optJSONObject("_pages")
                    selections.keys.forEach { title ->
                        pages?.optInt(title, 0)?.takeIf { it > 0 }?.let { nextPages[title] = it }
                    }
                    mutable.value = selections.keys.associateWith { title ->
                        PersonalizedDiscovery.decodeCachedRecommendations(json.optString(title)).map { it.comic }
                    }
                }
            }
        }
        coroutineScope {
            for ((title, seeds) in selections) launch {
                if (retryShelf != null && title != retryShelf) return@launch
                val reservation = CompletableDeferred<Unit>()
                val previous = mutex.withLock {
                    if (retryShelf == null && title in attempted) return@launch
                    inFlight.putIfAbsent(title, reservation)
                }
                if (previous != null) {
                    previous.await()
                    return@launch
                }
                val traceId = traceIds.incrementAndGet()
                if (Build.VERSION.SDK_INT >= 29) Trace.beginAsyncSection("Editorial shelf load", traceId)
                try {
                    val minSatisfied = minOf(10, (seeds.size * 3) / 4)
                    if (retryShelf == null && (mutable.value[title]?.size ?: 0) >= minSatisfied) {
                        statuses.update { it + (title to EditorialShelfStatus.Ready) }
                        mutex.withLock { attempted.add(title) }
                        return@launch
                    }
                    statuses.update { it + (title to EditorialShelfStatus.Loading) }
                    val existingKeys = mutable.value[title].orEmpty()
                        .map { PortugueseComicTranslator.canonicalWorkKey(it.displayTitle) }
                        .toHashSet()
                    val pendingSeeds = seeds.filter { seed ->
                        PortugueseComicTranslator.canonicalWorkKey(seed) !in existingKeys
                    }
                    var allAnswered = true
                    for (wave in pendingSeeds.chunked(6)) {
                        val answered = publishEditorialWave(
                            wave,
                            fetch = { seed, publish ->
                                permits.withPermit {
                                    var published = false
                                    try {
                                        withTimeoutOrNull(9500) {
                                            engine.searchForUser(
                                                originalTitles[seed] ?: seed,
                                                searchLanguage = "PT",
                                                provider = "MULTI",
                                                hdCovers = true
                                            ).collect { batch ->
                                                if (!published) select(seed, batch)?.let {
                                                    publish(it)
                                                    published = true
                                                }
                                            }
                                            true
                                        } == true
                                    } catch (cancel: CancellationException) { throw cancel }
                                    catch (_: Exception) { false }
                                }
                            },
                            publish = { entry: ComicEntry ->
                                mutex.withLock {
                                    val current = mutable.value[title].orEmpty()
                                    val candidates = current + entry
                                    if (current.size < 48 &&
                                        CatalogSearchPolicy.deduplicateByCanonicalWork(candidates, "PT").size > current.size
                                    ) {
                                        Trace.beginSection("Editorial entry publish")
                                        try { mutable.value = mutable.value + (title to candidates) }
                                        finally { Trace.endSection() }
                                    }
                                }
                            }
                        )
                        allAnswered = allAnswered && answered
                    }
                    val status = when {
                        !mutable.value[title].isNullOrEmpty() ->
                            if (allAnswered) EditorialShelfStatus.Ready else EditorialShelfStatus.Partial
                        allAnswered -> EditorialShelfStatus.Empty
                        else -> EditorialShelfStatus.Failed
                    }
                    statuses.update { it + (title to status) }
                    mutex.withLock {
                        attempted.add(title)
                        if (!mutable.value[title].isNullOrEmpty()) persistCache(file)
                    }
                } finally {
                    if (Build.VERSION.SDK_INT >= 29) Trace.endAsyncSection("Editorial shelf load", traceId)
                    kotlinx.coroutines.withContext(kotlinx.coroutines.NonCancellable) {
                        mutex.withLock { inFlight.remove(title) }
                        reservation.complete(Unit)
                    }
                }
            }
        }
    }

    /** Carrega página complementar sob demanda quando o leitor expande uma coleção editorial. */
    override suspend fun loadMoreForShelf(context: Context, shelfTitle: String, page: Int): EditorialPageResult {
        val lock = pageLocks[shelfTitle] ?: return EditorialPageResult.Exhausted
        return lock.withLock { fetchShelfPage(context, shelfTitle, page) }
    }

    private suspend fun fetchShelfPage(context: Context, shelfTitle: String, requestedPage: Int): EditorialPageResult {
        val queries = paginationQueries[shelfTitle] ?: return EditorialPageResult.Exhausted
        val page = currentPage(shelfTitle)
        if (requestedPage < page) return EditorialPageResult.Advanced
        if (requestedPage > page) return EditorialPageResult.Retry
        val lastPage = queries.size * 2 - 1
        if (page !in 0..lastPage || mutable.value[shelfTitle].orEmpty().size >= 48) return EditorialPageResult.Exhausted
        val term = queries[page % queries.size]
        var fetched = emptyList<ComicEntry>()
        // Each cursor belongs to one source. A cached search cannot stand in for a failed next page.
        val answered = try {
            if (page < queries.size) {
                withTimeoutOrNull(8000) {
                    var coverage = MultiApiSearchEngine.SearchCoverage.UNAVAILABLE
                    engine.searchCandidates(term, "MULTI") { coverage = it }.collect { batch ->
                        if (batch.isNotEmpty()) fetched = batch
                    }
                    coverage == MultiApiSearchEngine.SearchCoverage.COMPLETE
                } == true
            } else {
                val extra = withTimeoutOrNull(5000) {
                    PortugueseBookSources.googlePortuguese(term, page = 1)
                        .map(AdditionalCatalogSources::localize).filter(PortugueseSearchPolicy::accepts)
                }
                fetched = extra.orEmpty()
                extra != null
            }
        } catch (cancel: CancellationException) { throw cancel }
        catch (_: Exception) { false }

        if (!answered && fetched.isEmpty()) return EditorialPageResult.Retry
        return mutex.withLock {
            coroutineContext.ensureActive()
            val current = mutable.value[shelfTitle].orEmpty()
            val seen = current.mapTo(mutableSetOf()) { PortugueseComicTranslator.canonicalWorkKey(it.displayTitle) }
            val additions = CatalogSearchPolicy.deduplicateByCanonicalWork(
                fetched.filter { it.coverUrl.isNotBlank() }, "PT"
            ).filter { seen.add(PortugueseComicTranslator.canonicalWorkKey(it.displayTitle)) }
            val merged = (current + additions).take(48)
            if (merged.size > current.size) {
                mutable.value = mutable.value + (shelfTitle to merged)
            }
            if (answered) nextPages[shelfTitle] = page + 1
            if (answered || merged.size > current.size) {
                persistCache(AtomicFile(File(context.filesDir, "discovery-editorial-v3.json")))
            }
            if (!answered) EditorialPageResult.Retry
            else if (merged.size >= 48 || page == lastPage) EditorialPageResult.Exhausted else EditorialPageResult.Advanced
        }
    }
}
