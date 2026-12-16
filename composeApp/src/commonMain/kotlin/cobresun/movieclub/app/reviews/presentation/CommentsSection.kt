package cobresun.movieclub.app.reviews.presentation

import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.Surface
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.semantics
import cobresun.movieclub.app.core.presentation.components.AnimatedImage
import cobresun.movieclub.app.reviews.domain.Giphy
import org.koin.compose.viewmodel.koinViewModel

import kotlinx.coroutines.withTimeoutOrNull
import kotlinx.coroutines.flow.collectLatest
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.WindowInsets
import kotlinx.coroutines.delay
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.VisibilityOff
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import cobresun.movieclub.app.core.domain.AsyncResult
import cobresun.movieclub.app.core.presentation.components.Avatar
import cobresun.movieclub.app.core.presentation.components.ConfirmSheet
import cobresun.movieclub.app.core.presentation.components.SectionLabel
import cobresun.movieclub.app.core.presentation.components.ShimmerBox
import cobresun.movieclub.app.core.presentation.formatShort
import cobresun.movieclub.app.reviews.domain.ReviewComment
import cobresun.movieclub.app.reviews.domain.relativeTime

private const val MAX_COMMENT = 2000

/**
 * The comment thread (web `CommentThread`). It loads in place; only comments
 * added afterwards rise in, and deleted ones fade out.
 */
@Composable
fun CommentsSection(
    comments: AsyncResult<List<ReviewComment>>,
    currentUserId: String?,
    isPosting: Boolean,
    onAdd: (content: String, spoiler: Boolean, gifId: String?) -> Unit,
    onEdit: (commentId: String, content: String, spoiler: Boolean, gifId: String?) -> Unit,
    onDelete: (commentId: String) -> Unit,
    onRetry: () -> Unit,
) {
    // Comments already seen (by author + text, so an optimistic copy swapping for
    // the server's doesn't animate twice). Null until the first load lands.
    val seen = remember { mutableSetOf<String>() }
    var loaded by remember { mutableStateOf(false) }
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        SectionLabel("Comments")
        when (comments) {
            is AsyncResult.Loading -> repeat(2) {
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    ShimmerBox(Modifier.size(28.dp), MaterialTheme.shapes.extraLarge)
                    ShimmerBox(Modifier.fillMaxWidth().padding(end = 40.dp).height(40.dp))
                }
            }

            is AsyncResult.Error -> Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    "Couldn't load comments.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.weight(1f),
                )
                TextButton(onClick = onRetry) { Text("Retry") }
            }

            is AsyncResult.Success -> {
                val firstLoad = !loaded
                SideEffect { loaded = true }
                if (comments.data.isEmpty()) {
                    Text(
                        "No comments yet. Be the first to share your thoughts!",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                comments.data.forEach { comment ->
                    key(comment.id) {
                        val signature = "${comment.userId}\u0000${comment.content}\u0000${comment.gifId}"
                        val entering = remember { !firstLoad && signature !in seen }
                        SideEffect { seen += signature }
                        CommentRow(
                            comment,
                            isMine = comment.userId == currentUserId,
                            onEdit = { text, spoiler, gifId -> onEdit(comment.id, text, spoiler, gifId) },
                            onDelete = { onDelete(comment.id) },
                            modifier = if (entering) Modifier.fadeUpOnEnter() else Modifier,
                        )
                    }
                }
            }
        }
        CommentComposer(
            isPosting = isPosting,
            onSubmit = onAdd,
        )
    }
}

/** Comments without the composer or edit controls (shared review page). */
@Composable
fun CommentsReadOnly(comments: List<ReviewComment>) {
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        comments.forEach { comment -> key(comment.id) { CommentRow(comment, isMine = false, onEdit = { _, _, _ -> }, onDelete = {}) } }
    }
}

@Composable
private fun CommentRow(
    comment: ReviewComment,
    isMine: Boolean,
    onEdit: (content: String, spoiler: Boolean, gifId: String?) -> Unit,
    onDelete: () -> Unit,
    modifier: Modifier = Modifier,
) {
    var revealed by remember(comment.id) { mutableStateOf(!comment.spoiler || isMine) }
    var editing by remember { mutableStateOf(false) }
    var confirmDelete by remember { mutableStateOf(false) }
    var leaving by remember { mutableStateOf(false) }
    val fade = remember { Animatable(1f) }
    LaunchedEffect(leaving) {
        if (leaving) {
            fade.animateTo(0f, tween(200))
            onDelete()
        }
    }

    Column(
        modifier
            .graphicsLayer { alpha = fade.value }
            .fillMaxWidth()
            .clip(MaterialTheme.shapes.medium)
            .background(MaterialTheme.colorScheme.surfaceContainerHigh)
            .padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Avatar(comment.userName, comment.userImageUrl, size = 28.dp)
            Row(Modifier.weight(1f), verticalAlignment = Alignment.CenterVertically) {
                Text(comment.userName, style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Medium)
                val time = comment.createdAt?.let(::relativeTime) ?: comment.createdDate?.formatShort()
                time?.let {
                    Text(" · $it", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                if (comment.spoiler) {
                    Text(" · Spoiler", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.tertiary)
                }
            }
            if (isMine && !editing) {
                IconButton(onClick = { editing = true }, modifier = Modifier.size(28.dp)) {
                    Icon(Icons.Outlined.Edit, contentDescription = "Edit comment", modifier = Modifier.size(16.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                IconButton(onClick = { confirmDelete = true }, modifier = Modifier.size(28.dp)) {
                    Icon(Icons.Outlined.DeleteOutline, contentDescription = "Delete comment", modifier = Modifier.size(16.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        }
        if (editing) {
            CommentEditor(
                initial = comment.content,
                initialSpoiler = comment.spoiler,
                initialGifId = comment.gifId,
                confirmLabel = "Save",
                onCancel = { editing = false },
                onSubmit = { text, spoiler, gifId ->
                    onEdit(text, spoiler, gifId)
                    editing = false
                },
            )
        } else {
            // One element for both states so the blur can ease away; hidden text is
            // kept from screen readers too, since they can't see the blur.
            val blur by animateFloatAsState(if (revealed) 0f else 10f, tween(300), label = "spoiler-blur")
            Column(
                Modifier
                    .clip(MaterialTheme.shapes.small)
                    .clickable(enabled = !revealed, onClickLabel = "Reveal spoiler") { revealed = true },
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                if (comment.content.isNotBlank()) {
                    // Full width, so "Spoiler, tap to reveal" fits over even a one-word comment.
                    Box(Modifier.fillMaxWidth()) {
                        Text(
                            comment.content,
                            style = MaterialTheme.typography.bodyMedium,
                            modifier = Modifier
                                .blur(blur.dp)
                                .then(if (revealed) Modifier else Modifier.clearAndSetSemantics { contentDescription = "Spoiler hidden" }),
                        )
                        if (!revealed) {
                            // Blur isn't available on older Android, so a scrim always covers the text.
                            Row(
                                Modifier
                                    .matchParentSize()
                                    .background(MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = 0.6f)),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.Center,
                            ) {
                                Icon(Icons.Outlined.VisibilityOff, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("Spoiler, tap to reveal", style = MaterialTheme.typography.labelMedium)
                            }
                        }
                    }
                }
                comment.gifId?.let { CommentGif(it, hidden = !revealed) }
            }
        }
    }

    if (confirmDelete) {
        ConfirmSheet(
            destructive = true,
            title = "Delete comment?",
            message = "Are you sure you want to delete this comment? This action cannot be undone.",
            confirmLabel = "Delete",
            onConfirm = { leaving = true },
            onDismiss = { confirmDelete = false },
        )
    }
}

@Composable
private fun CommentComposer(isPosting: Boolean, onSubmit: (String, Boolean, String?) -> Unit) {
    var resetKey by remember { mutableIntStateOf(0) }
    key(resetKey) {
        CommentEditor(
            initial = "",
            initialSpoiler = false,
            initialGifId = null,
            confirmLabel = null,
            isPosting = isPosting,
            onCancel = null,
            onSubmit = { text, spoiler, gifId ->
                onSubmit(text, spoiler, gifId)
                resetKey++
            },
        )
    }
}

@Composable
private fun CommentEditor(
    initial: String,
    initialSpoiler: Boolean,
    initialGifId: String?,
    confirmLabel: String?,
    onCancel: (() -> Unit)?,
    onSubmit: (String, Boolean, String?) -> Unit,
    isPosting: Boolean = false,
) {
    var text by remember { mutableStateOf(initial) }
    var spoiler by remember { mutableStateOf(initialSpoiler) }
    var gifId by remember { mutableStateOf(initialGifId) }
    var picking by remember { mutableStateOf(false) }
    val gifs = koinViewModel<GifPickerViewModel>()
    // A comment is text, a GIF, or both (web `hasTextOrGif`).
    val canSend = (text.isNotBlank() || gifId != null) && text.length <= MAX_COMMENT && !isPosting
    // Focusing only scrolls the field itself into view; bring the whole editor in so
    // Spoiler and Send aren't left under the keyboard.
    val bringIntoView = remember { BringIntoViewRequester() }
    var focused by remember { mutableStateOf(false) }
    val ime = WindowInsets.ime
    val density = LocalDensity.current
    LaunchedEffect(focused) {
        if (!focused) return@LaunchedEffect
        // The viewport shrinks while the keyboard animates in: scroll once it has
        // settled (no change for 120ms) rather than chasing it every 200ms.
        withTimeoutOrNull(2_000) {
            snapshotFlow { ime.getBottom(density) }.collectLatest {
                delay(120)
                bringIntoView.bringIntoView()
            }
        }
    }
    Column(Modifier.bringIntoViewRequester(bringIntoView)) {
        OutlinedTextField(
            value = text,
            onValueChange = { if (it.length <= MAX_COMMENT) text = it },
            placeholder = { Text("Write a comment…") },
            modifier = Modifier.fillMaxWidth().onFocusChanged { focused = it.isFocused },
            shape = MaterialTheme.shapes.small,
            minLines = if (confirmLabel == null) 1 else 3,
            maxLines = 6,
            // Long-form text: sentence capitals and autocorrect, which also turns on iOS spell check.
            keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences, autoCorrectEnabled = true),
            // Editing adds Cancel and Save to the row below, leaving no room for the count there.
            supportingText = if (confirmLabel != null) {
                { CharacterCount(text.length, Modifier.fillMaxWidth(), TextAlign.End) }
            } else {
                null
            },
        )
        gifId?.let { id ->
            Box(Modifier.padding(top = 8.dp)) {
                CommentGif(id, hidden = false)
                Surface(
                    onClick = { gifId = null },
                    shape = CircleShape,
                    color = MaterialTheme.colorScheme.inverseSurface.copy(alpha = 0.8f),
                    contentColor = MaterialTheme.colorScheme.inverseOnSurface,
                    modifier = Modifier.align(Alignment.TopEnd).padding(4.dp).size(32.dp),
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(Icons.Default.Close, contentDescription = "Remove GIF", modifier = Modifier.size(18.dp))
                    }
                }
            }
        }
        Row(verticalAlignment = Alignment.CenterVertically) {
            Checkbox(checked = spoiler, onCheckedChange = { spoiler = it })
            Text("Spoiler", style = MaterialTheme.typography.bodySmall)
            if (gifs.isAvailable) {
                Spacer(Modifier.width(8.dp))
                GifButton(active = picking) { picking = true }
            }
            Spacer(Modifier.width(12.dp))
            if (confirmLabel == null) {
                CharacterCount(text.length, Modifier.weight(1f))
            } else {
                Spacer(Modifier.weight(1f))
            }
            if (onCancel != null) TextButton(onClick = onCancel) { Text("Cancel") }
            if (confirmLabel != null) {
                FilledTonalButton(onClick = { onSubmit(text.trim(), spoiler, gifId) }, enabled = canSend) { Text(confirmLabel) }
            } else if (isPosting) {
                Box(Modifier.size(48.dp), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator(Modifier.size(20.dp), strokeWidth = 2.dp)
                }
            } else {
                IconButton(onClick = { onSubmit(text.trim(), spoiler, gifId) }, enabled = canSend) {
                    Icon(
                        Icons.AutoMirrored.Filled.Send,
                        contentDescription = "Send comment",
                        tint = if (canSend) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }
    }
    if (picking) {
        GifPickerSheet(
            viewModel = gifs,
            onSelect = { gifId = it },
            onDismiss = { picking = false },
        )
    }
}

@Composable
private fun CharacterCount(length: Int, modifier: Modifier = Modifier, textAlign: TextAlign? = null) {
    Text(
        "$length/$MAX_COMMENT",
        style = MaterialTheme.typography.labelSmall,
        color = if (length > MAX_COMMENT * 0.9) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant,
        maxLines = 1,
        textAlign = textAlign,
        modifier = modifier,
    )
}

/** Web's small bordered "GIF" toggle beside Spoiler, at a full touch target. */
@Composable
private fun GifButton(active: Boolean, onClick: () -> Unit) {
    val color = if (active) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
    Box(
        Modifier
            .size(48.dp)
            .clip(MaterialTheme.shapes.small)
            .clickable(role = Role.Button, onClickLabel = "Add a GIF", onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            "GIF",
            style = MaterialTheme.typography.labelSmall,
            fontWeight = FontWeight.Bold,
            color = color,
            modifier = Modifier
                .border(1.dp, color, MaterialTheme.shapes.extraSmall)
                .padding(horizontal = 6.dp, vertical = 1.dp)
                .semantics { contentDescription = "Add a GIF" },
        )
    }
}

/**
 * A comment's GIF (web `CommentGif`): GIPHY's 200px-tall rendition at a fixed height, so a
 * GIF that loads after the thread has scrolled doesn't push the newest comment away. A
 * hidden spoiler's GIF isn't loaded at all, since a blur still shows what it is.
 */
@Composable
internal fun CommentGif(gifId: String, hidden: Boolean) {
    if (hidden) {
        Row(
            Modifier
                .clip(MaterialTheme.shapes.small)
                .background(MaterialTheme.colorScheme.surfaceContainerHighest)
                .padding(horizontal = 8.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Icon(Icons.Outlined.VisibilityOff, contentDescription = null, modifier = Modifier.size(14.dp))
            Text("Hidden GIF", style = MaterialTheme.typography.labelSmall)
        }
        return
    }
    AnimatedImage(
        url = Giphy.imageUrl(gifId, Giphy.Rendition.FIXED_HEIGHT),
        contentDescription = "GIF",
        contentScale = ContentScale.Fit,
        modifier = Modifier
            .height(160.dp)
            .widthIn(min = 96.dp)
            .clip(MaterialTheme.shapes.small)
            .background(MaterialTheme.colorScheme.surfaceContainerHighest),
    )
}
