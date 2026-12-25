package n7.ad2.drawer.internal.survey

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.Text
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import n7.ad2.core.ui.compose.AppTheme
import n7.ad2.core.ui.compose.view.ScreenTitle
import n7.ad2.core.ui.compose.view.SectionTitle
import n7.ad2.core.ui.compose.view.SegmentedTabs
import n7.ad2.core.ui.compose.view.StyleKit
import n7.ad2.core.ui.compose.view.TileButton
import n7.ad2.drawer.menu.VOMenuType
import n7.ad2.drawer.menu.title
import n7.ad2.feature.drawer.ui.R

/** Every section of the menu has a vote of one tap, under them is a place for any idea. */
@Composable
internal fun SurveyPage(state: SurveyState, onVote: (VOMenuType, Vote, String) -> Unit, onIdea: (String) -> Unit, onBack: () -> Unit) {
    // the sections that are being told what to redo, and what is written there
    var drafts by rememberSaveable { mutableStateOf(emptyMap<VOMenuType, String>()) }
    val onLeave = {
        // the picked "redo" looked like a vote, the words nobody has sent stay unsent
        drafts.keys.forEach { onVote(it, Vote.REDO, "") }
        onBack()
    }
    BackHandler(onBack = onLeave)
    Box(
        modifier = Modifier.fillMaxSize().background(AppTheme.color.background).windowInsetsPadding(WindowInsets.safeDrawing),
        contentAlignment = Alignment.TopCenter,
    ) {
        Column(
            modifier = Modifier.verticalScroll(rememberScrollState()).widthIn(max = 560.dp).fillMaxWidth().padding(horizontal = 16.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(18.dp),
        ) {
            TileButton(Icons.AutoMirrored.Filled.ArrowBack, stringResource(R.string.survey_back), onLeave)
            ScreenTitle(stringResource(R.string.survey_title))
            if (state.isClosed) {
                Note(stringResource(R.string.survey_closed))
            } else {
                Note(stringResource(R.string.survey_text))
                state.sections.forEach { section ->
                    val words = drafts[section.type]
                    Section(
                        section = section,
                        isRedone = words != null,
                        onPick = { vote ->
                            if (vote == Vote.REDO) {
                                // a second tap keeps what is written
                                if (words == null) drafts += section.type to ""
                            } else {
                                drafts -= section.type
                                onVote(section.type, vote, "")
                            }
                        },
                    ) {
                        Field(words.orEmpty(), { drafts += section.type to it }, stringResource(R.string.survey_redo_hint), "redo", isFocusedAtFirst = true)
                        SendButton("send redo") {
                            drafts -= section.type
                            onVote(section.type, Vote.REDO, words.orEmpty())
                        }
                    }
                }
                Idea(onIdea)
            }
        }
    }
}

@Composable
private fun Section(section: SurveyState.Section, isRedone: Boolean, onPick: (Vote) -> Unit, what: @Composable () -> Unit) {
    val picked = if (isRedone) Vote.REDO else section.vote
    Column(Modifier.testTag(section.type.name), Arrangement.spacedBy(8.dp)) {
        Heading(section.type.title(), isThanked = section.vote != null && !isRedone)
        SegmentedTabs(
            titles = Vote.entries.map { stringResource(it.title) },
            selected = Vote.entries.indexOf(picked),
            onSelect = { onPick(Vote.entries[it]) },
            role = Role.RadioButton,
            height = 44.dp,
        )
        if (isRedone) what()
    }
}

/** As high with the thanks as without them, the rows below do not jump. */
@Composable
private fun Heading(title: String, isThanked: Boolean) = SectionTitle(
    title = title,
    modifier = Modifier.heightIn(min = with(LocalDensity.current) { 24.sp.toDp() }),
    trailing = if (isThanked) stringResource(R.string.survey_thanks) else null,
)

@Composable
private fun Idea(onIdea: (String) -> Unit) {
    var idea by rememberSaveable { mutableStateOf("") }
    var isSent by rememberSaveable { mutableStateOf(false) }
    Column(Modifier.padding(top = 8.dp), Arrangement.spacedBy(8.dp)) {
        Heading(stringResource(R.string.survey_idea), isSent)
        Field(idea, { idea = it }, stringResource(R.string.survey_idea_hint), "idea")
        if (idea.isNotBlank()) {
            SendButton("send idea") {
                onIdea(idea)
                idea = ""
                isSent = true
            }
        }
    }
}

@Composable
private fun Field(text: String, onChange: (String) -> Unit, hint: String, tag: String, isFocusedAtFirst: Boolean = false) {
    val focus = remember { FocusRequester() }
    // a turn of the phone leaves the cursor where it was
    var isFocused by rememberSaveable { mutableStateOf(isFocusedAtFirst) }
    val shouldFocus = remember { isFocused }
    val style = TextStyle(fontSize = 16.sp, lineHeight = 22.sp, color = AppTheme.color.textColor)
    BasicTextField(
        value = text,
        onValueChange = { onChange(it.take(Survey.LONGEST)) },
        modifier = Modifier.fillMaxWidth().focusRequester(focus).onFocusChanged { isFocused = it.isFocused }.testTag(tag).semantics { contentDescription = hint },
        textStyle = style,
        cursorBrush = SolidColor(AppTheme.color.primary),
        keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
        maxLines = 6,
        decorationBox = { field ->
            Box(Modifier.clip(StyleKit.tileShape).background(StyleKit.tile).heightIn(min = 88.dp).fillMaxWidth().padding(14.dp)) {
                if (text.isEmpty()) Text(hint, style = style, color = AppTheme.color.textSecondaryColor)
                field()
            }
        },
    )
    if (shouldFocus) LaunchedEffect(Unit) { focus.requestFocus() }
}

@Composable
private fun SendButton(tag: String, onClick: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .testTag(tag)
            .clip(StyleKit.tileShape)
            .background(AppTheme.color.primary)
            .clickable(role = Role.Button, onClick = onClick)
            .heightIn(min = 48.dp),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(stringResource(R.string.survey_send), fontSize = 16.sp, fontWeight = FontWeight.Bold, color = Color.White)
    }
}

@Composable
private fun Note(text: String) = Text(text, fontSize = 16.sp, lineHeight = 22.sp, color = AppTheme.color.textSecondaryColor)
