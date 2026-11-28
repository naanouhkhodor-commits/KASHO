package com.kasho.app.ui.screens.settings

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavHostController
import com.kasho.app.R
import com.kasho.app.data.db.entity.CategoryEntity
import com.kasho.app.data.db.entity.CategoryType
import com.kasho.app.ui.components.ConfirmDialog
import com.kasho.app.ui.components.GlassCard
import com.kasho.app.ui.components.KashoBackground
import com.kasho.app.ui.components.KashoIcons
import com.kasho.app.ui.components.KashoTopBar
import com.kasho.app.ui.components.Labels
import com.kasho.app.ui.components.ListRow
import com.kasho.app.ui.components.PillTabs
import com.kasho.app.ui.navigation.appContainer
import com.kasho.app.ui.screens.entry.NewCategoryDialog
import kotlinx.coroutines.launch

@Composable
fun CategoriesScreen(nav: NavHostController) {
    val container = appContainer()
    val data by container.data.collectAsStateWithLifecycle()
    val d = data ?: return
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var tab by rememberSaveable { mutableIntStateOf(0) }
    var edit by remember { mutableStateOf<CategoryEntity?>(null) }
    var create by remember { mutableStateOf(false) }
    var delete by remember { mutableStateOf<CategoryEntity?>(null) }
    var error by remember { mutableStateOf<String?>(null) }
    val type = if (tab == 0) CategoryType.EXPENSE else CategoryType.INCOME
    val list = d.categories.filter { it.type == type }

    KashoBackground {
        Column(Modifier.fillMaxSize().statusBarsPadding()) {
            KashoTopBar(stringResource(R.string.categories), onBack = { nav.popBackStack() }, actions = {
                IconButton(onClick = { create = true }) { Icon(Icons.Filled.Add, stringResource(R.string.new_category)) }
            })
            LazyColumn(contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                item { PillTabs(listOf(stringResource(R.string.expenses), stringResource(R.string.income)), tab, { tab = it }) }
                error?.let { e -> item { Text(e, color = MaterialTheme.colorScheme.error) } }
                item {
                    GlassCard(Modifier.fillMaxWidth(), padding = 8.dp) {
                        list.forEach { c ->
                            ListRow(
                                title = Labels.categoryName(context, c),
                                icon = KashoIcons.category(c.iconKey),
                                iconTint = Color(c.colorArgb),
                                onClick = { edit = c },
                                trailing = if (c.defaultKey != "other") {
                                    { IconButton(onClick = { delete = c }) { Icon(Icons.Filled.DeleteOutline, stringResource(R.string.delete)) } }
                                } else {
                                    null
                                },
                            )
                        }
                    }
                }
                item {
                    Text(stringResource(R.string.categories_note), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        }
    }

    if (create) {
        NewCategoryDialog(onDismiss = { create = false }) { name, icon, color ->
            scope.launch {
                runCatching { container.categories.save(CategoryEntity(type = type, name = name, iconKey = icon, colorArgb = color, sortOrder = 100)) }
                    .onFailure { error = Labels.error(context, it) }
            }
        }
    }
    edit?.let { c ->
        NewCategoryDialog(
            initialName = Labels.categoryName(context, c),
            initialIcon = c.iconKey,
            initialColor = c.colorArgb,
            title = stringResource(R.string.edit_category),
            onDismiss = { edit = null },
        ) { name, icon, color ->
            scope.launch {
                val defaultName = Labels.defaultCategory(c.defaultKey)?.let { context.getString(it) }
                // Keep built-in names localized unless the user actually renamed them.
                val newName = if (defaultName != null && name == defaultName) null else name
                runCatching { container.categories.save(c.copy(name = newName, iconKey = icon, colorArgb = color)) }
                    .onFailure { error = Labels.error(context, it) }
            }
        }
    }
    delete?.let { c ->
        ConfirmDialog(
            stringResource(R.string.delete_category_title),
            stringResource(R.string.delete_category_text, Labels.categoryName(context, c)),
            stringResource(R.string.delete),
            onConfirm = { scope.launch { runCatching { container.categories.delete(c.id) }.onFailure { error = Labels.error(context, it) } } },
            onDismiss = { delete = null },
        )
    }
}
