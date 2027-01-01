// SPDX-License-Identifier: GPL-3.0-only

package com.hectorzaga.financeapp.ui.components

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.TrendingUp
import androidx.compose.material.icons.rounded.AccountBalance
import androidx.compose.material.icons.rounded.AddCard
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.Category
import androidx.compose.material.icons.rounded.CreditCard
import androidx.compose.material.icons.rounded.CreditScore
import androidx.compose.material.icons.rounded.DirectionsCar
import androidx.compose.material.icons.rounded.Eco
import androidx.compose.material.icons.rounded.Face
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.Handyman
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.MedicalServices
import androidx.compose.material.icons.rounded.Movie
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.Payments
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.Pets
import androidx.compose.material.icons.rounded.QrCode2
import androidx.compose.material.icons.rounded.Restaurant
import androidx.compose.material.icons.rounded.RocketLaunch
import androidx.compose.material.icons.rounded.School
import androidx.compose.material.icons.rounded.SentimentSatisfied
import androidx.compose.material.icons.rounded.ShoppingBag
import androidx.compose.material.icons.rounded.SportsEsports
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.Storefront
import androidx.compose.material.icons.rounded.Subscriptions
import androidx.compose.material.icons.rounded.Work
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector

object CategoryIconHelper {

    val profileIcons: List<Pair<String, ImageVector>> = listOf(
        "person" to Icons.Rounded.Person,
        "face" to Icons.Rounded.Face,
        "sentiment_satisfied" to Icons.Rounded.SentimentSatisfied,
        "star" to Icons.Rounded.Star,
        "bolt" to Icons.Rounded.Bolt,
        "favorite" to Icons.Rounded.Favorite,
        "pets" to Icons.Rounded.Pets,
        "work" to Icons.Rounded.Work,
        "school" to Icons.Rounded.School,
        "home" to Icons.Rounded.Home,
        "rocket_launch" to Icons.Rounded.RocketLaunch,
        "sports_esports" to Icons.Rounded.SportsEsports,
        "music_note" to Icons.Rounded.MusicNote,
        "eco" to Icons.Rounded.Eco
    )

    val categoryIcons: List<Pair<String, ImageVector>> = listOf(
        "home" to Icons.Rounded.Home,
        "restaurant" to Icons.Rounded.Restaurant,
        "directions_car" to Icons.Rounded.DirectionsCar,
        "bolt" to Icons.Rounded.Bolt,
        "medical_services" to Icons.Rounded.MedicalServices,
        "school" to Icons.Rounded.School,
        "movie" to Icons.Rounded.Movie,
        "account_balance" to Icons.Rounded.AccountBalance,
        "subscriptions" to Icons.Rounded.Subscriptions,
        "shopping_bag" to Icons.Rounded.ShoppingBag,
        "pets" to Icons.Rounded.Pets,
        "work" to Icons.Rounded.Work,
        "storefront" to Icons.Rounded.Storefront,
        "handyman" to Icons.Rounded.Handyman,
        "trending_up" to Icons.AutoMirrored.Rounded.TrendingUp,
        "add_card" to Icons.Rounded.AddCard,
        "category" to Icons.Rounded.Category
    )

    val paymentMethodIcons: List<Pair<String, ImageVector>> = listOf(
        "payments" to Icons.Rounded.Payments,
        "credit_card" to Icons.Rounded.CreditCard,
        "credit_score" to Icons.Rounded.CreditScore,
        "account_balance" to Icons.Rounded.AccountBalance,
        "qr_code_2" to Icons.Rounded.QrCode2,
        "add_card" to Icons.Rounded.AddCard
    )

    val categoryColors: List<String> = listOf(
        "#3B82F6",
        "#22C55E",
        "#10B981",
        "#14B8A6",
        "#06B6D4",
        "#6366F1",
        "#8B5CF6",
        "#EC4899",
        "#F59E0B",
        "#F97316",
        "#EF4444",
        "#64748B"
    )

    fun profileIconFor(key: String): ImageVector = when (key) {
        "person" -> Icons.Rounded.Person
        "face" -> Icons.Rounded.Face
        "sentiment_satisfied" -> Icons.Rounded.SentimentSatisfied
        "star" -> Icons.Rounded.Star
        "bolt" -> Icons.Rounded.Bolt
        "favorite" -> Icons.Rounded.Favorite
        "pets" -> Icons.Rounded.Pets
        "work" -> Icons.Rounded.Work
        "school" -> Icons.Rounded.School
        "home" -> Icons.Rounded.Home
        "rocket_launch" -> Icons.Rounded.RocketLaunch
        "sports_esports" -> Icons.Rounded.SportsEsports
        "music_note" -> Icons.Rounded.MusicNote
        "eco" -> Icons.Rounded.Eco
        else -> Icons.Rounded.Person
    }

    fun iconFor(key: String): ImageVector = when (key) {
        "home" -> Icons.Rounded.Home
        "restaurant" -> Icons.Rounded.Restaurant
        "directions_car" -> Icons.Rounded.DirectionsCar
        "bolt" -> Icons.Rounded.Bolt
        "medical_services" -> Icons.Rounded.MedicalServices
        "school" -> Icons.Rounded.School
        "movie" -> Icons.Rounded.Movie
        "account_balance" -> Icons.Rounded.AccountBalance
        "subscriptions" -> Icons.Rounded.Subscriptions
        "shopping_bag" -> Icons.Rounded.ShoppingBag
        "pets" -> Icons.Rounded.Pets
        "work" -> Icons.Rounded.Work
        "storefront" -> Icons.Rounded.Storefront
        "handyman" -> Icons.Rounded.Handyman
        "trending_up" -> Icons.AutoMirrored.Rounded.TrendingUp
        "add_card" -> Icons.Rounded.AddCard
        "payments" -> Icons.Rounded.Payments
        "credit_card" -> Icons.Rounded.CreditCard
        "credit_score" -> Icons.Rounded.CreditScore
        "qr_code_2" -> Icons.Rounded.QrCode2
        else -> Icons.Rounded.Category
    }

    fun parseColor(hex: String, fallback: Color = Color(0xFF3B82F6)): Color {
        val cleaned = hex.trim().removePrefix("#")
        return runCatching {
            val rgb = cleaned.toLong(16)
            when (cleaned.length) {
                6 -> Color(0xFF000000L or rgb)
                8 -> Color(rgb)
                else -> fallback
            }
        }.getOrDefault(fallback)
    }
}
