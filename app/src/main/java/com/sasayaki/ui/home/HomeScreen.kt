package com.sasayaki.ui.home

import androidx.annotation.StringRes
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.text.TextAutoSize
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AssistChip
import androidx.compose.material3.AssistChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearWavyProgressIndicator
import androidx.compose.material3.ListItemShapes
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialShapes
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SegmentedListItem
import androidx.compose.material3.SheetValue
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberBottomSheetState
import androidx.compose.material3.toShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.sasayaki.R
import com.sasayaki.data.db.entity.DictationStats
import com.sasayaki.data.db.entity.DictationSummary
import com.sasayaki.domain.model.DictationStatus
import com.sasayaki.domain.model.Profile
import com.sasayaki.domain.transcription.lastAsrTiming
import com.sasayaki.ui.common.BUBBLE_KEYS
import com.sasayaki.ui.common.SetupItem
import com.sasayaki.ui.common.copyText
import com.sasayaki.ui.common.dictationTime
import com.sasayaki.ui.common.displaySourceApp
import com.sasayaki.ui.common.formatCompactNumber
import com.sasayaki.ui.common.languageLabel
import com.sasayaki.ui.common.profileLabel
import com.sasayaki.ui.common.rememberPermissionItems
import com.sasayaki.ui.common.rememberRestrictedSettingsLikely
import com.sasayaki.ui.common.rememberVoiceInputEnabled
import com.sasayaki.ui.common.wordsPerMinute
import com.sasayaki.ui.components.EmptyState
import com.sasayaki.ui.components.SectionLabel
import com.sasayaki.ui.components.SegmentedGroup
import com.sasayaki.ui.components.SetupGroup
import com.sasayaki.ui.components.segmentedItemColors
import com.sasayaki.ui.theme.SasayakiIcons
import com.sasayaki.ui.theme.SasayakiTheme
import com.sasayaki.ui.theme.Spacing
import kotlinx.coroutines.launch

@Composable
fun HomeRoute(
    onOpenHistory: () -> Unit,
    onOpenDictation: (Long) -> Unit,
    onOpenProfiles: () -> Unit,
    onOpenProviders: () -> Unit,
    viewModel: HomeViewModel = hiltViewModel()
) {
    val context = LocalContext.current
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val providerItem = SetupItem(
        key = "provider",
        title = stringResource(R.string.home_setup_provider_title),
        description = stringResource(R.string.home_setup_provider_description),
        icon = SasayakiIcons.Dns,
        done = state.speechProviderConfigured,
        required = true,
        actionLabel = stringResource(R.string.action_add),
        onAction = onOpenProviders
    )
    val voiceInputEnabled = rememberVoiceInputEnabled()
    val steps = listOf(providerItem) + rememberPermissionItems(bubbleNeeded = !voiceInputEnabled || state.serviceRunning)
    val restricted = rememberRestrictedSettingsLikely()

    val snackbarHostState = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    val copiedMessage = stringResource(R.string.copied)

    HomeScreen(
        state = state,
        setupSteps = steps,
        voiceInputEnabled = voiceInputEnabled,
        restrictedSettingsLikely = restricted,
        snackbarHostState = snackbarHostState,
        onStartService = viewModel::startService,
        onStopService = viewModel::stopService,
        onSelectProfile = viewModel::activateProfile,
        onOpenProfiles = onOpenProfiles,
        onOpenHistory = onOpenHistory,
        onOpenDictation = onOpenDictation,
        onCopy = { dictation ->
            if (context.copyText(dictation.text)) {
                scope.launch { snackbarHostState.showSnackbar(copiedMessage) }
            }
        }
    )
}

@Composable
fun HomeScreen(
    state: HomeUiState,
    setupSteps: List<SetupItem>,
    voiceInputEnabled: Boolean,
    restrictedSettingsLikely: Boolean,
    snackbarHostState: SnackbarHostState,
    onStartService: () -> Unit,
    onStopService: () -> Unit,
    onSelectProfile: (Long) -> Unit,
    onOpenProfiles: () -> Unit,
    onOpenHistory: () -> Unit,
    onOpenDictation: (Long) -> Unit,
    onCopy: (DictationSummary) -> Unit
) {
    var showProfiles by rememberSaveable { mutableStateOf(false) }
    val ready = state.loaded && setupSteps.none { it.required && !it.done }
    val keyboardOnly = voiceInputEnabled && !state.serviceRunning
    // Someone using only the keyboard mic key is not nagged about permissions the bubble needs.
    val pendingSteps = setupSteps.filter { it.required && !it.done }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.surfaceContainer,
        snackbarHost = { SnackbarHost(snackbarHostState) }
    ) { padding ->
        LazyColumn(
            modifier = Modifier.padding(top = padding.calculateTopPadding()).clipToBounds(),
            contentPadding = PaddingValues(
                start = Spacing.screenHorizontal,
                end = Spacing.screenHorizontal,
                top = Spacing.s,
                bottom = padding.calculateBottomPadding() + Spacing.xl
            ),
            verticalArrangement = Arrangement.spacedBy(Spacing.xl)
        ) {
            item(key = "header") {
                HomeHeader(
                    activeProfile = state.activeProfile,
                    onOpenProfiles = { showProfiles = true }
                )
            }
            item(key = "hero") {
                StatusHero(
                    speech = state.speech,
                    loaded = state.loaded,
                    ready = ready,
                    running = state.serviceRunning,
                    keyboardOnly = keyboardOnly,
                    bubbleBlocker = setupSteps.firstOrNull { it.key in BUBBLE_KEYS && !it.done },
                    setupSteps = setupSteps,
                    onStart = onStartService,
                    onStop = onStopService
                )
            }
            if (state.loaded && pendingSteps.isNotEmpty()) {
                item(key = "setup") {
                    SetupGroup(
                        items = pendingSteps,
                        restrictedSettingsLikely = restrictedSettingsLikely,
                        title = stringResource(R.string.home_setup_title)
                    )
                }
            }
            if (state.lifetime.count > 0 || state.today.count > 0) {
                item(key = "today") {
                    TodaySection(today = state.today, lifetime = state.lifetime, speech = state.speech)
                }
            }
            item(key = "recent") {
                RecentSection(
                    recent = state.recent,
                    historyEnabled = state.historyEnabled,
                    onOpenHistory = onOpenHistory,
                    onOpenDictation = onOpenDictation,
                    onCopy = onCopy
                )
            }
        }
    }

    if (showProfiles) {
        ProfileSwitcherSheet(
            profiles = state.profiles,
            onSelect = { id ->
                onSelectProfile(id)
                showProfiles = false
            },
            onManage = {
                showProfiles = false
                onOpenProfiles()
            },
            onDismiss = { showProfiles = false }
        )
    }
}

@Composable
private fun HomeHeader(activeProfile: Profile?, onOpenProfiles: () -> Unit) {
    FlowRow(
        modifier = Modifier.fillMaxWidth(),
        itemVerticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(
            text = stringResource(R.string.home_wordmark),
            style = MaterialTheme.typography.headlineMedium,
            color = MaterialTheme.colorScheme.primary,
            autoSize = TextAutoSize.StepBased(minFontSize = 18.sp, maxFontSize = 28.sp),
            maxLines = 1,
            modifier = Modifier.padding(start = Spacing.xs, end = Spacing.s)
        )
        if (activeProfile != null) {
            AssistChip(
                onClick = onOpenProfiles,
                label = { Text(profileLabel(activeProfile.name), maxLines = 1, overflow = TextOverflow.Ellipsis) },
                leadingIcon = { Icon(SasayakiIcons.Tune, contentDescription = null, Modifier.size(AssistChipDefaults.IconSize)) },
                trailingIcon = {
                    Icon(
                        SasayakiIcons.ExpandMore,
                        contentDescription = stringResource(R.string.home_switch_profile),
                        Modifier.size(AssistChipDefaults.IconSize)
                    )
                },
                shape = MaterialTheme.shapes.extraLarge
            )
        }
    }
}

private enum class HeroMode { LOADING, SETUP, OFF, KEYBOARD, ON }

@Composable
private fun StatusHero(
    speech: SpeechInfo?,
    loaded: Boolean,
    ready: Boolean,
    running: Boolean,
    keyboardOnly: Boolean,
    bubbleBlocker: SetupItem?,
    setupSteps: List<SetupItem>,
    onStart: () -> Unit,
    onStop: () -> Unit
) {
    val mode = when {
        !loaded -> HeroMode.LOADING
        running -> HeroMode.ON
        !ready -> HeroMode.SETUP
        keyboardOnly -> HeroMode.KEYBOARD
        else -> HeroMode.OFF
    }
    val active = mode == HeroMode.ON || mode == HeroMode.KEYBOARD
    // The whole card toggles the bubble, so its text labels the switch for screen readers.
    val toggleModifier = if (mode == HeroMode.ON || mode == HeroMode.OFF || mode == HeroMode.KEYBOARD) {
        Modifier.toggleable(
            value = mode == HeroMode.ON,
            role = Role.Switch,
            // A keyboard-only setup may lack what the bubble needs, so that comes first.
            onValueChange = { if (!it) onStop() else bubbleBlocker?.onAction?.invoke() ?: onStart() }
        )
    } else {
        Modifier
    }
    val containerColor = if (active) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceBright
    val contentColor = if (active) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurface

    val fadeInSpec = MaterialTheme.motionScheme.defaultEffectsSpec<Float>()
    val fadeOutSpec = MaterialTheme.motionScheme.fastEffectsSpec<Float>()

    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .clip(MaterialTheme.shapes.extraLargeIncreased)
            .then(toggleModifier),
        shape = MaterialTheme.shapes.extraLargeIncreased,
        color = containerColor,
        contentColor = contentColor
    ) {
        AnimatedContent(
            targetState = mode,
            transitionSpec = { fadeIn(fadeInSpec) togetherWith fadeOut(fadeOutSpec) },
            label = "hero"
        ) { heroMode ->
            Column(
                modifier = Modifier.padding(horizontal = Spacing.l, vertical = Spacing.m),
                verticalArrangement = Arrangement.spacedBy(Spacing.s)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    if (heroMode == HeroMode.SETUP || heroMode == HeroMode.LOADING) {
                        BubbleOrb(active = false)
                    } else {
                        Text(
                            stringResource(R.string.bubble_label_home),
                            style = MaterialTheme.typography.titleMedium,
                            modifier = Modifier.weight(1f)
                        )
                    }
                    if (heroMode == HeroMode.ON || heroMode == HeroMode.OFF || heroMode == HeroMode.KEYBOARD) {
                        BubbleSwitch(checked = heroMode == HeroMode.ON)
                    }
                }
                when (heroMode) {
                    HeroMode.LOADING -> HeroText(R.string.home_wordmark, R.string.home_hero_loading_body)

                    HeroMode.ON, HeroMode.KEYBOARD, HeroMode.OFF -> SpeechPanel(speech)

                    HeroMode.SETUP -> {
                        val required = setupSteps.filter(SetupItem::required)
                        val done = required.count(SetupItem::done)
                        HeroText(R.string.home_hero_setup_title, R.string.home_hero_setup_body)
                        Column(verticalArrangement = Arrangement.spacedBy(Spacing.s)) {
                            LinearWavyProgressIndicator(
                                progress = { done / required.size.toFloat() },
                                modifier = Modifier.fillMaxWidth()
                            )
                            Text(
                                text = pluralStringResource(R.plurals.home_setup_progress, done, done, required.size),
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun HeroText(@StringRes title: Int, @StringRes body: Int) {
    Column(verticalArrangement = Arrangement.spacedBy(Spacing.xs)) {
        Text(stringResource(title), style = MaterialTheme.typography.headlineSmall)
        Text(stringResource(body), style = MaterialTheme.typography.bodyMedium, color = LocalContentColor.current.copy(alpha = 0.78f))
    }
}

@Composable
private fun BubbleSwitch(checked: Boolean) {
    Switch(
        checked = checked,
        onCheckedChange = null,
        thumbContent = {
            Icon(
                imageVector = if (checked) SasayakiIcons.Check else SasayakiIcons.Close,
                contentDescription = null,
                modifier = Modifier.size(SwitchDefaults.IconSize)
            )
        }
    )
}

@Composable
private fun BubbleOrb(active: Boolean) {
    val rotation = if (active) {
        val transition = rememberInfiniteTransition(label = "orb")
        transition.animateFloat(
            initialValue = 0f,
            targetValue = 360f,
            animationSpec = infiniteRepeatable(tween(24_000, easing = LinearEasing), RepeatMode.Restart),
            label = "orbRotation"
        ).value
    } else {
        0f
    }
    val shape = MaterialShapes.Cookie9Sided.toShape()
    Box(contentAlignment = Alignment.Center) {
        Box(
            modifier = Modifier
                .size(56.dp)
                .graphicsLayer { rotationZ = rotation }
                .clip(shape)
                .background(if (active) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceVariant)
        )
        Icon(
            imageVector = SasayakiIcons.Mic,
            contentDescription = null,
            tint = if (active) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

@Composable
private fun TodaySection(today: DictationStats, lifetime: DictationStats, speech: SpeechInfo?) {
    val locale = LocalConfiguration.current.locales[0]
    val timing by lastAsrTiming.collectAsStateWithLifecycle()
    val latency = timing?.takeIf { it.providerId == speech?.id && it.model == speech.model }
    Column {
        SectionLabel(stringResource(R.string.home_today))
        FlowRow(horizontalArrangement = Arrangement.spacedBy(Spacing.s), verticalArrangement = Arrangement.spacedBy(Spacing.s)) {
            // Allow six em for the longest label before wrapping tiles to the next row.
            val labelWidth = with(LocalDensity.current) { 10.sp.toDp() * 6 }
            val tile = Modifier.weight(1f).widthIn(min = labelWidth + Spacing.m * 2)
            StatTile(
                value = formatCompactNumber(today.wordCount, locale),
                label = pluralStringResource(R.plurals.stat_word_label, today.wordCount),
                modifier = tile
            )
            StatTile(
                value = latency?.let { stringResource(R.string.asr_seconds, it.ms / 1000.0) } ?: "—",
                label = stringResource(R.string.asr_latency),
                modifier = tile
            )
            StatTile(
                value = wordsPerMinute(today.wordCount, today.durationMs)?.toString() ?: "–",
                label = stringResource(R.string.home_stat_pace_label),
                modifier = tile
            )
        }
        if (lifetime.count > 0) {
            Text(
                text = pluralStringResource(
                    R.plurals.home_all_time_summary,
                    lifetime.wordCount,
                    formatCompactNumber(lifetime.wordCount, locale),
                    spokenDuration(lifetime.durationMs)
                ),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(start = Spacing.l, top = Spacing.s)
            )
        }
    }
}

@Composable
private fun spokenDuration(ms: Long): String {
    val seconds = (ms / 1000).coerceAtLeast(0)
    return when {
        seconds >= 3600 -> stringResource(R.string.stat_hm, seconds / 3600, seconds / 60 % 60)
        seconds >= 60 -> stringResource(R.string.stat_ms, seconds / 60, seconds % 60)
        else -> stringResource(R.string.stat_s, seconds)
    }
}

@Composable
private fun StatTile(value: String, label: String, modifier: Modifier = Modifier) {
    Surface(
        modifier = modifier,
        shape = MaterialTheme.shapes.large,
        color = MaterialTheme.colorScheme.surfaceBright
    ) {
        Column(modifier = Modifier.padding(horizontal = Spacing.m, vertical = Spacing.m)) {
            Text(
                text = value,
                autoSize = TextAutoSize.StepBased(minFontSize = 14.sp, maxFontSize = 24.sp),
                style = MaterialTheme.typography.headlineSmallEmphasized,
                color = MaterialTheme.colorScheme.primary,
                maxLines = 1
            )
            Text(
                text = label,
                autoSize = TextAutoSize.StepBased(minFontSize = 10.sp, maxFontSize = 12.sp),
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1
            )
        }
    }
}

@Composable
private fun RecentSection(
    recent: List<DictationSummary>,
    historyEnabled: Boolean,
    onOpenHistory: () -> Unit,
    onOpenDictation: (Long) -> Unit,
    onCopy: (DictationSummary) -> Unit
) {
    Column {
        FlowRow(
            modifier = Modifier.fillMaxWidth(),
            itemVerticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            SectionLabel(stringResource(R.string.home_recent), modifier = Modifier.padding(top = Spacing.s))
            if (recent.isNotEmpty()) {
                TextButton(onClick = onOpenHistory) { Text(stringResource(R.string.home_see_all)) }
            }
        }
        if (recent.isEmpty()) {
            Surface(shape = MaterialTheme.shapes.large, color = MaterialTheme.colorScheme.surfaceBright) {
                EmptyState(
                    icon = if (historyEnabled) SasayakiIcons.GraphicEq else SasayakiIcons.Lock,
                    title = stringResource(if (historyEnabled) R.string.home_recent_empty_title else R.string.home_history_off_title),
                    body = stringResource(if (historyEnabled) R.string.home_recent_empty_body else R.string.home_history_off_body)
                )
            }
        } else {
            SegmentedGroup(
                items = recent.map { dictation ->
                    { shapes -> RecentItem(dictation, shapes, { onOpenDictation(dictation.id) }, onCopy) }
                }
            )
        }
    }
}

@Composable
private fun RecentItem(dictation: DictationSummary, shapes: ListItemShapes, onOpen: () -> Unit, onCopy: (DictationSummary) -> Unit) {
    val failed = dictation.status == DictationStatus.FAILURE.name
    val time = dictationTime(dictation.timestamp)
    val meta = listOfNotNull(time, displaySourceApp(dictation.sourceApp, dictation.sourceAppPackage)).joinToString(" · ")

    SegmentedListItem(
        onClick = onOpen,
        shapes = shapes,
        colors = segmentedItemColors(),
        supportingContent = {
            Text(
                text = if (failed) stringResource(R.string.home_recent_failed_meta, meta) else meta,
                color = if (failed) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant
            )
        },
        trailingContent = if (failed || dictation.text.isBlank()) {
            null
        } else {
            {
                IconButton(onClick = { onCopy(dictation) }) {
                    Icon(SasayakiIcons.ContentCopy, contentDescription = stringResource(R.string.action_copy))
                }
            }
        }
    ) {
        Text(
            text = if (failed) dictation.errorMessage ?: stringResource(R.string.history_transcription_failed) else dictation.text,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
private fun ProfileSwitcherSheet(profiles: List<Profile>, onSelect: (Long) -> Unit, onManage: () -> Unit, onDismiss: () -> Unit) {
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberBottomSheetState(
            initialValue = SheetValue.Hidden,
            enabledValues = setOf(SheetValue.Hidden, SheetValue.Expanded)
        ),
        containerColor = MaterialTheme.colorScheme.surfaceContainer
    ) {
        Column(
            modifier = Modifier
                .verticalScroll(rememberScrollState())
                .padding(start = Spacing.l, end = Spacing.l, bottom = Spacing.xl),
            verticalArrangement = Arrangement.spacedBy(Spacing.m)
        ) {
            Text(
                stringResource(R.string.home_active_profile),
                style = MaterialTheme.typography.titleLarge,
                modifier = Modifier.padding(start = Spacing.s)
            )
            SegmentedGroup(
                items = profiles.map { profile ->
                    { shapes ->
                        SegmentedListItem(
                            selected = profile.isActive,
                            onClick = { onSelect(profile.id) },
                            shapes = shapes,
                            colors = segmentedItemColors(highlightSelection = true),
                            leadingContent = { RadioButton(selected = profile.isActive, onClick = null) },
                            supportingContent = { Text(profileSummary(profile), maxLines = 1, overflow = TextOverflow.Ellipsis) }
                        ) {
                            Text(profileLabel(profile.name))
                        }
                    }
                }
            )
            TextButton(onClick = onManage, modifier = Modifier.align(Alignment.End)) {
                Text(stringResource(R.string.home_manage_profiles))
            }
        }
    }
}

@Composable
private fun profileSummary(profile: Profile): String = listOfNotNull(
    profile.language?.let { languageLabel(it) } ?: stringResource(R.string.home_profile_any_language),
    stringResource(R.string.home_profile_cleanup).takeIf { profile.llmEnabled }
).joinToString(" · ")

@Preview
@Composable
private fun HomeScreenPreview() {
    SasayakiTheme {
        HomeScreen(
            state = HomeUiState(
                loaded = true,
                serviceRunning = true,
                speechProviderConfigured = true,
                profiles = listOf(Profile(id = 1, name = "Chat", isActive = true)),
                today = DictationStats(count = 12, wordCount = 640, durationMs = 240_000),
                lifetime = DictationStats(count = 340, wordCount = 18_200, durationMs = 7_800_000),
                recent = listOf(
                    DictationSummary(
                        id = 1,
                        text = "Let's meet at nine tomorrow at the usual place.",
                        wordCount = 9,
                        timestamp = 0,
                        sourceApp = "Signal",
                        sourceAppPackage = null,
                        durationMs = 4000,
                        status = "SUCCESS",
                        errorMessage = null,
                        profileId = 1,
                        audioPath = null
                    )
                )
            ),
            setupSteps = emptyList(),
            voiceInputEnabled = false,
            restrictedSettingsLikely = false,
            snackbarHostState = SnackbarHostState(),
            onStartService = {},
            onStopService = {},
            onSelectProfile = {},
            onOpenProfiles = {},
            onOpenHistory = {},
            onOpenDictation = {},
            onCopy = {}
        )
    }
}
