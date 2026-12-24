package n7.ad2.core.ui

import android.content.Context
import android.os.LocaleList

/**
 * The common texts are in the first language of the phone, and the system has chosen for the app the first one it has:
 * the second of a phone in Ukrainian and Russian. It is put first. Call it before a screen is shown.
 */
fun useAppLanguage(context: Context) = LocaleList.setDefault(context.resources.configuration.locales)
