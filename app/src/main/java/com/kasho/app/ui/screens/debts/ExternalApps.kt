package com.kasho.app.ui.screens.debts

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import com.kasho.app.domain.PaymentMethod

/** Opening other apps from a debt: payment apps (Whish Money, OMT…) and WhatsApp. Nothing is sent automatically. */
object ExternalApps {

    /**
     * Launcher intent of the installed app for [method], found by matching its package name or
     * label against [PaymentMethod.appKeyword] (no hard-coded package ids). Null if not installed.
     */
    fun paymentAppIntent(context: Context, method: PaymentMethod): Intent? {
        val keyword = method.appKeyword ?: return null
        val pm = context.packageManager
        val launcher = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
        val apps = runCatching { pm.queryIntentActivities(launcher, PackageManager.MATCH_ALL) }.getOrDefault(emptyList())
        val match = apps.firstOrNull { ri ->
            val pkg = ri.activityInfo.packageName.lowercase()
            val label = ri.loadLabel(pm).toString().lowercase()
            pkg != context.packageName && (pkg.split('.').any { it.startsWith(keyword) } || label.split(' ').any { it.startsWith(keyword) })
        } ?: return null
        return pm.getLaunchIntentForPackage(match.activityInfo.packageName)
    }

    /** Opens the payment app; if it isn't installed, opens its Google Play search. Returns false when it wasn't installed. */
    fun openPaymentApp(context: Context, method: PaymentMethod): Boolean {
        paymentAppIntent(context, method)?.let { intent ->
            if (start(context, intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))) return true
        }
        val q = Uri.encode(method.storeQuery ?: return false)
        if (!start(context, Intent(Intent.ACTION_VIEW, Uri.parse("market://search?q=$q&c=apps")))) {
            start(context, Intent(Intent.ACTION_VIEW, Uri.parse("https://play.google.com/store/search?q=$q&c=apps")))
        }
        return false
    }

    /**
     * WhatsApp chat link for [phone] with a prefilled [message] (wa.me works with or without the app).
     * WhatsApp needs the number in international form: "+961 70 123 456" or "0096170123456".
     */
    fun whatsAppUri(phone: String, message: String): Uri? {
        var digits = phone.filter { it.isDigit() }
        if (digits.startsWith("00")) digits = digits.drop(2)
        if (digits.length < 6) return null
        return Uri.parse("https://wa.me/$digits?text=" + Uri.encode(message))
    }

    fun openWhatsApp(context: Context, phone: String, message: String): Boolean {
        val uri = whatsAppUri(phone, message) ?: return false
        return start(context, Intent(Intent.ACTION_VIEW, uri))
    }

    private fun start(context: Context, intent: Intent): Boolean = try {
        context.startActivity(intent)
        true
    } catch (e: ActivityNotFoundException) {
        false
    } catch (e: SecurityException) {
        false
    }
}
