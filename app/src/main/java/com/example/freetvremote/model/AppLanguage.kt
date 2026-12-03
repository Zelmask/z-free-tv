package com.example.freetvremote.model

import androidx.annotation.StringRes
import com.example.freetvremote.R

enum class AppLanguage(
    @StringRes val labelRes: Int,
    val languageTag: String
) {
    SYSTEM(R.string.language_system, ""),
    ENGLISH(R.string.language_english, "en"),
    FRENCH(R.string.language_french, "fr");

    companion object {
        fun fromLanguageTags(languageTags: String): AppLanguage {
            val language = languageTags.substringBefore('-').substringBefore('_')
            return entries.firstOrNull { it.languageTag == language && it != SYSTEM } ?: SYSTEM
        }
    }
}
