package com.kasho.app.ui.navigation

import androidx.compose.runtime.Composable
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.kasho.app.AppContainer
import com.kasho.app.KashoApp

object Routes {
    const val ONBOARDING = "onboarding"
    const val HOME = "home"
    const val ACTIVITY = "activity"
    const val DEBTS = "debts"
    const val PLAN = "plan"
    const val REPORTS = "reports"

    const val ENTRY = "entry?type={type}&id={id}"
    fun entry(type: String, id: Long = 0) = "entry?type=$type&id=$id"

    const val TRANSFER = "transfer?id={id}"
    fun transfer(id: Long = 0) = "transfer?id=$id"

    const val DEBT_EDIT = "debtEdit?id={id}&direction={direction}"
    fun debtEdit(id: Long = 0, direction: String = "OWED_TO_ME") = "debtEdit?id=$id&direction=$direction"

    const val DEBT_DETAIL = "debt/{id}?pay={pay}"
    fun debtDetail(id: Long, pay: Boolean = false) = "debt/$id?pay=$pay"

    const val PAY_PICKER = "payPicker"
    const val TODAY = "today"

    const val SETTINGS = "settings"
    const val WALLETS = "settings/wallets"
    const val CATEGORIES = "settings/categories"
    const val RATES = "settings/rates"
    const val CURRENCIES = "settings/currencies"
    const val BACKUP = "settings/backup"
    const val UPDATES = "settings/updates"
    const val ABOUT = "settings/about"
    const val PRIVACY = "settings/privacy"
    const val APPEARANCE = "settings/appearance"

    val tabs = listOf(HOME, ACTIVITY, DEBTS, PLAN, REPORTS)
}

@Composable
fun appContainer(): AppContainer = (LocalContext.current.applicationContext as KashoApp).container

@Composable
inline fun <reified VM : ViewModel> kashoViewModel(key: String? = null, crossinline create: (AppContainer) -> VM): VM {
    val container = appContainer()
    return viewModel(key = key, factory = viewModelFactory { initializer { create(container) } })
}
