package com.yupay.app.core.navigation

import org.junit.Assert.assertEquals
import org.junit.Test

class YupayNavigationTest {

    @Test
    fun `application defines exclusively two main destinations Precios and Pedidos`() {
        val destinations = YupayDestination.entries
        assertEquals(2, destinations.size)
        assertEquals(YupayDestination.PRICES, destinations[0])
        assertEquals("Precios", destinations[0].label)
        assertEquals(YupayDestination.ORDERS, destinations[1])
        assertEquals("Pedidos", destinations[1].label)
    }

    @Test
    fun `destination resolution updates accurately and defaults safely to Precios`() {
        assertEquals(YupayDestination.PRICES, YupayDestination.fromRoute("prices"))
        assertEquals(YupayDestination.ORDERS, YupayDestination.fromRoute("orders"))
        assertEquals(YupayDestination.PRICES, YupayDestination.fromRoute(null))
        assertEquals(YupayDestination.PRICES, YupayDestination.fromRoute("unknown"))
    }
}
