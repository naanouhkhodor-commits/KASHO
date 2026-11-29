package com.kasho.app.ui

import android.content.res.Configuration
import androidx.test.core.app.ApplicationProvider
import com.kasho.app.R
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.util.Locale

/** Each shipped language resolves its own translations, keeps placeholders working, and Hebrew is absent. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class LanguagesTest {
    private val base = ApplicationProvider.getApplicationContext<android.content.Context>()

    private fun res(tag: String): android.content.res.Resources {
        val c = Configuration(base.resources.configuration).apply { setLocale(Locale.forLanguageTag(tag)) }
        return base.createConfigurationContext(c).resources
    }

    @Test fun everyLanguageIsTranslated() {
        val english = res("en").getString(R.string.add_expense)
        val expected = mapOf(
            "ar" to "إضافة مصروف", "fr" to "Ajouter une dépense", "es" to "Añadir gasto", "de" to "Ausgabe hinzufügen",
            "tr" to "Harcama ekle", "fa" to "افزودن هزینه", "ur" to "خرچ شامل کریں", "ru" to "Добавить расход",
            "pt" to "Adicionar despesa", "id" to "Tambah pengeluaran", "hi" to "खर्च जोड़ें", "zh-CN" to "添加支出",
        )
        expected.forEach { (tag, text) ->
            val r = res(tag)
            assertNotEquals(tag, english, r.getString(R.string.add_expense))
            if (tag != "ar") assertEquals(tag, text, r.getString(R.string.add_expense))
            // Placeholders and plurals format without crashing.
            r.getString(R.string.remaining_amount, "$10")
            r.getString(R.string.restore_confirm_text, "x", 1, 2, 3)
            r.getQuantityString(R.plurals.records_count, 5, 5)
        }
    }

    @Test fun hebrewFallsBackToEnglish() {
        assertEquals(res("en").getString(R.string.add_expense), res("he").getString(R.string.add_expense))
    }
}
