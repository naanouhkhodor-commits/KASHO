package com.kasho.app.ui

import android.content.ComponentName
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.ActivityInfo
import android.content.pm.ApplicationInfo
import android.content.pm.PackageInfo
import androidx.test.core.app.ApplicationProvider
import com.kasho.app.KashoApp
import com.kasho.app.domain.PaymentMethod
import com.kasho.app.ui.screens.debts.ExternalApps
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class ExternalAppsTest {
    private val app get() = ApplicationProvider.getApplicationContext<KashoApp>()

    @Test fun whatsAppLinkUsesInternationalDigitsAndPrefilledText() {
        val uri = ExternalApps.whatsAppUri("+961 70 123 456", "Hello Ahmad, remaining $300.00")!!
        assertEquals("https", uri.scheme)
        assertEquals("wa.me", uri.host)
        assertEquals("/96170123456", uri.path)
        assertEquals("Hello Ahmad, remaining $300.00", uri.getQueryParameter("text"))
        assertEquals("/96170123456", ExternalApps.whatsAppUri("0096170123456", "x")!!.path)
        assertNull(ExternalApps.whatsAppUri("12", "x"))
    }

    @Test fun paymentAppIsFoundByNameWhenInstalled() {
        assertNull(ExternalApps.paymentAppIntent(app, PaymentMethod.WHISH))
        val pkg = "com.example.whishmoney"
        val spm = shadowOf(app.packageManager)
        val ai = ApplicationInfo().apply { packageName = pkg; nonLocalizedLabel = "Whish Money" }
        spm.installPackage(PackageInfo().apply { packageName = pkg; applicationInfo = ai })
        val component = ComponentName(pkg, "$pkg.Main")
        spm.addActivityIfNotPresent(component)
        spm.addIntentFilterForActivity(component, IntentFilter(Intent.ACTION_MAIN).apply { addCategory(Intent.CATEGORY_LAUNCHER) })
        val intent = ExternalApps.paymentAppIntent(app, PaymentMethod.WHISH)
        assertNotNull(intent)
        assertEquals(pkg, intent!!.`package` ?: intent.component?.packageName)
        assertNull(ExternalApps.paymentAppIntent(app, PaymentMethod.CASH))
        assertNull(ExternalApps.paymentAppIntent(app, PaymentMethod.OMT))
    }
}
