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
import java.io.File
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Verifies strict Clean Architecture boundaries:
 * 1. Domain models, repository contracts, and MoneyUtils remain free of Android, Compose, Supabase, and Ktor.
 * 2. Presentation layers (`feature/<name>/presentation`) never import Supabase, Ktor, or `data` packages.
 */
class ArchitectureBoundaryTest {

    @Test
    fun `domain classes and MoneyUtils have no Android, Compose, Supabase, or Ktor types`() {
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

        val forbiddenPrefixes = listOf(
            "android.",
            "androidx.compose.",
            "io.github.jan.supabase.",
            "io.supabase.",
            "io.ktor.",
        )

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

    @Test
    fun `presentation and domain source files never import Supabase, Ktor, or data layer`() {
        val mainJavaDir = listOf(
            File("src/main/java/com/yupay/app"),
            File("app/src/main/java/com/yupay/app"),
        ).firstOrNull { it.isDirectory }
            ?: error("Could not locate main source directory for architecture boundary scan")

        val forbiddenImports = listOf(
            "import io.github.jan.supabase.",
            "import io.supabase.",
            "import io.ktor.",
            "import com.yupay.app.data.",
            "import com.yupay.app.core.network.",
        )

        val checkedFiles = mainJavaDir.walkTopDown()
            .filter { it.isFile && it.extension == "kt" }
            .filter { file ->
                val normalizedPath = file.path.replace('\\', '/')
                normalizedPath.contains("/domain/") || normalizedPath.contains("/feature/")
            }
            .toList()

        assertTrue("Expected domain and feature presentation files to scan", checkedFiles.isNotEmpty())

        checkedFiles.forEach { file ->
            val imports = file.readLines().filter { it.trimStart().startsWith("import ") }
            imports.forEach { importLine ->
                forbiddenImports.forEach { forbidden ->
                    assertFalse(
                        "File ${file.path} illegally has '$importLine'",
                        importLine.trimStart().startsWith(forbidden),
                    )
                }
            }
        }
    }
}
