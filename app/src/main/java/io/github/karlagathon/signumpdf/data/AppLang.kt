package io.github.karlagathon.signumpdf.data

import android.app.Activity
import android.app.LocaleManager
import android.content.Context
import android.content.res.Configuration
import android.os.Build
import android.os.LocaleList
import java.util.Locale

/**
 * App language: "" = follow the system, otherwise "bs", "de" or "en".
 * Android 13+: per-app language of the system (survives restarts, also shown in system settings).
 * Android 8–12: stored here and applied to every context (application + activity), so the app never mixes languages.
 */
object AppLang {
    private const val KEY = "app_lang"
    val SUPPORTED = setOf("bs", "de", "en")

    private fun sp(ctx: Context) = ctx.getSharedPreferences("signum", Context.MODE_PRIVATE)

    fun current(ctx: Context): String {
        if (Build.VERSION.SDK_INT >= 33) {
            val l = ctx.getSystemService(LocaleManager::class.java)?.applicationLocales
            val tag = if (l == null || l.isEmpty) "" else l[0].language
            return if (tag in SUPPORTED) tag else ""
        }
        return sp(ctx).getString(KEY, "")!!.takeIf { it in SUPPORTED } ?: ""
    }

    fun set(ctx: Context, tag: String) {
        sp(ctx).edit().putString(KEY, tag).apply()
        if (Build.VERSION.SDK_INT >= 33) {
            ctx.getSystemService(LocaleManager::class.java)?.applicationLocales =
                if (tag.isEmpty()) LocaleList.getEmptyLocaleList() else LocaleList.forLanguageTags(tag)
        } else {
            (ctx as? Activity ?: io.github.karlagathon.signumpdf.ui.App.activity)?.recreate()
        }
    }

    /** used by attachBaseContext on Android 8–12 */
    fun wrap(base: Context): Context {
        if (Build.VERSION.SDK_INT >= 33) return base
        val tag = sp(base).getString(KEY, "")!!.takeIf { it in SUPPORTED } ?: return base
        val loc = Locale(tag)
        Locale.setDefault(loc)
        val cfg = Configuration(base.resources.configuration)
        cfg.setLocales(LocaleList(loc))
        return base.createConfigurationContext(cfg)
    }
}
