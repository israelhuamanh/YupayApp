# PHASE_4_REPORT.md — YupayApp

**Informe de finalización — Fase 4: Registro, historial y detalle de pedidos**

---

## 1. Resumen de implementación
Se completó la **Fase 4** sustituyendo el placeholder de **Pedidos** por el flujo completo de historial (`OrdersScreen`), creación de pedidos con importes manuales (`CreateOrderScreen`) y detalle histórico inmutable (`OrderDetailScreen`), respaldado por `InMemoryOrderRepository` sin modificar contratos de dominio ni alterar las Fases 1–3.

## 2. Archivos creados, modificados y eliminados
- **Creados:**
  - `app/src/main/java/com/yupay/app/domain/model/OrderValidationException.kt`
  - `app/src/main/java/com/yupay/app/data/repository/InMemoryOrderRepository.kt`
  - `app/src/main/java/com/yupay/app/feature/orders/presentation/OrdersUiState.kt`
  - `app/src/main/java/com/yupay/app/feature/orders/presentation/OrdersViewModel.kt`
  - `app/src/main/java/com/yupay/app/feature/orders/presentation/OrdersScreen.kt`
  - `app/src/main/java/com/yupay/app/feature/orders/presentation/CreateOrderScreen.kt`
  - `app/src/main/java/com/yupay/app/feature/orders/presentation/OrderDetailScreen.kt`
  - `app/src/test/java/com/yupay/app/data/repository/InMemoryOrderRepositoryTest.kt`
  - `app/src/test/java/com/yupay/app/feature/orders/presentation/OrdersViewModelTest.kt`
- **Modificados:**
  - `app/src/main/java/com/yupay/app/di/AppContainer.kt` (registro de `InMemoryOrderRepository` y `OrdersViewModel.Factory`)
  - `app/src/main/java/com/yupay/app/core/navigation/YupayNavHost.kt` (rutas `"orders/create"` y `"orders/{orderId}"`, manteniendo la navbar únicamente en los 2 destinos principales)
  - `app/src/main/java/com/yupay/app/MainActivity.kt` (inyección de `OrdersViewModel`)
- **Eliminados:**
  - `app/src/main/java/com/yupay/app/feature/orders/presentation/OrdersPlaceholderScreen.kt`

## 3. Arquitectura del repositorio y contratos
- `InMemoryOrderRepository` implementa el contrato existente `OrderRepository` sin cambios de firma.
- Reutiliza `WorkerRepository` y `ProductRepository` como fuentes únicas de verdad (sin duplicar listas).
- Protegido con `Mutex` para creación atómica (todo o nada), ordenación cronológica descendente (`createdAt DESC`), cálculo del total con `MoneyUtils.sum` (`BigDecimal`) y cero métodos de edición o eliminación.

## 4. Reglas de negocio y snapshots históricos
- **Importe manual independiente (`lineAmount`):** el precio de catálogo se muestra únicamente como referencia informativa; el trabajador ingresa manualmente el importe de cada línea (`S/ 0.00` válido; rechazo de negativos, `>2` decimales incluidos ceros finales y totales `> 9,999,999,999.99`).
- **Productos activos y sin duplicados:** solo se muestran y aceptan productos activos (`isActive = true`) identificados por `productId`.
- **Protección de borrador:** si un producto del borrador se desactiva mientras se edita, se conservan los importes escritos pero se bloquea el registro hasta retirarlo; si cambia el trabajador activo durante el borrador, se bloquea la confirmación hasta que el usuario confirme explícitamente continuar con el nuevo trabajador.
- **Snapshots inmutables:** `workerNameSnapshot`, `productNameSnapshot`, `unitSnapshot`, `lineAmount` y `totalAmount` se capturan al registrar y permanecen intactos ante futuras ediciones o desactivaciones.

## 5. Diseño de pantallas y navegación
- `OrdersScreen`: historial ordenado del más reciente al más antiguo con fecha/hora, trabajador, conteo de productos, total tabular (`S/`) y acceso directo a **Nuevo pedido**.
- `CreateOrderScreen` (`"orders/create"`): pantalla secundaria sin navbar flotante para que el resumen inferior y el botón **Registrar pedido** nunca queden cubiertos por la navbar o el teclado (`imePadding()`), con diálogo de confirmación y bloqueo contra doble envío.
- `OrderDetailScreen` (`"orders/{orderId}"`): vista de solo lectura basada exclusivamente en snapshots históricos, con estado seguro de pedido no encontrado.

## 6. Pruebas realizadas y resultados
Ejecución verificada: `./gradlew assembleDebug testDebugUnitTest` → **BUILD SUCCESSFUL**.
- `InMemoryOrderRepositoryTest`: cubre historial vacío, pedidos simples y múltiples, IDs únicos, orden descendente, rechazo atómico de pedidos vacíos/inactivos/inexistentes/duplicados/importes inválidos/desbordamiento de total, inmutabilidad explícita de snapshots de producto (`Papa` → `Papa amarilla`, cambio de precio/unidad y desactivación) y trabajador (`Rosa` → `Rosa María`), ausencia de edición/eliminación y concurrencia local.
- `OrdersViewModelTest`: cubre estado inicial, exclusión de inactivos, búsqueda, prevención de duplicados, importes manuales (`0.00` válido, `8.990` rechazado), cálculo exacto de total, confirmación y actualización del historial, protección de borrador ante desactivación, cambio de trabajador durante el borrador, detalle y pedido no encontrado.
- Todas las pruebas de Fases 1, 2 y 3 siguen en verde.

## 7. Commits realizados y publicación en GitHub (`origin/main`)

| Commit | Mensaje | Hash | Estado |
|---|---|---|---|
| 1 | `feat(pedidos): implementar repositorio provisional InMemoryOrderRepository` | `8f6a909` | Publicado en `origin/main` |
| 2 | `feat(pedidos): agregar estado y ViewModel de gestión de pedidos` | `824bb0d` | Publicado en `origin/main` |
| 3 | `feat(pedidos): implementar historial, creación y detalle histórico de pedidos` | `3620a5e` | Publicado en `origin/main` |
| 4 | `test(pedidos): agregar pruebas de InMemoryOrderRepository, OrdersViewModel y snapshots` | `c3e43fd` | Publicado en `origin/main` |

*(El commit final `docs(fase-4): documentar implementación y resultados` registra este informe y la actualización de `TECHNICAL_PLAN.md`.)*

## 8. Limitaciones y pendientes para Fase 5
- Tanto el catálogo de productos como el historial de pedidos son **provisionales en memoria** (se pierden al cerrar el proceso y no se sincronizan entre dispositivos).
- **Fase 5:** conectar Supabase (`migrations`, RLS, 4 RPCs `SECURITY DEFINER`, Auth anónima, `Supabase*Repository`, Realtime y pruebas `supabase test db` + concurrencia con 2 conexiones).
- Confirmación de alcance: **no** se implementó Supabase, Auth, Realtime, SQL, RPC, RLS ni Room en esta fase.
