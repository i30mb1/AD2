package n7.ad2.companion.internal

import android.app.Application
import android.os.LocaleList
import androidx.compose.ui.text.intl.Locale
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.google.common.truth.Truth.assertThat
import kotlinx.coroutines.runBlocking
import n7.ad2.companion.api.useAppLanguage
import n7.ad2.companion.resources.*
import org.jetbrains.compose.resources.getString
import org.junit.After
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config

@RunWith(AndroidJUnit4::class)
@Config(sdk = [34], qualifiers = "ru")
internal class AppLanguageTest {

    private val before = LocaleList.getDefault()

    @After
    fun tearDown() = LocaleList.setDefault(before)

    @Test
    fun `a phone in Ukrainian and Russian has the texts in Russian like the rest of the app`() = runBlocking {
        // the system chose Russian for the resources of the app and left the list of the player as it was
        LocaleList.setDefault(LocaleList.forLanguageTags("uk-UA,ru-RU"))

        useAppLanguage(ApplicationProvider.getApplicationContext<Application>())

        assertThat(Locale.current.language).isEqualTo("ru")
        assertThat(getString(Res.string.companion_connect_again)).matches(".*[а-я]+.*")
    }
}
