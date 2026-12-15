package cobresun.movieclub.app.dailygame.presentation

import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.outlined.HelpOutline
import androidx.compose.material.icons.filled.LocalFireDepartment
import androidx.compose.material.icons.outlined.CalendarMonth
import androidx.compose.material.icons.outlined.CloudOff
import androidx.compose.material.icons.outlined.EventBusy
import androidx.compose.material.icons.outlined.Flag
import androidx.compose.material.icons.outlined.History
import androidx.compose.material.icons.outlined.HourglassEmpty
import androidx.compose.material.icons.outlined.Lightbulb
import androidx.compose.material.icons.outlined.SportsEsports
import androidx.compose.material3.CenterAlignedTopAppBar
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import cobresun.movieclub.app.core.domain.AsyncResult
import cobresun.movieclub.app.core.platform.HapticFeedback
import cobresun.movieclub.app.core.presentation.AppMotion
import cobresun.movieclub.app.core.presentation.dismissKeyboardOnTapOrDrag
import cobresun.movieclub.app.core.presentation.components.ConfirmSheet
import cobresun.movieclub.app.core.presentation.components.EmptyState
import cobresun.movieclub.app.core.presentation.platform.rememberShareSheet
import cobresun.movieclub.app.dailygame.domain.DailyGameBoard
import cobresun.movieclub.app.dailygame.domain.DailyGameMode
import cobresun.movieclub.app.dailygame.domain.RankedGuess
import cobresun.movieclub.app.dailygame.domain.Temperature
import cobresun.movieclub.app.dailygame.domain.formatPuzzleDate
import cobresun.movieclub.app.dailygame.presentation.components.Arrival
import cobresun.movieclub.app.dailygame.presentation.components.ArchiveSheet
import cobresun.movieclub.app.dailygame.presentation.components.DailyGameSkeleton
import cobresun.movieclub.app.dailygame.presentation.components.GuessField
import cobresun.movieclub.app.core.presentation.rememberReducedMotion
import cobresun.movieclub.app.dailygame.presentation.components.GuessRow
import cobresun.movieclub.app.dailygame.presentation.components.HowToPlaySheet
import cobresun.movieclub.app.dailygame.presentation.components.ResultCard
import cobresun.movieclub.app.dailygame.presentation.components.StartClubCard
import cobresun.movieclub.app.dailygame.presentation.components.countSummary
import cobresun.movieclub.app.dailygame.presentation.components.streakLine
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.datetime.LocalDate
import org.koin.compose.koinInject
import org.koin.compose.viewmodel.koinViewModel
import org.koin.core.parameter.parametersOf

/**
 * Reelated, the daily guessing game (web `/reelated`, `/reelated/tv` and their
 * past days). Playable signed in or out: [signedIn] syncs the streak with the
 * account; signed out, a finisher is invited to start a club ([onStartClub]).
 * [onOpen] moves to another day (null: today's) or mode.
 */
@Composable
fun DailyGameScreenRoot(
    mode: DailyGameMode,
    date: LocalDate?,
    signedIn: Boolean,
    openArchive: Boolean,
    onBack: () -> Unit,
    onOpen: (mode: DailyGameMode, date: LocalDate?) -> Unit,
    onStartClub: () -> Unit,
    viewModel: DailyGameViewModel = koinViewModel { parametersOf(mode, date, signedIn) },
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val haptics = koinInject<HapticFeedback>()
    val share = rememberShareSheet()
    LaunchedEffect(viewModel) {
        viewModel.eventFlow.collect { event ->
            when (event) {
                is DailyGameEvent.Share -> share(event.text, mode.gameName)
                is DailyGameEvent.Entered -> when {
                    event.answer -> haptics.performSuccess()
                    event.temperature == Temperature.HOT -> haptics.performConfirm()
                    event.temperature == Temperature.WARM -> haptics.performTick()
                    else -> haptics.performLightPulse()
                }
                DailyGameEvent.Duplicate -> haptics.performWarning()
                DailyGameEvent.GaveUp -> haptics.performConfirm()
            }
        }
    }
    // Back in view: a sleeping device holds the clock back, so read it again.
    LifecycleResumeEffect(viewModel) {
        viewModel.onAction(DailyGameAction.Resumed)
        onPauseOrDispose {}
    }
    DailyGameScreen(
        state = state,
        openArchive = openArchive,
        onAction = viewModel::onAction,
        onBack = onBack,
        onOpen = onOpen,
        onStartClub = {
            viewModel.onAction(DailyGameAction.StartClub)
            onStartClub()
        },
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DailyGameScreen(
    state: DailyGameState,
    openArchive: Boolean,
    onAction: (DailyGameAction) -> Unit,
    onBack: () -> Unit,
    onOpen: (mode: DailyGameMode, date: LocalDate?) -> Unit,
    onStartClub: () -> Unit,
) {
    var showArchive by rememberSaveable { mutableStateOf(openArchive) }
    var showRules by rememberSaveable { mutableStateOf(false) }
    var confirmingGiveUp by rememberSaveable { mutableStateOf(false) }
    val mode = state.mode
    val board = state.board
    // The guess field goes once the game is over; so does its keyboard.
    val keyboard = LocalSoftwareKeyboardController.current
    LaunchedEffect(board?.finished) { if (board?.finished == true) keyboard?.hide() }

    Scaffold(
        topBar = {
            CenterAlignedTopAppBar(
                title = { ModeSwitch(mode, onSelect = { if (it != mode) onOpen(it, null) }) },
                navigationIcon = {
                    IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back") }
                },
                actions = {
                    IconButton(onClick = { showArchive = true }) {
                        Icon(Icons.Outlined.CalendarMonth, contentDescription = "Past puzzles")
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.background),
            )
        },
        containerColor = MaterialTheme.colorScheme.background,
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
    ) { padding ->
        val listState = rememberLazyListState()
        val scope = rememberCoroutineScope()
        val reduced = rememberReducedMotion()
        LazyColumn(
            state = listState,
            modifier = Modifier
                .fillMaxSize()
                .padding(top = padding.calculateTopPadding())
                .imePadding()
                .dismissKeyboardOnTapOrDrag(),
            contentPadding = PaddingValues(
                start = 16.dp,
                end = 16.dp,
                top = 8.dp,
                bottom = 24.dp + WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding(),
            ),
            verticalArrangement = Arrangement.spacedBy(16.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            val puzzle = state.puzzle
            when {
                puzzle is AsyncResult.Loading -> item("skeleton") { DailyGameSkeleton(mode.gameName, Modifier.widthIn(max = 600.dp)) }
                puzzle is AsyncResult.Error -> item("error") {
                    PuzzleError(state, onArchive = { showArchive = true }, onRetry = { onAction(DailyGameAction.Retry) })
                }
                board != null -> board(
                    state = state,
                    board = board,
                    onAction = onAction,
                    onRules = { showRules = true },
                    onGiveUp = { confirmingGiveUp = true },
                    onArchive = { showArchive = true },
                    onOpen = onOpen,
                    onStartClub = onStartClub,
                    onFieldActive = {
                        // Lift the guess field to the top so its matches clear the keyboard.
                        scope.launch {
                            delay(KEYBOARD_SETTLE_MILLIS)
                            val index = listState.layoutInfo.visibleItemsInfo.firstOrNull { it.key == "input" }?.index
                                ?: return@launch
                            if (reduced) listState.scrollToItem(index) else listState.animateScrollToItem(index)
                        }
                    },
                )
            }
        }
    }

    if (showArchive) {
        ArchiveSheet(
            mode = mode,
            archive = state.archive,
            playable = state.playableArchive,
            progress = state.progress,
            today = state.today,
            openDate = state.openDate,
            onPick = { date ->
                if (date != state.openDate) onOpen(mode, date.takeIf { it < state.today })
            },
            onRetry = { onAction(DailyGameAction.LoadArchive) },
            onDismiss = { showArchive = false },
        )
    }
    if (showRules && board != null) {
        HowToPlaySheet(mode, board.poolSize, onDismiss = { showRules = false })
    }
    if (confirmingGiveUp && board != null) {
        ConfirmSheet(
            title = "Give up?",
            message = if (board.fromArchive) "This ${mode.noun} will be revealed."
            else "Today's ${mode.noun} will be revealed, and your streak will start over.",
            confirmLabel = "Yes, reveal it",
            destructive = true,
            onConfirm = { onAction(DailyGameAction.GiveUp) },
            onDismiss = { confirmingGiveUp = false },
        )
    }
}

/** Movies or TV (web `DailyGameModes`). */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ModeSwitch(current: DailyGameMode, onSelect: (DailyGameMode) -> Unit) {
    val modes = DailyGameMode.entries
    SingleChoiceSegmentedButtonRow(Modifier.widthIn(max = 240.dp)) {
        modes.forEachIndexed { index, mode ->
            SegmentedButton(
                selected = mode == current,
                onClick = { onSelect(mode) },
                shape = SegmentedButtonDefaults.itemShape(index, modes.size),
                icon = {},
                label = { Text(mode.label, maxLines = 1) },
            )
        }
    }
}

@Composable
private fun PuzzleError(state: DailyGameState, onArchive: () -> Unit, onRetry: () -> Unit) {
    val mode = state.mode
    val past = state.date
    when {
        state.puzzleNotFound && past != null -> EmptyState(
            icon = Icons.Outlined.EventBusy,
            title = "There's no ${mode.gameName} for ${formatPuzzleDate(past)}",
            message = "Pick another day from the archive.",
            actionLabel = "Past puzzles",
            onAction = onArchive,
        )
        // Today's puzzle is missing only while the catalog is too small to play.
        state.puzzleNotFound -> EmptyState(
            icon = Icons.Outlined.HourglassEmpty,
            title = "${mode.gameName} is still warming up",
            message = "Today's ${mode.noun} list is still being put together. Check back in a little while.",
            actionLabel = "Try again",
            onAction = onRetry,
        )
        else -> EmptyState(
            icon = Icons.Outlined.CloudOff,
            title = "Couldn't load ${if (past != null) "this" else "today's"} ${mode.noun}",
            message = "Something went wrong fetching the puzzle. Give it another try in a moment.",
            actionLabel = "Try again",
            onAction = onRetry,
        )
    }
}

/** Long enough for the keyboard to finish rising, so the list knows its final height. */
private const val KEYBOARD_SETTLE_MILLIS = 300L

private fun LazyListScope.board(
    state: DailyGameState,
    board: DailyGameBoard,
    onAction: (DailyGameAction) -> Unit,
    onRules: () -> Unit,
    onGiveUp: () -> Unit,
    onArchive: () -> Unit,
    onOpen: (DailyGameMode, LocalDate?) -> Unit,
    onStartClub: () -> Unit,
    onFieldActive: () -> Unit,
) {
    val mode = state.mode
    val finishedNow = board.finished && !state.finishedOnArrival
    item("header") { Header(state, board, onRules, onGiveUp, onArchive, onOpen) }
    if (board.finished) {
        item("result") {
            ResultCard(
                board = board,
                stats = state.stats,
                missed = state.missed,
                finishedNow = finishedNow,
                onShare = { onAction(DailyGameAction.Share) },
                onCatchUp = { onOpen(mode, it.date) },
            )
        }
        if (!state.signedIn) item("club") { StartClubCard(mode, onStart = onStartClub) }
    } else {
        item("input") {
            Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                GuessField(
                    pool = board.puzzle.works,
                    noun = mode.noun,
                    canHint = board.canHint,
                    shake = state.shake,
                    onPick = { onAction(DailyGameAction.Guess(it)) },
                    onHint = { onAction(DailyGameAction.TakeHint) },
                    onActive = onFieldActive,
                )
                state.notice?.let {
                    Text(
                        it,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.secondary,
                        modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
                    )
                }
            }
        }
    }

    // The answer row already sits at the top of the ranked list once the game is
    // over, so the spotlight is only for guesses still in play.
    val spotlight = if (board.finished || board.guesses.size < 2) null else board.latestGuess
    if (spotlight != null) {
        item("latest-heading") { SectionHeading("Latest guess") }
        item("latest-${spotlight.work.id}") {
            val closest = !spotlight.hint && board.guessesByRank.firstOrNull()?.work?.id == spotlight.work.id
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                GuessRow(
                    guess = spotlight,
                    highlighted = true,
                    arrival = if (spotlight.work.id == state.freshId) Arrival.FEATURED else Arrival.NONE,
                    closestYet = closest,
                    nudge = nudgeFor(state, spotlight.work.id),
                )
                if (board.offerHint) HintOffer(onHint = { onAction(DailyGameAction.TakeHint) })
            }
        }
    }

    if (board.guesses.isNotEmpty()) {
        item("guesses-heading") {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                SectionHeading("Your guesses, closest first", Modifier.weight(1f))
                Text(countSummary(board), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
        items(board.guessesByRank, key = { "guess-${it.work.id}" }) { guess ->
            GuessRow(
                guess = guess,
                highlighted = guess.work.rank == 1,
                arrival = listArrival(state, guess, spotlight != null),
                nudge = nudgeFor(state, guess.work.id),
                modifier = Modifier.animateItem(
                    fadeInSpec = null,
                    placementSpec = tween(AppMotion.SLOW, easing = AppMotion.Emphasized),
                    fadeOutSpec = null,
                ),
            )
        }
    }
}

private fun nudgeFor(state: DailyGameState, id: String) = state.nudge?.takeIf { it.id == id }?.count ?: 0

// A fresh guess gets its full entrance once, wherever the eye is: the spotlight
// when there is one, otherwise its place in the ranked list.
private fun listArrival(state: DailyGameState, guess: RankedGuess, hasSpotlight: Boolean): Arrival = when {
    guess.work.id != state.freshId -> Arrival.NONE
    hasSpotlight -> Arrival.QUIET
    else -> Arrival.FEATURED
}

@Composable
private fun Header(
    state: DailyGameState,
    board: DailyGameBoard,
    onRules: () -> Unit,
    onGiveUp: () -> Unit,
    onArchive: () -> Unit,
    onOpen: (DailyGameMode, LocalDate?) -> Unit,
) {
    val mode = state.mode
    val secondary = MaterialTheme.colorScheme.secondary
    Column(
        Modifier.fillMaxWidth(),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Text(
            buildAnnotatedString {
                append("${mode.gameName} ")
                withStyle(SpanStyle(color = secondary)) { append("#${board.puzzle.puzzle}") }
            },
            style = MaterialTheme.typography.headlineMedium,
            fontWeight = FontWeight.Bold,
            textAlign = TextAlign.Center,
            modifier = Modifier.semantics { heading() },
        )
        val subject = if (board.fromArchive) "the mystery ${mode.noun} from ${formatPuzzleDate(board.puzzle.date)}"
        else "today's mystery ${mode.noun}"
        Text(
            "Guess $subject. Every guess is ranked by how close it is — #1 is the answer.",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
        )
        if (!board.fromArchive && !board.finished && state.stats.streak > 0) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Icon(Icons.Filled.LocalFireDepartment, contentDescription = null, tint = secondary, modifier = Modifier.size(18.dp))
                Text(streakLine(state.stats), style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold, color = secondary)
            }
        }
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            PillButton("How to play", Icons.AutoMirrored.Outlined.HelpOutline, onRules)
            if (!board.finished) PillButton("Give up", Icons.Outlined.Flag, onGiveUp)
        }
        Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            if (board.fromArchive) {
                TextButton(onClick = { onOpen(mode, null) }) {
                    Icon(Icons.Outlined.Lightbulb, contentDescription = null, modifier = Modifier.size(18.dp))
                    Text("Today's puzzle", modifier = Modifier.padding(start = 4.dp))
                }
            }
            TextButton(onClick = onArchive) {
                Icon(Icons.Outlined.History, contentDescription = null, modifier = Modifier.size(18.dp))
                Text("Past puzzles", modifier = Modifier.padding(start = 4.dp))
            }
        }
    }
}

@Composable
private fun PillButton(label: String, icon: androidx.compose.ui.graphics.vector.ImageVector, onClick: () -> Unit) {
    OutlinedButton(onClick = onClick, modifier = Modifier.heightIn(min = 44.dp)) {
        Icon(icon, contentDescription = null, tint = MaterialTheme.colorScheme.secondary, modifier = Modifier.size(20.dp))
        Text(label, modifier = Modifier.padding(start = 8.dp), fontWeight = FontWeight.SemiBold)
    }
}

@Composable
private fun SectionHeading(text: String, modifier: Modifier = Modifier) {
    Text(
        text.uppercase(),
        style = MaterialTheme.typography.labelMedium,
        fontWeight = FontWeight.SemiBold,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = modifier.fillMaxWidth().semantics { heading() },
    )
}

/** The spotlight's offer once the player is stuck on a cold run (web "Three cold in a row."). */
@Composable
private fun HintOffer(onHint: () -> Unit) {
    Surface(shape = RoundedCornerShape(10.dp), color = MaterialTheme.colorScheme.surfaceContainerLow) {
        Row(
            Modifier.fillMaxWidth().padding(start = 12.dp, end = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Icon(Icons.Outlined.Lightbulb, contentDescription = null, tint = MaterialTheme.colorScheme.secondary, modifier = Modifier.size(20.dp))
            Text("Three cold in a row.", style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
            TextButton(onClick = onHint) { Text("Get a hint", fontWeight = FontWeight.SemiBold) }
        }
    }
}

/** The game controller that opens Reelated from the app's header (web NavBar "Daily game"). */
@Composable
fun DailyGameButton(onClick: () -> Unit, modifier: Modifier = Modifier) {
    IconButton(onClick = onClick, modifier = modifier) {
        Icon(
            Icons.Outlined.SportsEsports,
            contentDescription = "Play today's daily game",
            tint = MaterialTheme.colorScheme.secondary,
        )
    }
}
