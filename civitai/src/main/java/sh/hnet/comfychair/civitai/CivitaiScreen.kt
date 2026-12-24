package sh.hnet.comfychair.civitai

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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.staggeredgrid.LazyVerticalStaggeredGrid
import androidx.compose.foundation.lazy.staggeredgrid.StaggeredGridCells
import androidx.compose.foundation.lazy.staggeredgrid.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.res.vectorResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import kotlinx.coroutines.launch

/**
 * The Civitai tab's screen: Civitai's public image feed as a staggered grid — sorted, refreshed
 * and paged by [CivitaiImagesViewModel] under the tab's settings ([CivitaiSettings]), drawn from
 * [CivitaiImageCache]. A tap opens the image's generation data — its prompts, each one tap onto
 * the clipboard and, when the app wires [onSavePrompt], one tap into its prompt library — with
 * the way on to its page at civitai.com. The app knows only [CivitaiScreen] and [CivitaiTab];
 * everything else lives in this module (see README.md).
 *
 * [onSavePrompt] hands a prompt to the app's prompt library, which owns the save dialog and the
 * storage; without one, the prompts only copy.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CivitaiScreen(
    modifier: Modifier = Modifier,
    viewModel: CivitaiImagesViewModel = viewModel(),
    onSavePrompt: ((String) -> Unit)? = null,
) {
    val state by viewModel.state.collectAsState()
    val context = LocalContext.current
    var settingsOpen by remember { mutableStateOf(false) }
    var detailImage by remember { mutableStateOf<CivitaiImage?>(null) }
    val snackbarHostState = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()

    // The tab's settings decide the feed's key and NSFW filter: applied once at start, and again
    // whenever the settings dialog saves
    LaunchedEffect(Unit) {
        val settings = CivitaiSettings.load(context)
        viewModel.applySettings(settings.apiKey, settings.includeNsfw)
    }

    // The grid is two columns with 8 dp gaps and padding; cells ask the CDN for about this many pixels
    val cellWidthPx = with(LocalDensity.current) {
        (((LocalConfiguration.current.screenWidthDp - 24) / 2).dp).toPx()
    }.toInt().coerceIn(240, 720)

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(stringResource(R.string.civitai_title)) },
                actions = {
                    IconButton(onClick = { settingsOpen = true }) {
                        Icon(
                            ImageVector.vectorResource(R.drawable.ic_settings),
                            contentDescription = stringResource(R.string.civitai_settings),
                        )
                    }
                    IconButton(onClick = viewModel::refresh, enabled = !state.loading) {
                        Icon(
                            ImageVector.vectorResource(R.drawable.ic_refresh),
                            contentDescription = stringResource(R.string.civitai_refresh),
                        )
                    }
                },
            )
        },
        snackbarHost = { SnackbarHost(snackbarHostState) },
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
                else -> Feed(state, cellWidthPx, viewModel, onSelect = { detailImage = it })
            }
            if (settingsOpen) {
                CivitaiSettingsDialog(
                    onDismiss = { settingsOpen = false },
                    onApply = { apiKey, includeNsfw ->
                        CivitaiSettings.save(context, CivitaiSettings.Values(apiKey, includeNsfw))
                        viewModel.applySettings(apiKey, includeNsfw)
                    },
                )
            }
            val detail = detailImage
            if (detail != null) {
                ImageDetailDialog(
                    image = detail,
                    onOpenPage = { context.startActivity(Intent(Intent.ACTION_VIEW, detail.pageUri())) },
                    onCopied = { messageRes ->
                        scope.launch { snackbarHostState.showSnackbar(context.getString(messageRes)) }
                    },
                    onSavePrompt = onSavePrompt,
                    onDismiss = { detailImage = null },
                )
            }
        }
    }
}

/**
 * The tab's settings: an optional civitai.com API key, sent with each feed request as a Bearer
 * token, and the switch that widens the feed from its SFW default to Civitai's widest NSFW level.
 * Saving replaces the feed with the new settings' first page.
 */
@Composable
private fun CivitaiSettingsDialog(onDismiss: () -> Unit, onApply: (apiKey: String, includeNsfw: Boolean) -> Unit) {
    val context = LocalContext.current
    val saved = remember { CivitaiSettings.load(context) }
    var apiKey by remember { mutableStateOf(saved.apiKey) }
    var includeNsfw by remember { mutableStateOf(saved.includeNsfw) }
    var keyVisible by remember { mutableStateOf(false) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.civitai_settings_title)) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
                OutlinedTextField(
                    value = apiKey,
                    onValueChange = { apiKey = it },
                    label = { Text(stringResource(R.string.civitai_settings_api_key)) },
                    supportingText = { Text(stringResource(R.string.civitai_settings_api_key_hint)) },
                    singleLine = true,
                    visualTransformation = if (keyVisible) {
                        VisualTransformation.None
                    } else {
                        PasswordVisualTransformation()
                    },
                    trailingIcon = {
                        IconButton(onClick = { keyVisible = !keyVisible }) {
                            Icon(
                                ImageVector.vectorResource(
                                    if (keyVisible) R.drawable.ic_visibility_off else R.drawable.ic_visibility,
                                ),
                                contentDescription = stringResource(
                                    if (keyVisible) R.string.civitai_settings_hide_key
                                    else R.string.civitai_settings_show_key,
                                ),
                            )
                        }
                    },
                    modifier = Modifier.fillMaxWidth(),
                )
                Row(
                    Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(Modifier.weight(1f)) {
                        Text(stringResource(R.string.civitai_settings_nsfw))
                        Text(
                            stringResource(R.string.civitai_settings_nsfw_hint),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    Switch(checked = includeNsfw, onCheckedChange = { includeNsfw = it })
                }
            }
        },
        confirmButton = {
            TextButton(
                onClick = {
                    onApply(apiKey.trim(), includeNsfw)
                    onDismiss()
                },
            ) { Text(stringResource(R.string.civitai_settings_save)) }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(stringResource(R.string.civitai_settings_cancel)) }
        },
    )
}

@Composable
private fun Feed(
    state: CivitaiFeedState,
    cellWidthPx: Int,
    viewModel: CivitaiImagesViewModel,
    onSelect: (CivitaiImage) -> Unit,
) {
    LazyVerticalStaggeredGrid(
        columns = StaggeredGridCells.Fixed(2),
        verticalItemSpacing = 8.dp,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        contentPadding = PaddingValues(8.dp),
        modifier = Modifier.fillMaxSize(),
    ) {
        items(state.images, key = { it.id }) { image ->
            CivitaiImageCell(image, cellWidthPx) { onSelect(image) }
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

/**
 * What a tapped image carries: its generation data — the positive and the negative prompt, each
 * one tap onto the clipboard and, when [onSavePrompt] is wired, one tap into the app's prompt
 * library — and the way out to its page on civitai.com. The feed asks for the metadata with every
 * page ([CivitaiApi]), so images whose uploader shared it show their prompts here; the rest say so.
 */
@Composable
private fun ImageDetailDialog(
    image: CivitaiImage,
    onOpenPage: () -> Unit,
    onCopied: (messageRes: Int) -> Unit,
    onSavePrompt: ((String) -> Unit)?,
    onDismiss: () -> Unit,
) {
    val clipboard = LocalClipboardManager.current
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.civitai_detail_title)) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                val prompts = detailPrompts(image)
                if (prompts.isEmpty()) {
                    Text(
                        stringResource(R.string.civitai_detail_no_data),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                } else {
                    prompts.forEach { section ->
                        PromptBlock(
                            labelRes = section.labelRes,
                            prompt = section.text,
                            onCopy = {
                                clipboard.setText(AnnotatedString(section.text))
                                onCopied(section.copiedRes)
                            },
                            onSave = onSavePrompt?.let { save -> { save(section.text) } },
                        )
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onOpenPage) { Text(stringResource(R.string.civitai_detail_open)) }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(stringResource(R.string.civitai_detail_close)) }
        },
    )
}

/** One prompt of the detail dialog: its label, the text, and the message Copy confirms with. */
internal data class DetailPrompt(val labelRes: Int, val text: String, val copiedRes: Int)

/**
 * The prompts the detail dialog shows, positive first: the image's own, each as far as the
 * generation wrote one. Internal for the tests.
 */
internal fun detailPrompts(image: CivitaiImage): List<DetailPrompt> = buildList {
    image.prompt?.let { add(DetailPrompt(R.string.civitai_detail_positive, it, R.string.civitai_copied_positive)) }
    image.negativePrompt?.let { add(DetailPrompt(R.string.civitai_detail_negative, it, R.string.civitai_copied_negative)) }
}

/** One prompt of the detail dialog: its label, a Copy button and — when the app wired a prompt
 * library — a Save button, and the text itself, scrollable when a generation wrote a long one. */
@Composable
private fun PromptBlock(labelRes: Int, prompt: String, onCopy: () -> Unit, onSave: (() -> Unit)? = null) {
    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                stringResource(labelRes),
                style = MaterialTheme.typography.labelLarge,
                modifier = Modifier.weight(1f),
            )
            TextButton(onClick = onCopy) { Text(stringResource(R.string.civitai_detail_copy)) }
            onSave?.let { save ->
                TextButton(onClick = save) { Text(stringResource(R.string.civitai_detail_save)) }
            }
        }
        Text(
            prompt,
            style = MaterialTheme.typography.bodyMedium,
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(max = 160.dp)
                .verticalScroll(rememberScrollState()),
        )
    }
}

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