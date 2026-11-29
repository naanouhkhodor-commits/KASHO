package com.kasho.app.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ReceiptLong
import androidx.compose.material.icons.automirrored.filled.TrendingUp
import androidx.compose.material.icons.filled.AccountBalance
import androidx.compose.material.icons.filled.AccountBalanceWallet
import androidx.compose.material.icons.filled.CardGiftcard
import androidx.compose.material.icons.filled.Category
import androidx.compose.material.icons.filled.ChildCare
import androidx.compose.material.icons.filled.CreditCard
import androidx.compose.material.icons.filled.DirectionsCar
import androidx.compose.material.icons.filled.FitnessCenter
import androidx.compose.material.icons.filled.Flight
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.LocalCafe
import androidx.compose.material.icons.filled.LocalGasStation
import androidx.compose.material.icons.filled.LocalGroceryStore
import androidx.compose.material.icons.filled.MedicalServices
import androidx.compose.material.icons.filled.Money
import androidx.compose.material.icons.filled.Movie
import androidx.compose.material.icons.filled.Payments
import androidx.compose.material.icons.filled.Pets
import androidx.compose.material.icons.filled.PhoneAndroid
import androidx.compose.material.icons.filled.Restaurant
import androidx.compose.material.icons.filled.Savings
import androidx.compose.material.icons.filled.School
import androidx.compose.material.icons.filled.ShoppingBag
import androidx.compose.material.icons.filled.Spa
import androidx.compose.material.icons.filled.Storefront
import androidx.compose.material.icons.filled.Work
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

object KashoIcons {
    val categoryIcons: Map<String, ImageVector> = linkedMapOf(
        "food" to Icons.Filled.Restaurant,
        "shopping" to Icons.Filled.ShoppingBag,
        "transport" to Icons.Filled.DirectionsCar,
        "bills" to Icons.AutoMirrored.Filled.ReceiptLong,
        "health" to Icons.Filled.MedicalServices,
        "home" to Icons.Filled.Home,
        "entertainment" to Icons.Filled.Movie,
        "education" to Icons.Filled.School,
        "salary" to Icons.Filled.Payments,
        "profit" to Icons.AutoMirrored.Filled.TrendingUp,
        "trade" to Icons.Filled.Storefront,
        "freelance" to Icons.Filled.Work,
        "gifts" to Icons.Filled.CardGiftcard,
        "cafe" to Icons.Filled.LocalCafe,
        "grocery" to Icons.Filled.LocalGroceryStore,
        "fuel" to Icons.Filled.LocalGasStation,
        "travel" to Icons.Filled.Flight,
        "phone" to Icons.Filled.PhoneAndroid,
        "fitness" to Icons.Filled.FitnessCenter,
        "kids" to Icons.Filled.ChildCare,
        "pets" to Icons.Filled.Pets,
        "beauty" to Icons.Filled.Spa,
        "savings" to Icons.Filled.Savings,
        "other" to Icons.Filled.Category,
    )

    val walletIcons: Map<String, ImageVector> = linkedMapOf(
        "wallet" to Icons.Filled.AccountBalanceWallet,
        "cash" to Icons.Filled.Money,
        "bank" to Icons.Filled.AccountBalance,
        "card" to Icons.Filled.CreditCard,
        "savings" to Icons.Filled.Savings,
    )

    fun category(key: String): ImageVector = categoryIcons[key] ?: Icons.Filled.Category
    fun wallet(key: String): ImageVector = walletIcons[key] ?: Icons.Filled.AccountBalanceWallet

    val palette: List<Long> = listOf(
        0xFFD9822B, 0xFFB5476B, 0xFF4A7FB5, 0xFF8E6CC2, 0xFF3FA37A, 0xFF9A7B5B,
        0xFFC2415B, 0xFF3E8E9E, 0xFF7A1F35, 0xFF5E6B7A, 0xFFB08D2E, 0xFF8A8D93,
    )
}

/** Rounded tinted tile with an icon, used for categories, wallets and record types. */
@Composable
fun IconTile(icon: ImageVector, tint: Color, modifier: Modifier = Modifier, size: Dp = 38.dp) {
    val scaled = size * com.kasho.app.ui.appearance.Tokens.ui.icon
    val shape = RoundedCornerShape(scaled * 0.34f)
    Box(
        modifier
            .size(scaled)
            .background(
                androidx.compose.ui.graphics.Brush.linearGradient(listOf(tint.copy(alpha = 0.26f), tint.copy(alpha = 0.08f))),
                shape,
            )
            .border(
                0.75.dp,
                androidx.compose.ui.graphics.Brush.verticalGradient(listOf(Color.White.copy(alpha = 0.35f), tint.copy(alpha = 0.18f))),
                shape,
            ),
        contentAlignment = Alignment.Center,
    ) {
        Icon(icon, contentDescription = null, tint = tint, modifier = Modifier.size(scaled * 0.5f))
    }
}
