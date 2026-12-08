package com.yupay.app.core.navigation

/**
 * The two exclusive top-level destinations of YupayApp.
 */
enum class YupayDestination(
    val route: String,
    val label: String,
) {
    PRICES(route = "prices", label = "Precios"),
    ORDERS(route = "orders", label = "Pedidos"),
    ;

    companion object {
        fun fromRoute(route: String?): YupayDestination =
            entries.firstOrNull { it.route == route } ?: PRICES
    }
}
