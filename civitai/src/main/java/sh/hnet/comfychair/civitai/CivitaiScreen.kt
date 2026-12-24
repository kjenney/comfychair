package sh.hnet.comfychair.civitai

import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.Image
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
import androidx.compose.foundation.lazy.staggeredgrid.LazyVerticalStaggeredGrid
import androidx.compose.foundation.lazy.staggeredgrid.StaggeredGridCells
import androidx.compose.foundation.lazy.staggeredgrid.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.res.vectorResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel

/**
 * The Civitai tab's screen: Civitai's public image feed as a staggered grid — sorted, refreshed
 * and paged by [CivitaiImagesViewModel], drawn from [CivitaiImageCache], and opened on civitai.com
 * on tap. The app knows only [CivitaiScreen] and [CivitaiTab]; everything else lives in this
 * module (see README.md).
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CivitaiScreen(modifier: Modifier = Modifier, viewModel: CivitaiImagesViewModel = viewModel()) {
    val state by viewModel.state.collectAsState()
    val context = LocalContext.current

    // The grid is two columns with 8 dp gaps and padding; cells ask the CDN for about this many pixels
    val cellWidthPx = with(LocalDensity.current) {
        (((LocalConfiguration.current.screenWidthDp - 24) / 2).dp).toPx()
    }.toInt().coerceIn(240, 720)

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(stringResource(R.string.civitai_title)) },
                actions = {
                    IconButton(onClick = viewModel::refresh, enabled = !state.loading) {
                        Icon(
                            ImageVector.vectorResource(R.drawable.ic_refresh),
                            contentDescription = stringResource(R.string.civitai_refresh),
                        )
                    }
                },
            )
        },
        modifier = modifier,
    ) { padding ->
        Column(
            Modifier
                .fillMaxSize()
                .padding(padding),
        ) {
            SortRow(state.sort, viewModel::setSort)
            if (state.loading && state.images.isNotEmpty() && !state.loadingMore) {
                LinearProgressIndicator(Modifier.fillMaxWidth())
            }
            val error = state.error
            when {
                state.images.isEmpty() && state.loading ->
                    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        CircularProgressIndicator()
                    }
                state.images.isEmpty() && error != null -> EmptyFeed(error, viewModel::retry)
                else -> Feed(state, cellWidthPx, context, viewModel)
            }
        }
    }
}

@Composable
private fun Feed(state: CivitaiFeedState, cellWidthPx: Int, context: Context, viewModel: CivitaiImagesViewModel) {
    LazyVerticalStaggeredGrid(
        columns = StaggeredGridCells.Fixed(2),
        verticalItemSpacing = 8.dp,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        contentPadding = PaddingValues(8.dp),
        modifier = Modifier.fillMaxSize(),
    ) {
        items(state.images, key = { it.id }) { image ->
            CivitaiImageCell(image, cellWidthPx) {
                context.startActivity(Intent(Intent.ACTION_VIEW, image.pageUri()))
            }
        }
        item(key = "footer") {
            // Composed as the grid nears its end, so the next page starts before the end is reached
            LaunchedEffect(state.images.size) { viewModel.loadMore() }
            Footer(state, viewModel::retry)
        }
    }
}

/** The image's place on civitai.com: its post when it has one, the image itself otherwise. */
private fun CivitaiImage.pageUri(): Uri =
    if (postId != 0L) Uri.parse("https://civitai.com/posts/$postId") else Uri.parse(url)

@Composable
private fun CivitaiImageCell(image: CivitaiImage, widthPx: Int, onClick: () -> Unit) {
    var bitmap by remember(image.id, widthPx) { mutableStateOf(CivitaiImageCache.peek(image.url, widthPx)) }
    LaunchedEffect(image.id, widthPx) {
        // The feed's videos have no frame to show; the badge below marks them
        if (image.isImage && bitmap == null) bitmap = CivitaiImageCache.load(image.url, widthPx)
    }
    val aspectRatio = if (image.width > 0 && image.height > 0) image.width.toFloat() / image.height else 1f
    Box(
        Modifier
            .aspectRatio(aspectRatio)
            .clip(RoundedCornerShape(12.dp))
            .background(MaterialTheme.colorScheme.surfaceVariant)
            .clickable(onClick = onClick),
    ) {
        val loaded = bitmap
        if (loaded != null) {
            Image(
                bitmap = loaded,
                contentDescription = stringResource(R.string.civitai_image_description),
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize(),
            )
        } else if (image.isImage) {
            CircularProgressIndicator(
                Modifier
                    .size(20.dp)
                    .align(Alignment.Center),
                strokeWidth = 2.dp,
            )
        }
        if (!image.isImage) {
            Icon(
                ImageVector.vectorResource(R.drawable.ic_play_arrow),
                contentDescription = stringResource(R.string.civitai_video_badge),
                tint = Color.White,
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .padding(6.dp)
                    .size(18.dp),
            )
        }
    }
}

@Composable
private fun SortRow(selected: CivitaiSort, onSelect: (CivitaiSort) -> Unit) {
    Row(
        Modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState())
            .padding(horizontal = 12.dp, vertical = 4.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        CivitaiSort.entries.forEach { sort ->
            FilterChip(
                selected = sort == selected,
                onClick = { onSelect(sort) },
                label = { Text(stringResource(sort.labelRes)) },
            )
        }
    }
}

private val CivitaiSort.labelRes: Int
    get() = when (this) {
        CivitaiSort.HOT -> R.string.civitai_sort_hot
        CivitaiSort.MOST_REACTIONS -> R.string.civitai_sort_reactions
        CivitaiSort.MOST_COLLECTED -> R.string.civitai_sort_collected
        CivitaiSort.NEWEST -> R.string.civitai_sort_newest
        CivitaiSort.MOST_COMMENTS -> R.string.civitai_sort_comments
        CivitaiSort.OLDEST -> R.string.civitai_sort_oldest
    }

@Composable
private fun Footer(state: CivitaiFeedState, onRetry: () -> Unit) {
    Box(
        Modifier
            .fillMaxWidth()
            .padding(16.dp),
        contentAlignment = Alignment.Center,
    ) {
        val error = state.error
        when {
            state.loadingMore -> CircularProgressIndicator(Modifier.size(24.dp), strokeWidth = 2.dp)
            error != null -> Row(
                horizontalArrangement = Arrangement.spacedBy(4.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    stringResource(error.labelRes),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                TextButton(onClick = onRetry) { Text(stringResource(R.string.civitai_retry)) }
            }
        }
    }
}

@Composable
private fun EmptyFeed(error: CivitaiFeedError, onRetry: () -> Unit) {
    Column(
        Modifier
            .fillMaxSize()
            .padding(horizontal = 32.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Text(
            stringResource(error.labelRes),
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
        )
        Spacer(Modifier.height(12.dp))
        Button(onClick = onRetry) { Text(stringResource(R.string.civitai_retry)) }
    }
}

private val CivitaiFeedError.labelRes: Int
    get() = when (this) {
        CivitaiFeedError.NETWORK -> R.string.civitai_error_network
        CivitaiFeedError.UNEXPECTED -> R.string.civitai_error_unexpected
    }