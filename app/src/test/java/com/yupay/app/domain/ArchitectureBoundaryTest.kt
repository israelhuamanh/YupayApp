package com.yupay.app.domain

import com.yupay.app.core.utils.MoneyUtils
import com.yupay.app.domain.model.Order
import com.yupay.app.domain.model.OrderItem
import com.yupay.app.domain.model.Product
import com.yupay.app.domain.model.ProductUnit
import com.yupay.app.domain.model.ProductUpdateResult
import com.yupay.app.domain.model.SyncStatus
import com.yupay.app.domain.model.Worker
import com.yupay.app.domain.repository.OrderRepository
import com.yupay.app.domain.repository.ProductRepository
import com.yupay.app.domain.repository.WorkerRepository
import org.junit.Assert.assertFalse
import org.junit.Test

/**
 * Verifies that domain models, repository contracts, and MoneyUtils remain free of
 * Android SDK, Jetpack Compose, and Supabase dependencies.
 */
class ArchitectureBoundaryTest {

    @Test
    fun `domain classes and MoneyUtils have no Android or Compose field or method types`() {
        val pureClasses = listOf(
            Worker::class.java,
            Product::class.java,
            ProductUnit::class.java,
            Order::class.java,
            OrderItem::class.java,
            ProductUpdateResult::class.java,
            SyncStatus::class.java,
            WorkerRepository::class.java,
            ProductRepository::class.java,
            OrderRepository::class.java,
            MoneyUtils::class.java,
        )

        val forbiddenPrefixes = listOf("android.", "androidx.compose.", "io.github.jan.supabase.", "io.supabase.")

        pureClasses.forEach { clazz ->
            val referencedTypes = buildList {
                clazz.declaredFields.forEach { add(it.type.name) }
                clazz.declaredMethods.forEach { method ->
                    add(method.returnType.name)
                    method.parameterTypes.forEach { add(it.name) }
                }
            }

            referencedTypes.forEach { typeName ->
                forbiddenPrefixes.forEach { prefix ->
                    assertFalse(
                        "Class ${clazz.name} illegally references $typeName",
                        typeName.startsWith(prefix),
                    )
                }
            }
        }
    }
}
