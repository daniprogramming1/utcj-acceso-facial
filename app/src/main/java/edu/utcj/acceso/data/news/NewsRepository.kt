package edu.utcj.acceso.data.news

import android.util.Log
import dagger.Binds
import dagger.Module
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import edu.utcj.acceso.brand.BrandConfig
import edu.utcj.acceso.data.local.NewsDao
import edu.utcj.acceso.data.local.NewsEntity
import edu.utcj.acceso.data.time.ServerClock
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL
import javax.inject.Inject
import javax.inject.Singleton

data class NewsPost(
    val id: Long,
    val title: String,
    val excerpt: String,
    val link: String,
    val imageUrl: String?,
    val publishedAtMs: Long
)

data class NewsCategory(val id: Long, val name: String)

data class NewsPage(
    val posts: List<NewsPost>,
    val hasMore: Boolean,
    /** Sin internet: son las noticias guardadas de la última vez. */
    val fromCache: Boolean
)

/** Fuente de «Noticias UTCJ». La UI no sabe de dónde vienen (hoy, WordPress del sitio oficial). */
interface NewsRepository {
    /** Página `page` (desde 1). Sin red, la página 1 regresa lo guardado; si no hay nada, lanza [IOException]. */
    suspend fun page(page: Int, categoryId: Long?): NewsPage

    /** Categorías con noticias, para los chips de filtro. Vacía si no hay red. */
    suspend fun categories(): List<NewsCategory>
}

@Singleton
class WordPressNewsRepository @Inject constructor(
    private val dao: NewsDao,
    private val clock: ServerClock
) : NewsRepository {

    companion object {
        private const val TAG = "NewsRepository"
        const val PAGE_SIZE = 10
        private const val TIMEOUT_MS = 10_000
        private const val MAX_CATEGORIES = 6
        /** «Sin categoría» y los pop-ups del sitio no sirven como filtro. */
        private val HIDDEN_CATEGORY_SLUGS = setOf("sin-categoria", "uncategorized", "pop-up-de-procesos")
    }

    override suspend fun page(page: Int, categoryId: Long?): NewsPage = withContext(Dispatchers.IO) {
        val url = buildString {
            append(BrandConfig.NEWS_API_BASE).append("/posts?_embed&per_page=").append(PAGE_SIZE).append("&page=").append(page)
            if (categoryId != null) append("&categories=").append(categoryId)
        }
        try {
            val response = get(url)
            if (response.code == HttpURLConnection.HTTP_BAD_REQUEST) {
                // WordPress responde 400 cuando se pide una página que ya no existe.
                return@withContext NewsPage(emptyList(), hasMore = false, fromCache = false)
            }
            if (response.code !in 200..299) throw IOException("HTTP ${response.code}")
            val posts = parsePosts(JSONArray(response.body))
            if (page == 1 && categoryId == null) dao.replaceAll(posts.map { it.toEntity() })
            val totalPages = response.totalPages ?: page
            NewsPage(posts.map { it.post }, hasMore = page < totalPages, fromCache = false)
        } catch (e: Exception) {
            if (e !is IOException) Log.w(TAG, "Respuesta de noticias inesperada", e)
            if (page != 1) throw IOException("No se pudo cargar la página $page", e)
            val cached = (if (categoryId == null) dao.all() else dao.byCategory(categoryId)).map { it.toPost() }
            if (cached.isEmpty()) throw IOException("Sin noticias guardadas", e)
            NewsPage(cached, hasMore = false, fromCache = true)
        }
    }

    override suspend fun categories(): List<NewsCategory> = withContext(Dispatchers.IO) {
        try {
            val response = get("${BrandConfig.NEWS_API_BASE}/categories?per_page=20&orderby=count&order=desc&hide_empty=true")
            if (response.code !in 200..299) return@withContext emptyList()
            val arr = JSONArray(response.body)
            (0 until arr.length()).map { arr.getJSONObject(it) }
                .filter { it.optString("slug") !in HIDDEN_CATEGORY_SLUGS && it.optInt("count") > 0 }
                .take(MAX_CATEGORIES)
                .map { NewsCategory(it.getLong("id"), NewsText.title(it.optString("name"))) }
        } catch (e: IOException) {
            emptyList()
        } catch (e: Exception) {
            Log.w(TAG, "Categorías con formato inesperado", e)
            emptyList()
        }
    }

    private class Parsed(val post: NewsPost, val categoryIds: List<Long>)

    private fun parsePosts(arr: JSONArray): List<Parsed> = (0 until arr.length()).mapNotNull { i ->
        val o = arr.getJSONObject(i)
        val link = o.optString("link").takeIf { it.startsWith("https://") } ?: return@mapNotNull null
        val cats = o.optJSONArray("categories")?.let { c -> (0 until c.length()).map { c.getLong(it) } }.orEmpty()
        Parsed(
            NewsPost(
                id = o.getLong("id"),
                title = NewsText.title(o.optJSONObject("title")?.optString("rendered").orEmpty()),
                excerpt = NewsText.excerpt(o.optJSONObject("excerpt")?.optString("rendered").orEmpty()),
                link = link,
                imageUrl = featuredImage(o),
                publishedAtMs = NewsText.parseGmt(o.optString("date_gmt")) ?: 0L
            ),
            cats
        )
    }

    /** `wp:featuredmedia`: preferimos el tamaño mediano (≈768 px) para no bajar la imagen completa. */
    private fun featuredImage(o: JSONObject): String? {
        val media = o.optJSONObject("_embedded")?.optJSONArray("wp:featuredmedia")?.optJSONObject(0) ?: return null
        val sizes = media.optJSONObject("media_details")?.optJSONObject("sizes")
        val candidates = listOf("medium_large", "large", "full").mapNotNull { sizes?.optJSONObject(it)?.optString("source_url") }
        return (candidates + media.optString("source_url")).firstOrNull { it.startsWith("https://") }
    }

    private fun Parsed.toEntity() = NewsEntity(
        id = post.id, title = post.title, excerpt = post.excerpt, link = post.link, imageUrl = post.imageUrl,
        publishedAtMs = post.publishedAtMs, categoryIds = categoryIds.joinToString(",", ",", ","),
        cachedAtMs = System.currentTimeMillis()
    )

    private fun NewsEntity.toPost() = NewsPost(id, title, excerpt, link, imageUrl, publishedAtMs)

    private class HttpResponse(val code: Int, val body: String, val totalPages: Int?)

    private fun get(url: String): HttpResponse {
        val conn = (URL(url).openConnection() as HttpURLConnection).apply {
            connectTimeout = TIMEOUT_MS
            readTimeout = TIMEOUT_MS
            setRequestProperty("Accept", "application/json")
            setRequestProperty("User-Agent", "AccesoUTCJ-Android")
        }
        try {
            val sentAt = System.currentTimeMillis()
            val code = conn.responseCode
            clock.record(conn.getHeaderFieldDate("Date", 0L), sentAt, System.currentTimeMillis())
            val stream = if (code in 200..299) conn.inputStream else conn.errorStream
            val body = stream?.bufferedReader()?.use { it.readText() }.orEmpty()
            return HttpResponse(code, body, conn.getHeaderField("X-WP-TotalPages")?.toIntOrNull())
        } finally {
            conn.disconnect()
        }
    }
}

@Module
@InstallIn(SingletonComponent::class)
abstract class NewsModule {
    @Binds abstract fun bindNewsRepository(impl: WordPressNewsRepository): NewsRepository
}
