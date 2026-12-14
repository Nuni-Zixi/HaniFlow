package com.haniglass.app.util

import android.content.Context
import android.content.res.Configuration
import android.os.LocaleList
import java.util.Locale

enum class AppLanguage(val tag: String, val nativeLabel: String) {
    SYSTEM("system", "System"),
    ZH_CN("zh-CN", "简体中文"),
    ZH_TW("zh-TW", "繁體中文"),
    JA("ja", "日本語"),
    EN("en", "English"),
}

object LocaleHelper {
    private const val PREF_NAME = "haniglass_prefs"
    private const val KEY_LANG = "app_language"

    fun getSavedLanguage(context: Context): AppLanguage {
        val sp = context.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE)
        val tag = sp.getString(KEY_LANG, AppLanguage.SYSTEM.tag) ?: AppLanguage.SYSTEM.tag
        return AppLanguage.entries.firstOrNull { it.tag == tag } ?: AppLanguage.SYSTEM
    }

    fun saveLanguage(context: Context, language: AppLanguage) {
        context.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE)
            .edit()
            .putString(KEY_LANG, language.tag)
            .apply()
    }

    fun wrapContext(base: Context): Context {
        val lang = getSavedLanguage(base)
        if (lang == AppLanguage.SYSTEM) return base
        val locale = Locale.forLanguageTag(lang.tag)
        Locale.setDefault(locale)
        val config = Configuration(base.resources.configuration)
        config.setLocales(LocaleList(locale))
        return base.createConfigurationContext(config)
    }
}
