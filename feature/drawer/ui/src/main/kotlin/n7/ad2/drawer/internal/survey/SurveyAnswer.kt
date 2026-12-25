package n7.ad2.drawer.internal.survey

import androidx.annotation.StringRes
import kotlinx.serialization.Serializable
import n7.ad2.feature.drawer.ui.R

/** What a person would do with a section. [answer] goes to the form, in one language for everybody. */
internal enum class Vote(val answer: String, @StringRes val title: Int) {
    REMOVE("Убрать", R.string.survey_remove),
    REDO("Переделать", R.string.survey_redo),
    KEEP("Оставить", R.string.survey_keep),
}

/** @property vote null - it is an idea, not a vote for a section */
@Serializable
internal data class SurveyAnswer(val section: String, val vote: Vote?, val text: String, val version: String)

/** @property isRobot Google presses every button of a new build, these votes are not of people */
internal class SurveyPhone(val version: String, val isRobot: Boolean)
