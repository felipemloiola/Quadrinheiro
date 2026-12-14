package com.example.data

import com.example.model.ApiDiagnosticsReport
import com.example.model.ApiEndpointStatus
import com.example.model.ComicEntry
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.channelFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.supervisorScope
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.sync.withPermit
import kotlinx.coroutines.withTimeoutOrNull
import okhttp3.Dispatcher
import okhttp3.Dns
import okhttp3.OkHttpClient
import java.net.Inet6Address
import java.net.InetAddress
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.concurrent.TimeUnit

open class MultiApiSearchEngine {
    companion object {
        val ipv4FirstDns = object : Dns {
            override fun lookup(hostname: String): List<InetAddress> = try { Dns.SYSTEM.lookup(hostname).sortedBy { it is Inet6Address } }
                catch (_: Throwable) { try { Dns.SYSTEM.lookup(hostname) } catch (_: Throwable) { emptyList() } }
        }
        val fastImageAndApiDispatcher = Dispatcher().apply { maxRequests = 64; maxRequestsPerHost = 24 }
        private val defaultHttpClient: OkHttpClient by lazy(LazyThreadSafetyMode.SYNCHRONIZED) {
            OkHttpClient.Builder().dns(ipv4FirstDns).dispatcher(fastImageAndApiDispatcher).addInterceptor { chain ->
                val original = chain.request()
                val builder = original.newBuilder()
                if (original.header("User-Agent") == null) {
                    builder.header("User-Agent", "Mozilla/5.0 (X11; Linux x86_64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/124.0.0.0 Safari/537.36")
                }
                val accept = original.header("Accept")
                if (accept == null || accept == "*/*" || accept == "image/*") {
                    builder.header("Accept", SafeImageFormats.ACCEPT_RASTER_HEADER)
                }
                chain.proceed(builder.build())
            }.connectTimeout(6000, TimeUnit.MILLISECONDS).readTimeout(8000, TimeUnit.MILLISECONDS).build()
        }
        @Volatile private var customHttpClient: OkHttpClient? = null
        var sharedHttpClient: OkHttpClient
            get() = customHttpClient ?: defaultHttpClient
            set(value) { customHttpClient = value }
        const val HTTP_CACHE_BUDGET_BYTES = 8L * 1024 * 1024
        @Volatile private var isCacheInitialized = false
        @Synchronized fun initHttpCache(context: android.content.Context) {
            if (isCacheInitialized) return
            try {
                // Legacy file removal belongs to CacheMaintenance's IO migration.
                // MultiApiSearchEngine já possui cache LRU em memória (48 requisições completas).
                // Não adicionamos cache OkHttp em disco para buscas e navegação para evitar inchaço progressivo.
                isCacheInitialized = true
            } catch (_: Throwable) { }
        }
    }

    enum class SearchCoverage { COMPLETE, PARTIAL, UNAVAILABLE }

    private data class SearchSnapshot(
        val items: List<ComicEntry>,
        val pendingSources: Set<Pair<String, String>>,
        val savedAt: Long
    )

    private val cache = object : LinkedHashMap<String, SearchSnapshot>(48, .75f, true) {
        override fun removeEldestEntry(eldest: MutableMap.MutableEntry<String, SearchSnapshot>?) = size > 48
    }
    @Suppress("UNUSED_PARAMETER")
    fun searchCacheKey(query: String, searchLanguage: String, provider: String, hdCovers: Boolean): String =
        (provider + ":" + searchLanguage + ":" + query.trim().take(100)).lowercase(Locale.ROOT)

    fun getCached(key: String, hdCovers: Boolean = true): List<ComicEntry>? {
        val resolved = if (key.count { it == ':' } >= 2) key else searchCacheKey(key, "ALL", "MULTI", true)
        return synchronized(cache) { cache[resolved] }
            ?.takeIf { it.pendingSources.isEmpty() }?.items?.map { AdditionalCatalogSources.coverVariant(it, hdCovers) }
    }

    fun updateCachedComicTranslation(comic: ComicEntry) {
        synchronized(cache) {
            cache.entries.forEach { entry ->
                val current = entry.value
                entry.setValue(current.copy(items = current.items.map {
                    if (it.id == comic.id) comic.copy(coverUrl = it.coverUrl) else it
                }))
            }
        }
    }

    internal open fun searchCandidates(
        query: String,
        provider: String,
        coverage: (SearchCoverage) -> Unit
    ): Flow<List<ComicEntry>> = search(query, "PT", provider, true, reportUnavailable = false, coverage = coverage)

    suspend fun resolveBestCoverUrl(title: String, authors: String = ""): String {
        val key = PortugueseComicTranslator.canonicalWorkKey(title)
        return try { ComicVineCatalog.search(title).items.firstOrNull { PortugueseComicTranslator.canonicalWorkKey(it.displayTitle) == key }?.coverUrl.orEmpty() }
        catch (cancel: CancellationException) { throw cancel } catch (_: Exception) { "" }
    }
    suspend fun fetchSequenceIssuesOnline(comic: ComicEntry, hdCovers: Boolean = true): List<ComicEntry> = try { ComicVineCatalog.resolve(comic)?.issues.orEmpty() }
        catch (cancel: CancellationException) { throw cancel } catch (_: Exception) { emptyList() }
    suspend fun prewarmPopularSearches(context: android.content.Context? = null) {
        try {
            ModernCatalog.load(context = context)
        } catch (cancel: CancellationException) {
            throw cancel
        } catch (_: Exception) {
        }
    }
    open fun searchOnlineProgressive(query: String, searchLanguage: String = "PT", provider: String = "MULTI", hdCovers: Boolean = true): Flow<List<ComicEntry>> =
        search(query, searchLanguage, provider, hdCovers, reportUnavailable = false)

    internal fun searchForUser(
        query: String, searchLanguage: String, provider: String, hdCovers: Boolean, groupWorks: Boolean = true
    ): Flow<List<ComicEntry>> =
        search(query, searchLanguage, provider, hdCovers, reportUnavailable = true, groupWorks = groupWorks)

    private fun search(
        query: String, searchLanguage: String, provider: String, hdCovers: Boolean, reportUnavailable: Boolean,
        groupWorks: Boolean = true,
        coverage: (SearchCoverage) -> Unit = {}
    ): Flow<List<ComicEntry>> = channelFlow {
        val literal = query.trim().take(100)
        if (literal.length < 2) { coverage(SearchCoverage.COMPLETE); send(emptyList()); return@channelFlow }
        val key = searchCacheKey(literal, searchLanguage, provider, hdCovers) + if (groupWorks) "" else "|editions"
        val saved = synchronized(cache) { cache[key] }
        fun coverVariants(items: List<ComicEntry>) = items.map { AdditionalCatalogSources.coverVariant(it, hdCovers) }
        if (saved != null) {
            send(coverVariants(saved.items))
            if (saved.pendingSources.isEmpty() || System.nanoTime() - saved.savedAt < TimeUnit.SECONDS.toNanos(45)) {
                coverage(if (saved.pendingSources.isEmpty()) SearchCoverage.COMPLETE else SearchCoverage.PARTIAL)
                return@channelFlow
            }
        }
        val variants = CatalogSearchPolicy.searchTerms(literal, ModernCatalog.current.map { it.displayTitle }).take(3)
        val mutex = Mutex(); val providers = Semaphore(4)
        var pool = saved?.items.orEmpty()
        var emitted = pool
        val pending = saved?.pendingSources.orEmpty().toMutableSet()
        if (saved == null) {
            AdditionalCatalogSources.enabledSources(provider, searchLanguage).forEach { source ->
                val terms = if (source in setOf("apple-br", "google-pt")) variants.take(2) else variants
                pending.addAll(terms.map { source to it })
            }
        }
        val requested = pending.toSet()
        var sourceAnswered = false
        suspend fun accept(source: String, term: String, batch: List<ComicEntry>) {
            mutex.withLock {
                sourceAnswered = true
                pending.remove(source to term)
                if (batch.isEmpty()) return
                pool = CatalogSearchPolicy.unique(pool + batch.filter(PortugueseSearchPolicy::accepts).map(AdditionalCatalogSources::localize)).take(120)
                val ranked = CatalogSearchPolicy.ranked(pool, variants, searchLanguage, groupWorks)
                emitted = (if (groupWorks) CatalogWorkIdentity.preferred(ranked) else ranked).take(60)
                if (groupWorks) ModernCatalog.accept(emitted)
                send(coverVariants(emitted))
            }
        }
        supervisorScope {
            requested.groupBy({ it.first }, { it.second }).forEach { (source, sourceTerms) -> launch(Dispatchers.IO) {
                for (term in sourceTerms) providers.withPermit {
                    try { withTimeoutOrNull(5500L) { AdditionalCatalogSources.load(source, term, searchLanguage, page = 0) }?.let { accept(source, term, it) } }
                    catch (cancel: CancellationException) { throw cancel } catch (_: Exception) { }
                }
            } }
        }
        val status = when {
            pending.isEmpty() -> SearchCoverage.COMPLETE
            sourceAnswered || emitted.isNotEmpty() -> SearchCoverage.PARTIAL
            else -> SearchCoverage.UNAVAILABLE
        }
        coverage(status)
        if (reportUnavailable && emitted.isEmpty() && status != SearchCoverage.COMPLETE) {
            throw java.io.IOException("Catálogo indisponível")
        }
        if (emitted.isNotEmpty() || status == SearchCoverage.COMPLETE) synchronized(cache) {
            if (pending.isEmpty() || cache[key]?.pendingSources?.isEmpty() != true) {
                cache[key] = SearchSnapshot(emitted, pending.toSet(), System.nanoTime())
            }
        }
        if (emitted.isEmpty()) send(emptyList())
    }
    data class CatalogPage(val items: List<ComicEntry>, val hasMore: Boolean, val primaryAnswered: Boolean = true)
    suspend fun fetchCatalogPage(page: Int, favoriteUniverse: String): CatalogPage {
        val primary = try { ComicVineCatalog.catalog(page) }
        catch (cancel: CancellationException) { throw cancel } catch (_: Exception) { null }
        val extraTopic = when {
            favoriteUniverse.contains("Marvel", ignoreCase = true) -> "Spider-Man"
            favoriteUniverse.contains("Mangá", ignoreCase = true) -> "Manga"
            favoriteUniverse.contains("Image", ignoreCase = true) -> "Invincible"
            else -> "Batman"
        }
        val extra = if (page <= 2) {
            try { withTimeoutOrNull(3500L) { PortugueseBookSources.googlePortuguese(extraTopic, page = page).map(AdditionalCatalogSources::localize) }.orEmpty() }
            catch (cancel: CancellationException) { throw cancel } catch (_: Exception) { emptyList() }
        } else emptyList()
        val combined = CatalogWorkIdentity.preferred(CatalogSearchPolicy.unique(((primary?.items.orEmpty().map(AdditionalCatalogSources::localize)) + extra).filter(PortugueseSearchPolicy::accepts)))
        val hasMore = primary?.hasMore ?: true
        return CatalogPage(combined, hasMore, primaryAnswered = primary != null).also { ModernCatalog.accept(it.items) }
    }
    suspend fun runOnlineApiDiagnostics(): ApiDiagnosticsReport {
        val start = System.currentTimeMillis()
        val ok = try { ComicVineCatalog.catalog(0); true } catch (cancel: CancellationException) { throw cancel } catch (_: Exception) { false }
        val elapsed = System.currentTimeMillis() - start
        return ApiDiagnosticsReport(SimpleDateFormat("HH:mm", Locale.getDefault()).format(Date()), elapsed, listOf(ApiEndpointStatus("Catálogo", ok, elapsed)))
    }
}
