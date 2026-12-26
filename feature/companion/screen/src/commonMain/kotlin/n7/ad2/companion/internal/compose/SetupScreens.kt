package n7.ad2.companion.internal.compose

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.DpOffset
import androidx.compose.ui.unit.dp
import n7.ad2.companion.engine.Catalog
import n7.ad2.companion.internal.CompanionActions
import n7.ad2.companion.internal.CompanionState
import n7.ad2.companion.resources.*
import n7.ad2.core.ui.BackHandler
import org.jetbrains.compose.resources.DrawableResource
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.stringResource

@Composable
internal fun IntroScreen(actions: CompanionActions, catalog: Catalog) {
    var isDemoOpen by rememberSaveable { mutableStateOf(false) }
    BackHandler(enabled = isDemoOpen) { isDemoOpen = false }
    if (isDemoOpen) {
        DemoScreen(catalog, onBack = { isDemoOpen = false }, onConnect = actions::onConnect)
        return
    }
    val window = windowSize
    val isWide = window.width >= 600.dp
    val light = if (isWide) introLight.copy(face = DpOffset(window.width / 4, window.height / 2), sparks = 0.dp) else introLight
    Box(Modifier.fillMaxSize().glow(Mood.EMBER, light)) {
        val words = @Composable {
            Column(Modifier.padding(horizontal = 24.dp)) {
                Heading(stringResource(Res.string.companion_intro_title), 36)
                Body(stringResource(Res.string.companion_intro_text), 18, Modifier.padding(top = 12.dp, bottom = 36.dp), Palette.dim)
                WideButton(stringResource(Res.string.companion_connect), actions::onConnect)
                WideButton(stringResource(Res.string.companion_intro_demo), { isDemoOpen = true }, Modifier.padding(top = 12.dp), isMain = false)
            }
        }
        if (isWide) {
            Row(Modifier.fillMaxSize(), verticalAlignment = Alignment.CenterVertically) {
                // not windowInsetsPadding: the phone in the picture has bars of its own
                IntroPicture(catalog, Modifier.weight(1f).fillMaxHeight().padding(screenInsets.only(WindowInsetsSides.Vertical).asPaddingValues()))
                Column(Modifier.weight(1f).verticalScroll(rememberScrollState()).windowInsetsPadding(screenInsets.only(WindowInsetsSides.Vertical + WindowInsetsSides.End)).widthIn(max = pageWidth)) { words() }
            }
        } else {
            Column(Modifier.fillMaxSize(), Arrangement.Bottom) {
                IntroPicture(catalog, Modifier.weight(1f).fillMaxWidth().padding(WindowInsets.safeDrawing.only(WindowInsetsSides.Top).asPaddingValues()))
                Column(Modifier.heightIn(max = window.height * WORDS_SHARE).verticalScroll(rememberScrollState()).windowInsetsPadding(screenInsets)) { words() }
            }
        }
        BackButton(actions::onBack, Modifier.windowInsetsPadding(screenInsets).padding(horizontal = 16.dp))
    }
}

private val introLight = Placement(face = DpOffset(204.dp, 280.dp), width = 0.dp, fade = 0.dp..420.dp, left = 0.dp..0.dp)

@Composable
private fun DemoScreen(catalog: Catalog, onBack: () -> Unit, onConnect: () -> Unit) {
    val match = remember(catalog) { demoMatch(catalog) }
    LiveContent(match, legionFigure(), actions = null) {
        // a bigger title would touch the hero of a phone that lies
        PageHeader(stringResource(Res.string.companion_demo), onBack, size = 22) {
            Box(
                Modifier.tap(CircleShape, onClick = onConnect).background(Palette.ink, CircleShape).heightIn(min = 48.dp).padding(horizontal = 20.dp),
                Alignment.Center,
            ) { Body(stringResource(Res.string.companion_connect), 16, color = Palette.onInk, weight = FontWeight.SemiBold) }
        }
    }
}

@Composable
internal fun AllowScreen(isBlocked: Boolean, actions: CompanionActions) = Message(
    color = Palette.blue,
    light = Color(0xFF1E3347),
    title = stringResource(Res.string.companion_allow_title),
    text = stringResource(Res.string.companion_allow_text),
    button = stringResource(if (isBlocked) Res.string.companion_allow_settings else Res.string.companion_allow_button),
    onButton = actions::onAllow,
    onBack = actions::onBack,
)

@Composable
internal fun NoNetworkScreen(actions: CompanionActions) {
    // the network may come back in the middle of a match
    KeepScreenOn(!rememberIsIdle(remember { Touches() }, SLEEP_AFTER))
    Message(
        color = Palette.red,
        light = Color(0xFF4A1F1A),
        title = stringResource(Res.string.companion_network_title),
        text = stringResource(Res.string.companion_network_text),
        button = if (actions.hasNetworkSettings) stringResource(Res.string.companion_network_button) else null,
        onButton = actions::onOpenNetworkSettings,
        onBack = actions::onBack,
    )
}

@Composable
internal fun LostScreen(actions: CompanionActions) {
    // the match may come back
    KeepScreenOn(!rememberIsIdle(remember { Touches() }, SLEEP_AFTER))
    Message(
        color = Palette.dim,
        light = Color(0xFF33291F),
        title = stringResource(Res.string.companion_lost_title),
        text = stringResource(Res.string.companion_lost_text),
        button = stringResource(Res.string.companion_connect_again),
        onButton = actions::onConnect,
        onBack = actions::onBack,
        isMain = false,
    )
}

/** One thought about the connection and one button, if there is one. */
@Composable
private fun Message(
    color: Color,
    light: Color,
    title: String,
    text: String,
    button: String?,
    onButton: () -> Unit,
    onBack: () -> Unit,
    isMain: Boolean = true,
) {
    Page(header = { BackButton(onBack) }, light) { bottom ->
        Column(
            modifier = Modifier.weight(1f).fillMaxWidth().verticalScroll(rememberScrollState()).padding(start = 24.dp, end = 24.dp, bottom = 40.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp, Alignment.CenterVertically),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Box(
                Modifier.size(104.dp)
                    .background(Brush.verticalGradient(listOf(color.copy(alpha = .2f), color.copy(alpha = .05f))), CircleShape)
                    .border(1.dp, color.copy(alpha = .25f), CircleShape),
                Alignment.Center,
            ) { Glyph(Res.drawable.companion_ic_wifi, 48.dp, color = color) }
            Heading(title, 36, Modifier.padding(top = 12.dp), TextAlign.Center)
            Body(text, 18, color = Palette.dim, align = TextAlign.Center)
        }
        if (button != null) WideButton(button, onButton, Modifier.padding(start = 24.dp, end = 24.dp, bottom = bottom), isMain)
    }
}

@Composable
internal fun SetupScreen(state: CompanionState.Setup, actions: CompanionActions) {
    KeepScreenOn(true)
    // a phone on its side: the address must be seen without scrolling
    val isLow = windowSize.height < 500.dp
    Page(header = { BackButton(actions::onBack) }) { bottom ->
        Column(Modifier.verticalScroll(rememberScrollState()).padding(start = 24.dp, end = 24.dp, bottom = bottom)) {
            Steps(state.step, if (isLow) Modifier.padding(top = 10.dp, bottom = 20.dp) else Modifier.padding(top = 28.dp, bottom = 56.dp))
            when (state.step) {
                CompanionState.Setup.Step.PAGE -> Step(Res.string.companion_page_title, Res.string.companion_page_text) {
                    BoxWithConstraints(Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 30.dp), Alignment.Center) {
                        Number(state.address, fittingSize(state.address, listOf(40, 34, 28, 22), maxWidth), color = Palette.gold)
                    }
                }
                CompanionState.Setup.Step.FILE -> Step(Res.string.companion_file_title, Res.string.companion_file_text) {
                    Hint(Res.drawable.companion_ic_download, stringResource(Res.string.companion_file_hint))
                }
                CompanionState.Setup.Step.DOTA -> Step(Res.string.companion_dota_title, Res.string.companion_dota_text) {
                    Hint(Res.drawable.companion_ic_again, stringResource(if (state.isFileOld) Res.string.companion_dota_old_file else Res.string.companion_dota_hint))
                }
            }
        }
    }
}

@Composable
private fun Steps(current: CompanionState.Setup.Step, modifier: Modifier) {
    val steps = CompanionState.Setup.Step.entries
    val state = stringResource(Res.string.companion_step_state, current.ordinal + 1, steps.size)
    LimitedFont(STEPS_FONT) {
        Row(modifier.clearAndSetSemantics { contentDescription = state }, Arrangement.spacedBy(6.dp)) {
            steps.forEach { step ->
                val isCurrent = step == current
                val name = when (step) {
                    CompanionState.Setup.Step.PAGE -> Res.string.companion_step_page
                    CompanionState.Setup.Step.FILE -> Res.string.companion_step_file
                    CompanionState.Setup.Step.DOTA -> Res.string.companion_step_dota
                }
                Column(Modifier.weight(1f), Arrangement.spacedBy(10.dp)) {
                    Segment(if (step <= current) 1f else 0f, if (isCurrent) SegmentLook.HOT else SegmentLook.QUIET)
                    Body(
                        text = stringResource(name),
                        size = 16,
                        color = if (isCurrent) Palette.ink else Palette.dim,
                        weight = if (isCurrent) FontWeight.SemiBold else FontWeight.Normal,
                        maxLines = 1,
                    )
                }
            }
        }
    }
}

@Composable
private fun Step(title: StringResource, text: StringResource, plate: @Composable () -> Unit) {
    Heading(stringResource(title), 40)
    Box(Modifier.padding(vertical = 24.dp).wider().plate()) { plate() }
    Body(stringResource(text), 18, color = Palette.dim)
}

@Composable
private fun Hint(icon: DrawableResource, text: String) {
    Row(Modifier.fillMaxWidth().padding(20.dp), Arrangement.spacedBy(16.dp), Alignment.CenterVertically) {
        Glyph(icon, 34.dp, color = Palette.gold)
        Body(text, 18, weight = FontWeight.Medium)
    }
}

@Composable
internal fun ReadyScreen(isDotaAround: Boolean, actions: CompanionActions) {
    KeepScreenOn(isDotaAround || !rememberIsIdle(remember { Touches() }, SLEEP_AFTER))
    BoxWithConstraints(Modifier.fillMaxSize()) {
        val isWide = maxWidth >= 600.dp
        val placement = if (isWide) readyWide(maxWidth, maxHeight) else readyTall(maxWidth, maxHeight)
        Scene(Mood.DAWN, placement, legionFigure().takeIf { isWide || maxHeight >= 600.dp })
        Column(
            modifier = Modifier
                .fillMaxWidth(if (isWide) .56f else 1f)
                .verticalScroll(rememberScrollState())
                .heightIn(min = maxHeight)
                .windowInsetsPadding(screenInsets)
                .padding(horizontal = 24.dp),
            verticalArrangement = Arrangement.Bottom,
        ) {
            Row(horizontalArrangement = Arrangement.spacedBy(14.dp), verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.size(36.dp).background(Palette.green, CircleShape), Alignment.Center) {
                    Glyph(Res.drawable.companion_ic_check, 24.dp, color = Palette.onGreen)
                }
                Heading(stringResource(Res.string.companion_ready_title), 56)
            }
            Body(stringResource(Res.string.companion_ready_text), 20, Modifier.padding(top = 16.dp))
            Body(stringResource(Res.string.companion_ready_power), 16, Modifier.padding(top = 12.dp, bottom = 32.dp), Palette.dim)
            WideButton(stringResource(Res.string.companion_ready_button), actions::onReadySeen)
        }
    }
}

private fun readyTall(width: Dp, height: Dp): Placement {
    val scale = minOf(width / 390.dp, height / 844.dp)
    return Placement(
        face = DpOffset(width - 122.dp * scale, 222.dp * scale),
        width = 640.dp * scale,
        fade = 300.dp * scale..470.dp * scale,
        left = width - 222.dp * scale..width - 184.dp * scale,
    )
}

private fun readyWide(width: Dp, height: Dp): Placement {
    val scale = (height / 620.dp).coerceIn(.6f, 1.4f)
    val faceX = width * .78f
    return Placement(
        face = DpOffset(faceX, 236.dp * scale),
        width = 760.dp * scale,
        fade = 420.dp * scale..620.dp * scale,
        left = faceX - 130.dp * scale..faceX - 90.dp * scale,
        glow = 600.dp * scale,
        sparks = 0.dp,
    )
}

@Composable
private fun BackButton(onBack: () -> Unit, modifier: Modifier = Modifier) =
    RoundButton(Res.drawable.companion_ic_back, stringResource(Res.string.companion_back), onBack, modifier)

/** Of the height, not more for the words: the picture has the rest. */
private const val WORDS_SHARE = .72f
private const val STEPS_FONT = 1.2f
