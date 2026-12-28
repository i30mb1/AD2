package n7.ad2.streams.internal.stream.compose

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandHorizontally
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkHorizontally
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.Icon
import androidx.compose.material.Text
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Check
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.StateFlow
import n7.ad2.core.ui.BackHandler
import n7.ad2.core.ui.compose.AppTheme
import n7.ad2.streams.api.StreamPip
import n7.ad2.streams.api.StreamPlayer
import n7.ad2.streams.api.VideoSize
import n7.ad2.streams.internal.LiveBadge
import n7.ad2.streams.internal.chat.ChatMessage
import n7.ad2.streams.internal.common.rememberNowMillis
import n7.ad2.streams.internal.common.uptimeText
import n7.ad2.streams.internal.common.viewersText
import n7.ad2.streams.internal.model.ChatLine
import n7.ad2.streams.internal.model.ChatMode
import n7.ad2.streams.internal.model.Quality
import n7.ad2.streams.internal.model.VOStream
import n7.ad2.streams.internal.model.qualities
import n7.ad2.streams.resources.*
import org.jetbrains.compose.resources.stringResource
import org.jetbrains.compose.resources.vectorResource

private const val CONTROLS_HIDE_MILLIS = 4_000L
private val panelColor = Color(0xEB141416)
private val segmentColor = Color(0xFF2F3136)
private val qualityPanelWidth = 280.dp
private const val PANEL_WIDTH_FRACTION = 0.32f
private val panelMinWidth = 260.dp
private val panelMaxWidth = 380.dp
private const val VIDEO_RATIO = 16f / 9f

/** The bar with everything in one line is not shorter. */
private val oneLineBarWidth = 520.dp

@Composable
internal fun StreamScreen(
    streamerName: String,
    uri: String,
    info: VOStream?,
    chat: Flow<ChatMessage>,
    chatLog: StateFlow<List<ChatLine>>,
    chatMode: ChatMode,
    newPlayer: () -> StreamPlayer,
    pip: StreamPip?,
    hasUprightLook: Boolean,
    onChatModeChanged: (ChatMode) -> Unit,
    onBackClicked: () -> Unit,
) {
    val player = rememberStreamPlayer(uri, newPlayer)
    val qualities = qualities(player.sizes, auto = stringResource(Res.string.streams_quality_auto))
    var selected by remember { mutableStateOf<VideoSize?>(null) }
    var areControlsVisible by remember { mutableStateOf(true) }
    var isQualityVisible by remember { mutableStateOf(false) }
    // every touch restarts the countdown, the controls stay while the quality list is open
    var touches by remember { mutableIntStateOf(0) }
    val isInPip = pip?.isOn == true

    LaunchedEffect(areControlsVisible, isQualityVisible, touches) {
        if (areControlsVisible && !isQualityVisible) {
            delay(CONTROLS_HIDE_MILLIS)
            areControlsVisible = false
        }
    }
    BackHandler(isQualityVisible) { isQualityVisible = false }

    val onVideoClicked: () -> Unit = {
        areControlsVisible = !areControlsVisible
        touches++
    }
    val bar = Bar(
        name = info?.displayName ?: streamerName,
        info = info,
        chatMode = chatMode,
        // "АВТО" stands out as a word, the sizes keep their "p": 720p60
        quality = qualities.find { it.size != null && it.size == selected }?.label ?: stringResource(Res.string.streams_quality_auto).uppercase(),
        pip = pip,
        onChatModeChanged = { mode ->
            onChatModeChanged(mode)
            touches++
        },
        onQualityClicked = { isQualityVisible = true },
    )
    val qualityPanel = @Composable {
        QualityPanel(
            isVisible = isQualityVisible,
            qualities = qualities,
            selected = selected,
            onDismiss = { isQualityVisible = false },
            onSelected = { quality ->
                selected = quality.size
                player.pick(quality.size)
                isQualityVisible = false
            },
        )
    }

    BoxWithConstraints(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black),
    ) {
        if (hasUprightLook && maxHeight > maxWidth) {
            UprightStream(player, chat, chatLog, bar, areControlsVisible, onVideoClicked, onBackClicked)
            qualityPanel()
            return@BoxWithConstraints
        }
        // the panel takes a third of the width beside the video, the video keeps its proportions in what is left
        val panelWidth = (maxWidth * PANEL_WIDTH_FRACTION).coerceIn(panelMinWidth, panelMaxWidth)
        val isBarShort = hasUprightLook && chatMode == ChatMode.PANEL && maxWidth - panelWidth < oneLineBarWidth
        val isPanelShown = chatMode == ChatMode.PANEL && !isInPip
        // made smaller by the panel, the video has no reason to go under the camera
        val videoEdge = if (isPanelShown) Modifier.windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Start)) else Modifier
        Row(Modifier.fillMaxSize()) {
            Video(player, isTicker = chatMode == ChatMode.TICKER && !isInPip, chat = chat, onClick = onVideoClicked, modifier = Modifier.weight(1f).fillMaxHeight().then(videoEdge)) {
                if (isInPip) return@Video
                Controls(areControlsVisible, Modifier.fillMaxSize()) {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .windowInsetsPadding(WindowInsets.safeDrawing),
                    ) {
                        BackButton(onBackClicked)
                        val place = Modifier
                            .align(Alignment.BottomCenter)
                            .padding(horizontal = 16.dp, vertical = 12.dp)
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(24.dp))
                            .background(panelColor)
                            // a touch on the bar must not hide the controls
                            .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) {}
                            .padding(horizontal = 12.dp, vertical = 6.dp)
                        if (isBarShort) TwoLineBar(bar, place) else OneLineBar(bar, place)
                    }
                }
                qualityPanel()
            }
            AnimatedVisibility(visible = isPanelShown, enter = expandHorizontally(), exit = shrinkHorizontally()) {
                ChatPanel(
                    log = chatLog,
                    edges = WindowInsetsSides.End + WindowInsetsSides.Vertical,
                    modifier = Modifier
                        .width(panelWidth)
                        .fillMaxHeight(),
                )
            }
        }
    }
}

/** The video at the top, everything else has its place under it. */
@Composable
private fun UprightStream(
    player: StreamPlayer,
    chat: Flow<ChatMessage>,
    chatLog: StateFlow<List<ChatLine>>,
    bar: Bar,
    areControlsVisible: Boolean,
    onVideoClicked: () -> Unit,
    onBackClicked: () -> Unit,
) = Column(
    modifier = Modifier
        .fillMaxSize()
        .windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Top + WindowInsetsSides.Horizontal)),
) {
    Video(player, isTicker = bar.chatMode == ChatMode.TICKER, chat = chat, onClick = onVideoClicked, modifier = Modifier.fillMaxWidth().aspectRatio(VIDEO_RATIO).clipToBounds()) {
        Controls(areControlsVisible) { BackButton(onBackClicked) }
    }
    TwoLineBar(bar, Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 8.dp))
    if (bar.chatMode == ChatMode.PANEL) {
        ChatPanel(
            log = chatLog,
            edges = WindowInsetsSides.Bottom,
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f),
        )
    }
}

/** The video, the chat that flies over it and [content] over them both. */
@Composable
private fun Video(player: StreamPlayer, isTicker: Boolean, chat: Flow<ChatMessage>, onClick: () -> Unit, modifier: Modifier, content: @Composable BoxScope.() -> Unit) = Box(
    modifier = modifier.clickable(interactionSource = remember { MutableInteractionSource() }, indication = null, onClick = onClick),
) {
    player.Video(Modifier.fillMaxSize())
    if (isTicker) {
        FlyingChat(
            messages = chat,
            modifier = Modifier
                .windowInsetsPadding(WindowInsets.safeDrawing)
                .padding(top = 8.dp),
        )
    }
    content()
}

@Composable
private fun Controls(isVisible: Boolean, modifier: Modifier = Modifier, content: @Composable () -> Unit) =
    AnimatedVisibility(isVisible, modifier, enter = fadeIn(), exit = fadeOut()) { content() }

@Composable
private fun BackButton(onClick: () -> Unit) = Icon(
    imageVector = Icons.AutoMirrored.Filled.ArrowBack,
    contentDescription = stringResource(Res.string.desc_back),
    tint = Color.White,
    modifier = Modifier
        .padding(8.dp)
        .size(40.dp)
        .clip(CircleShape)
        .background(panelColor)
        .clickable(role = Role.Button, onClick = onClick)
        .padding(8.dp),
)

/** What the bar of the controls shows. */
private class Bar(
    val name: String,
    val info: VOStream?,
    val chatMode: ChatMode,
    val quality: String,
    val pip: StreamPip?,
    val onChatModeChanged: (ChatMode) -> Unit,
    val onQualityClicked: () -> Unit,
)

@Composable
private fun OneLineBar(bar: Bar, modifier: Modifier) = Row(modifier, Arrangement.spacedBy(10.dp), Alignment.CenterVertically) {
    AboutStream(bar)
    Spacer(Modifier.weight(1f))
    ChatChoice(bar)
    VideoButtons(bar)
}

/** Where one line has no room for all of it. */
@Composable
private fun TwoLineBar(bar: Bar, modifier: Modifier) = Column(modifier, Arrangement.spacedBy(6.dp)) {
    Row(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) { AboutStream(bar) }
    // with a large text the buttons of the video take a line of their own
    FlowRow(Modifier.fillMaxWidth(), Arrangement.SpaceBetween, Arrangement.spacedBy(6.dp), Alignment.CenterVertically) {
        Row(Modifier.padding(end = 10.dp), Arrangement.spacedBy(10.dp), Alignment.CenterVertically) { ChatChoice(bar, Modifier.weight(1f, fill = false), titleLines = 1) }
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) { VideoButtons(bar) }
    }
}

@Composable
private fun RowScope.AboutStream(bar: Bar) {
    val now = rememberNowMillis()
    LiveBadge()
    Text(
        text = bar.name,
        style = AppTheme.style.H5,
        fontWeight = FontWeight.Bold,
        color = Color.White,
        maxLines = 1,
    )
    if (bar.info != null) {
        val details = listOf(viewersText(bar.info.viewers), uptimeText(bar.info.startedAtMillis, now)).filter { it.isNotEmpty() }
        Text(
            text = details.joinToString(" · "),
            style = AppTheme.style.body,
            color = AppTheme.color.textSecondaryColor,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f, fill = false),
        )
    }
}

@Composable
private fun ChatChoice(bar: Bar, titleModifier: Modifier = Modifier, titleLines: Int = Int.MAX_VALUE) {
    Text(text = stringResource(Res.string.streams_chat), style = AppTheme.style.body, color = AppTheme.color.textSecondaryColor, maxLines = titleLines, modifier = titleModifier)
    ChatModeSwitch(bar.chatMode, bar.onChatModeChanged)
}

@Composable
private fun VideoButtons(bar: Bar) {
    if (bar.pip != null) {
        Icon(
            imageVector = vectorResource(Res.drawable.pip),
            contentDescription = stringResource(Res.string.desc_picture_in_picture),
            tint = Color.White,
            modifier = Modifier
                .size(32.dp)
                .clip(CircleShape)
                .clickable(role = Role.Button, onClick = bar.pip.onClick)
                .padding(6.dp),
        )
    }
    Text(
        text = bar.quality,
        fontSize = 11.sp,
        fontWeight = FontWeight.Bold,
        color = Color.White,
        modifier = Modifier
            .clip(AppTheme.shape.small)
            .border(1.dp, Color.White.copy(alpha = 0.4f), AppTheme.shape.small)
            .clickable(role = Role.Button, onClick = bar.onQualityClicked)
            .padding(horizontal = 8.dp, vertical = 5.dp),
    )
}

@Composable
private fun ChatModeSwitch(selected: ChatMode, onSelected: (ChatMode) -> Unit) {
    Row(
        modifier = Modifier
            .clip(CircleShape)
            .background(segmentColor)
            .padding(2.dp),
        horizontalArrangement = Arrangement.spacedBy(2.dp),
    ) {
        ChatMode.entries.forEach { mode ->
            val label = when (mode) {
                ChatMode.TICKER -> Res.string.streams_chat_ticker
                ChatMode.PANEL -> Res.string.streams_chat_panel
                ChatMode.OFF -> Res.string.streams_chat_off
            }
            val isSelected = mode == selected
            Text(
                text = stringResource(label),
                fontSize = 11.sp,
                fontWeight = FontWeight.Medium,
                color = Color.White,
                modifier = Modifier
                    .clip(CircleShape)
                    .background(if (isSelected) AppTheme.color.primary else Color.Transparent)
                    .clickable(role = Role.Tab) { onSelected(mode) }
                    .padding(horizontal = 10.dp, vertical = 5.dp),
            )
        }
    }
}

@Composable
private fun QualityPanel(isVisible: Boolean, qualities: List<Quality>, selected: VideoSize?, onDismiss: () -> Unit, onSelected: (Quality) -> Unit) {
    AnimatedVisibility(visible = isVisible, enter = fadeIn(), exit = fadeOut()) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color.Black.copy(alpha = 0.45f))
                .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null, onClick = onDismiss),
        )
    }
    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.CenterEnd) {
        AnimatedVisibility(
            visible = isVisible,
            enter = slideInHorizontally { width -> width },
            exit = slideOutHorizontally { width -> width },
        ) {
            Column(
                modifier = Modifier
                    .width(qualityPanelWidth)
                    .fillMaxHeight()
                    .background(AppTheme.color.surface)
                    .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) {}
                    .windowInsetsPadding(WindowInsets.safeDrawing)
                    .verticalScroll(rememberScrollState())
                    .padding(vertical = 16.dp),
            ) {
                Text(
                    text = stringResource(Res.string.streams_quality).uppercase(),
                    style = AppTheme.style.body,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 0.8.sp,
                    color = AppTheme.color.textSecondaryColor,
                    modifier = Modifier.padding(start = 24.dp, end = 24.dp, bottom = 8.dp),
                )
                qualities.forEach { quality ->
                    val isSelected = quality.size == selected
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .clickable(role = Role.RadioButton) { onSelected(quality) }
                            .padding(horizontal = 24.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = quality.label,
                            fontSize = 15.sp,
                            fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal,
                            color = if (isSelected) AppTheme.color.textColor else AppTheme.color.textSecondaryColor,
                            modifier = Modifier.weight(1f),
                        )
                        if (isSelected) Icon(Icons.Default.Check, contentDescription = null, tint = AppTheme.color.primary)
                    }
                }
            }
        }
    }
}

@Composable
private fun rememberStreamPlayer(url: String, newPlayer: () -> StreamPlayer): StreamPlayer {
    val lifecycleOwner = rememberUpdatedState(LocalLifecycleOwner.current)
    val player = remember { newPlayer() }
    LaunchedEffect(url) { if (url.isNotBlank()) player.open(url) }
    DisposableEffect(Unit) {
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                // in picture in picture the page is paused but still on the screen, the video goes on until it is stopped
                Lifecycle.Event.ON_STOP -> player.pause()
                Lifecycle.Event.ON_START -> player.play()
                else -> Unit
            }
        }
        val lifecycle = lifecycleOwner.value.lifecycle
        lifecycle.addObserver(observer)
        onDispose {
            lifecycle.removeObserver(observer)
            player.release()
        }
    }
    return player
}
