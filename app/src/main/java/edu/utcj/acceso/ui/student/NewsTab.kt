package edu.utcj.acceso.ui.student

import android.content.ActivityNotFoundException
import android.content.Context
import android.net.Uri
import android.util.Log
import androidx.browser.customtabs.CustomTabColorSchemeParams
import androidx.browser.customtabs.CustomTabsIntent
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CloudOff
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.pulltorefresh.PullToRefreshContainer
import androidx.compose.material3.pulltorefresh.rememberPullToRefreshState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import coil.compose.AsyncImage
import coil.request.ImageRequest
import dagger.hilt.android.lifecycle.HiltViewModel
import edu.utcj.acceso.data.news.NewsCategory
import edu.utcj.acceso.data.news.NewsPost
import edu.utcj.acceso.data.news.NewsRepository
import edu.utcj.acceso.data.news.NewsText
import edu.utcj.acceso.ui.components.AlertBanner
import edu.utcj.acceso.ui.components.ErrorState
import edu.utcj.acceso.ui.components.InstitutionalHeaderArt
import edu.utcj.acceso.ui.components.LinkButton
import edu.utcj.acceso.ui.components.SkeletonBlock
import edu.utcj.acceso.ui.components.Tone
import edu.utcj.acceso.ui.components.screenHorizontalPadding
import edu.utcj.acceso.ui.theme.AppTheme
import edu.utcj.acceso.ui.theme.AppType
import edu.utcj.acceso.ui.theme.Spacing
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.io.IOException
import javax.inject.Inject

data class NewsUi(
    val posts: List<NewsPost> = emptyList(),
    val categories: List<NewsCategory> = emptyList(),
    val selectedCategory: Long? = null,
    /** Primera carga (sin nada que mostrar todavía): skeletons. */
    val loading: Boolean = true,
    val refreshing: Boolean = false,
    val loadingMore: Boolean = false,
    val endReached: Boolean = false,
    val fromCache: Boolean = false,
    /** No hay red ni noticias guardadas. */
    val error: String? = null,
    /** Falló la página siguiente; se puede reintentar al final de la lista. */
    val moreFailed: Boolean = false
)

@HiltViewModel
class NewsViewModel @Inject constructor(private val repo: NewsRepository) : ViewModel() {
    private val _ui = MutableStateFlow(NewsUi())
    val ui: StateFlow<NewsUi> = _ui.asStateFlow()

    private var nextPage = 1
    private var job: Job? = null

    init {
        viewModelScope.launch { _ui.update { it.copy(categories = repo.categories()) } }
        load(reset = true)
    }

    fun refresh() = load(reset = true, pull = true)

    fun selectCategory(id: Long?) {
        if (id == _ui.value.selectedCategory) return
        _ui.update { it.copy(selectedCategory = id, posts = emptyList(), loading = true) }
        load(reset = true)
    }

    fun loadMore() {
        val s = _ui.value
        if (s.loading || s.loadingMore || s.endReached || s.fromCache || s.refreshing) return
        load(reset = false)
    }

    private fun load(reset: Boolean, pull: Boolean = false) {
        if (reset) job?.cancel() else if (job?.isActive == true) return
        if (reset) nextPage = 1
        _ui.update { it.copy(refreshing = pull, loadingMore = !reset, moreFailed = false, error = null) }
        job = viewModelScope.launch {
            val category = _ui.value.selectedCategory
            try {
                val page = repo.page(nextPage, category)
                nextPage++
                _ui.update {
                    it.copy(
                        posts = if (reset) page.posts else (it.posts + page.posts).distinctBy { p -> p.id },
                        loading = false, refreshing = false, loadingMore = false,
                        endReached = !page.hasMore, fromCache = page.fromCache
                    )
                }
            } catch (e: IOException) {
                Log.i("NewsViewModel", "Sin noticias: ${e.message}")
                _ui.update {
                    if (reset) it.copy(
                        loading = false, refreshing = false,
                        error = if (it.posts.isEmpty()) "No hay internet y aún no tienes noticias guardadas." else null
                    )
                    else it.copy(loadingMore = false, moreFailed = true)
                }
            }
        }
    }
}

/** Abre la nota en Custom Tabs con la barra institucional; si no hay navegador, avisa en el log. */
fun openInCustomTab(context: Context, url: String, toolbarColor: Int) {
    val intent = CustomTabsIntent.Builder()
        .setDefaultColorSchemeParams(CustomTabColorSchemeParams.Builder().setToolbarColor(toolbarColor).build())
        .setShowTitle(true)
        .build()
    try {
        intent.launchUrl(context, Uri.parse(url))
    } catch (e: ActivityNotFoundException) {
        Log.w("NewsTab", "No hay navegador para abrir la nota", e)
    }
}

@Composable
fun NewsContent(
    ui: NewsUi,
    nowMs: Long,
    contentPadding: PaddingValues,
    onRefresh: () -> Unit,
    onLoadMore: () -> Unit,
    onCategory: (Long?) -> Unit,
    onOpen: (NewsPost) -> Unit
) {
    val pull = rememberPullToRefreshState()
    if (pull.isRefreshing) LaunchedEffect(Unit) { onRefresh() }
    LaunchedEffect(ui.refreshing) { if (!ui.refreshing) pull.endRefresh() }
    val list = rememberLazyListState()
    val nearEnd by remember { derivedStateOf { list.layoutInfo.visibleItemsInfo.lastOrNull()?.index?.let { it >= list.layoutInfo.totalItemsCount - 3 } ?: false } }
    LaunchedEffect(nearEnd, ui.posts.size) { if (nearEnd && ui.posts.isNotEmpty()) onLoadMore() }

    Box(Modifier.padding(contentPadding).fillMaxSize().nestedScroll(pull.nestedScrollConnection)) {
        LazyColumn(state = list, modifier = Modifier.fillMaxSize(), contentPadding = PaddingValues(bottom = Spacing.xl)) {
            item(key = "header") { NewsHeader() }
            if (ui.categories.isNotEmpty()) item(key = "chips") { CategoryChips(ui.categories, ui.selectedCategory, onCategory) }
            if (ui.fromCache) item(key = "cache") {
                AlertBanner(
                    title = "Mostrando noticias guardadas",
                    message = "Sin conexión. Desliza hacia abajo para actualizar cuando tengas señal.",
                    tone = Tone.Info,
                    icon = Icons.Rounded.CloudOff,
                    modifier = Modifier.padding(horizontal = screenHorizontalPadding(), vertical = Spacing.sm)
                )
            }
            when {
                ui.loading && ui.posts.isEmpty() -> items(4) { NewsSkeleton() }
                ui.error != null -> item(key = "error") {
                    ErrorState("Sin noticias por ahora", ui.error, onRetry = onRefresh)
                }
                ui.posts.isEmpty() -> item(key = "empty") {
                    ErrorState("Nada nuevo en esta categoría", "Prueba con «Todas» o vuelve más tarde.", retryText = "Ver todas", onRetry = { onCategory(null) })
                }
                else -> itemsIndexed(ui.posts, key = { _, p -> p.id }) { i, post ->
                    if (i == 0) FeaturedNewsCard(post, nowMs) { onOpen(post) } else NewsCard(post, nowMs) { onOpen(post) }
                }
            }
            if (ui.loadingMore) item(key = "more") { NewsSkeleton() }
            if (ui.moreFailed) item(key = "retry") {
                Box(Modifier.fillMaxWidth().padding(Spacing.lg), contentAlignment = Alignment.Center) {
                    LinkButton("No se pudieron cargar más. Reintentar", onClick = onLoadMore)
                }
            }
        }
        PullToRefreshContainer(state = pull, modifier = Modifier.align(Alignment.TopCenter))
    }
}

@Composable
private fun NewsHeader() {
    val ext = AppTheme.extended
    // Texto sobre azul liso (legible) y las formas institucionales a la derecha.
    Row(Modifier.fillMaxWidth().background(ext.topBar).statusBarsPadding().height(132.dp)) {
        Column(
            Modifier.weight(1f).align(Alignment.Bottom)
                .padding(start = screenHorizontalPadding(), end = Spacing.md, bottom = Spacing.lg)
        ) {
            Text(
                "Noticias UTCJ",
                style = MaterialTheme.typography.headlineMedium,
                color = ext.onTopBar,
                modifier = Modifier.semantics { heading() }
            )
            Text("Lo más reciente de tu universidad", style = MaterialTheme.typography.bodyMedium, color = ext.onTopBar.copy(alpha = 0.85f))
        }
        InstitutionalHeaderArt(Modifier.width(120.dp), height = 132.dp, onDark = true)
    }
}

@Composable
private fun CategoryChips(categories: List<NewsCategory>, selected: Long?, onCategory: (Long?) -> Unit) {
    val colors = FilterChipDefaults.filterChipColors(
        selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
        selectedLabelColor = MaterialTheme.colorScheme.onPrimaryContainer
    )
    Row(
        Modifier.fillMaxWidth().horizontalScroll(rememberScrollState())
            .padding(horizontal = screenHorizontalPadding(), vertical = Spacing.md),
        horizontalArrangement = Arrangement.spacedBy(Spacing.sm)
    ) {
        FilterChip(selected = selected == null, onClick = { onCategory(null) }, label = { Text("Todas") }, colors = colors)
        categories.forEach { c ->
            FilterChip(selected = selected == c.id, onClick = { onCategory(c.id) }, label = { Text(c.name) }, colors = colors)
        }
    }
}

/** Imagen de la nota; mientras carga (o si no hay), formas institucionales. */
@Composable
private fun NewsImage(url: String?, modifier: Modifier) {
    Box(modifier.background(AppTheme.extended.topBar)) {
        InstitutionalHeaderArt(Modifier.fillMaxSize(), height = 200.dp, onDark = true)
        if (url != null) {
            AsyncImage(
                model = ImageRequest.Builder(LocalContext.current).data(url).crossfade(true).build(),
                contentDescription = null,
                contentScale = ContentScale.Crop,
                alignment = Alignment.TopCenter,
                modifier = Modifier.fillMaxSize()
            )
        }
    }
}

@Composable
private fun NewsCardFrame(onClick: () -> Unit, content: @Composable () -> Unit) {
    Surface(
        shape = MaterialTheme.shapes.large,
        color = MaterialTheme.colorScheme.surface,
        border = androidx.compose.foundation.BorderStroke(1.dp, AppTheme.extended.cardBorder),
        modifier = Modifier.fillMaxWidth()
            .padding(horizontal = screenHorizontalPadding(), vertical = Spacing.sm)
            .clip(MaterialTheme.shapes.large)
            .clickable(role = Role.Button, onClickLabel = "Abrir la nota", onClick = onClick)
    ) { content() }
}

/** La más reciente va grande: rompe la cuadrícula y da un foco a la pantalla. */
@Composable
private fun FeaturedNewsCard(post: NewsPost, nowMs: Long, onClick: () -> Unit) {
    NewsCardFrame(onClick) {
        Column {
            NewsImage(post.imageUrl, Modifier.fillMaxWidth().aspectRatio(16f / 10f))
            Column(Modifier.padding(Spacing.lg)) {
                Text(NewsText.relativeDate(post.publishedAtMs, nowMs).uppercase(), style = AppType.eyebrow, color = MaterialTheme.colorScheme.primary)
                Spacer(Modifier.height(Spacing.xs))
                Text(post.title, style = MaterialTheme.typography.titleLarge, maxLines = 3, overflow = TextOverflow.Ellipsis)
                Spacer(Modifier.height(Spacing.xs))
                Text(post.excerpt, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 2, overflow = TextOverflow.Ellipsis)
            }
        }
    }
}

@Composable
private fun NewsCard(post: NewsPost, nowMs: Long, onClick: () -> Unit) {
    NewsCardFrame(onClick) {
        Row(Modifier.padding(Spacing.md), verticalAlignment = Alignment.Top) {
            NewsImage(post.imageUrl, Modifier.width(88.dp).aspectRatio(3f / 4f).clip(MaterialTheme.shapes.medium))
            Spacer(Modifier.width(Spacing.md))
            Column(Modifier.weight(1f)) {
                Text(post.title, style = MaterialTheme.typography.titleSmall, maxLines = 3, overflow = TextOverflow.Ellipsis)
                Spacer(Modifier.height(Spacing.xxs))
                Text(NewsText.relativeDate(post.publishedAtMs, nowMs), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
                Spacer(Modifier.height(Spacing.xxs))
                Text(post.excerpt, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 2, overflow = TextOverflow.Ellipsis)
            }
        }
    }
}

@Composable
private fun NewsSkeleton() {
    Row(Modifier.fillMaxWidth().padding(horizontal = screenHorizontalPadding(), vertical = Spacing.sm)) {
        SkeletonBlock(Modifier.size(88.dp, 117.dp), height = 117.dp, corner = 12.dp)
        Spacer(Modifier.width(Spacing.md))
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(Spacing.sm)) {
            SkeletonBlock(Modifier.fillMaxWidth(), height = 16.dp)
            SkeletonBlock(Modifier.fillMaxWidth(0.7f), height = 16.dp)
            SkeletonBlock(Modifier.fillMaxWidth(0.4f), height = 12.dp)
            SkeletonBlock(Modifier.fillMaxWidth(), height = 12.dp)
        }
    }
}

/** Color de la barra de Custom Tabs (el mismo de la barra superior de la app). */
@Composable
fun customTabToolbarColor(): Int = AppTheme.extended.topBar.toArgb()
