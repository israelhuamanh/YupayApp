# PHASE_5_REPORT.md — YupayApp

**Informe de finalización — Fase 5: Integración completa con Supabase, seguridad SQL, autenticación anónima y sincronización Realtime**

---

## 1. Resumen de implementación
Se completó la **Fase 5** integrando YupayApp con el backend de Supabase (PostgreSQL + RLS + 4 RPCs `SECURITY DEFINER` + Auth anónima + Realtime) mediante migraciones versionadas en `supabase/`, pruebas SQL pgTAP y de concurrencia real en PostgreSQL, cliente Android `supabase-kt 3.9.0` + `ktor-client-okhttp 3.6.0`, DTOs/mapeadores sin `Double`/`Float`, DataSources, repositorios `Supabase*Repository`, `NetworkMonitor`, `RealtimeSyncManager` y cableado en `AppContainer` sin modificar contratos de dominio ni acoplar pantallas/ViewModels a Supabase.

> **Nota explícita de seguridad operativa:** **NO** se ejecutó `supabase db push` ni se modificó ningún proyecto Supabase remoto. Todas las pruebas SQL se ejecutaron contra una instancia local efímera de `supabase/postgres:15.8.1.060` en Docker, posteriormente eliminada.

---

## 2. Archivos creados y modificados

### Backend SQL y pruebas PostgreSQL (`supabase/`)
- **Creados:**
  - `supabase/config.toml` (configuración local con `enable_anonymous_sign_ins = true` y `[realtime] enabled = true`)
  - `supabase/migrations/202612070001_initial_schema.sql` (4 tablas `profiles`, `products`, `orders`, `order_items`, restricciones, índices, `ON DELETE RESTRICT`, `REVOKE`/`GRANT` por rol, RLS `SELECT`-only para `authenticated` y publicación idempotente `supabase_realtime`)
  - `supabase/migrations/202612070002_rpc_functions.sql` (4 RPCs `SECURITY DEFINER` con `SET search_path = ''`, guardia `auth.uid() IS NOT NULL`, validación monetaria estricta `pg_catalog.scale() <= 2`, validación controlada JSON/UUID y bloqueo determinista `SELECT ... FOR SHARE ORDER BY id`)
  - `supabase/tests/01_schema_and_rls.sql` (37 aserciones pgTAP sobre RLS, privilegios efectivos de `anon` y `authenticated`, `auth.uid() IS NULL` e inmutabilidad histórica)
  - `supabase/tests/02_rpc_workers_and_products.sql` (31 aserciones pgTAP sobre normalización/unicidad de perfiles, matriz monetaria completa y control optimista `UPDATED`/`CONFLICT`/`NOT_FOUND`)
  - `supabase/tests/03_rpc_orders_and_money.sql` (34 aserciones pgTAP sobre `create_order`, snapshots inmutables, validación JSON/UUID, matriz monetaria en números y strings JSON, y rollback atómico ante desbordamiento del total)
  - `supabase/tests/integration/test_order_deactivation_concurrency.sh` (prueba real de concurrencia con 2 conexiones independientes `psql`)

### Configuración Android, Red, DTOs, DataSources y Repositorios
- **Creados:**
  - `local.properties.example` (plantilla versionada para `SUPABASE_URL` y `SUPABASE_ANON_KEY`, sin secretos y sin `service_role`)
  - `app/src/main/java/com/yupay/app/core/network/SupabaseClientProvider.kt`
  - `app/src/main/java/com/yupay/app/core/network/NetworkMonitor.kt`
  - `app/src/main/java/com/yupay/app/core/network/SupabaseSessionCoordinator.kt`
  - `app/src/main/java/com/yupay/app/core/network/SupabaseErrorMapper.kt`
  - `app/src/main/java/com/yupay/app/data/models/SupabaseDtos.kt`
  - `app/src/main/java/com/yupay/app/data/models/SupabaseMappers.kt`
  - `app/src/main/java/com/yupay/app/data/remote/SupabaseAuthDataSource.kt`
  - `app/src/main/java/com/yupay/app/data/remote/SupabaseWorkerDataSource.kt`
  - `app/src/main/java/com/yupay/app/data/remote/SupabaseProductDataSource.kt`
  - `app/src/main/java/com/yupay/app/data/remote/SupabaseOrderDataSource.kt`
  - `app/src/main/java/com/yupay/app/data/repository/SupabaseWorkerRepository.kt`
  - `app/src/main/java/com/yupay/app/data/repository/SupabaseProductRepository.kt`
  - `app/src/main/java/com/yupay/app/data/repository/SupabaseOrderRepository.kt`
  - `app/src/main/java/com/yupay/app/data/repository/RealtimeSyncManager.kt`
  - `app/src/test/java/com/yupay/app/core/network/SupabaseSessionCoordinatorTest.kt`
  - `app/src/test/java/com/yupay/app/core/network/SupabaseErrorMapperTest.kt`
  - `app/src/test/java/com/yupay/app/data/models/SupabaseMappersTest.kt`
  - `app/src/test/java/com/yupay/app/data/repository/SupabaseRepositoriesTest.kt`
  - `app/src/test/java/com/yupay/app/feature/prices/presentation/RealtimeSyncViewModelTest.kt`
- **Modificados:**
  - `gradle/libs.versions.toml` (`supabase-bom:3.9.0`, `auth-kt`, `postgrest-kt`, `realtime-kt`, `ktor-client-okhttp:3.6.0`)
  - `app/build.gradle.kts` (`buildConfig = true`, lectura segura de `local.properties` con fallback vacío, dependencias Supabase/Ktor; intactos `compileSdk = 37`, `targetSdk = 36`, `minSdk = 26`, AGP `9.2.1`, Gradle `9.4.1`, Kotlin `2.4.21`, Compose BOM `2026.09.00`)
  - `app/src/main/AndroidManifest.xml` (`INTERNET`, `ACCESS_NETWORK_STATE`)
  - `app/src/main/java/com/yupay/app/di/AppContainer.kt` (inyección manual de repositorios Supabase, `SupabaseSessionCoordinator`, `NetworkMonitor` y `RealtimeSyncManager`; `InMemory*Repository` preservados para pruebas unitarias existentes)
  - `app/src/main/java/com/yupay/app/YupayApplication.kt` (arranque de `container.startSync()`)
  - `app/src/main/java/com/yupay/app/core/navigation/YupayNavHost.kt` y `MainActivity.kt` (banner discreto de `SyncStatus`: `Offline`, `Syncing`, `Error`)
  - `app/src/test/java/com/yupay/app/domain/ArchitectureBoundaryTest.kt` (verificación estática de ausencia de imports Supabase/Ktor/`data` en `domain` y `feature/*/presentation`)
  - `.gitignore` (agregado `.kotlin/`)
  - `TECHNICAL_PLAN.md` (reconciliación documental de `compileSdk = 37`, `targetSdk = 36` y `build-tools;36.0.0` ya instalados)

---

## 3. Seguridad SQL, RLS y RPCs `SECURITY DEFINER`
- **4 capas de autorización implementadas:**
  1. `REVOKE CREATE ON SCHEMA public FROM PUBLIC`; `REVOKE ALL` sobre las 4 tablas para `PUBLIC, anon`; `REVOKE INSERT, UPDATE, DELETE, TRUNCATE` y `GRANT SELECT` para `authenticated`.
  2. RLS habilitado en las 4 tablas con política única `FOR SELECT TO authenticated USING (auth.uid() IS NOT NULL)`.
  3. 4 RPCs `SECURITY DEFINER` con `SET search_path = ''`, referencias completamente cualificadas, `REVOKE ALL FROM PUBLIC, anon`, `GRANT EXECUTE TO authenticated` y guardia `auth.uid() IS NULL -> ERRCODE '42501'`.
  4. Publicación `supabase_realtime` con las 4 tablas para entrega autorizada bajo JWT `authenticated`.
- **Integridad monetaria estricta:** sin `pg_catalog.isfinite()` sobre `NUMERIC`; rechazo explícito de `NaN`, `Infinity`, `-Infinity`, `< 0`, `> 9999999999.99` y `pg_catalog.scale(val) > 2` (incluyendo ceros finales `10.990`, `10.9900`, `10.900`, `10.000`), tanto en parámetros directos como en números/strings JSON de `create_order`.
- **Integridad histórica:** `orders` y `order_items` sin permisos de `UPDATE`/`DELETE`/`TRUNCATE` para `anon`/`authenticated`, snapshots capturados exclusivamente en servidor y `ON DELETE RESTRICT` en todas las FKs.
- **Limitación estructural recordada:** la autenticación anónima con clave `SUPABASE_ANON_KEY` pública identifica la instalación técnica pero no autentica personas; el modelo es de confianza compartida entre quienes acceden a YupayApp. La clave `service_role` no existe en el proyecto Android.

---

## 4. Integración Android, Auth anónima y Realtime
- **Auth anónima serializada:** `SupabaseSessionCoordinator` protege el inicio de sesión con `Mutex` para que múltiples repositorios arrancando en paralelo no invoquen `signInAnonymously()` más de una vez.
- **Precisión monetaria:** los DTOs leen importes con `JsonPrimitive` y los convierten directamente a `BigDecimal` sin pasar jamás por `Double` ni `Float`; las RPCs reciben cadenas decimales canónicas (`setScale(2, RoundingMode.UNNECESSARY).toPlainString()`).
- **Concurrencia optimista y borradores:** `update_product_with_version` actualiza el caché local tanto en `UPDATED` como en `CONFLICT` (reflejando `current_product` del servidor); `PricesViewModel` conserva el borrador inline cuando llega un `UPDATE` Realtime sobre el mismo producto.
- **Pedidos seguros ante fallos ambiguos de red:** `SupabaseOrderRepository.createOrder` no realiza reintentos automáticos en timeouts/cortes de red e instruye revisar el historial antes de reintentar. Ante un `INSERT` Realtime en `orders`, recarga el pedido completo con sus `order_items`.
- **Resiliencia ante desconexión:** `AndroidNetworkMonitor` + `RealtimeSyncManager` reflejan `SyncStatus.Offline`, y al recuperar red re-autentican si es necesario, re-suscriben el canal Realtime y ejecutan `refresh()` sobre trabajadores, productos y pedidos.

---

## 5. Resultados de pruebas y verificaciones

### Ejecutadas y aprobadas (100% en verde)
1. **Pruebas SQL pgTAP en `supabase/postgres:15.8.1.060` local (102/102 aserciones `ok`):**
   - `supabase/tests/01_schema_and_rls.sql`: **37/37 PASS**
   - `supabase/tests/02_rpc_workers_and_products.sql`: **31/31 PASS**
   - `supabase/tests/03_rpc_orders_and_money.sql`: **34/34 PASS**
   - *(Hallazgo real detectado y corregido durante ejecución: `pg_catalog.unnest(a, b)` multi-arreglo fue reemplazado por la palabra clave SQL `unnest(a, b) WITH ORDINALITY` compatible con `SET search_path = ''`.)*
2. **Prueba real de concurrencia PostgreSQL con 2 conexiones independientes:**
   - `supabase/tests/integration/test_order_deactivation_concurrency.sh`: **PASS** (Conexión B observada en `wait_event_type = 'Lock'` sobre `FOR SHARE`, despertó tras `COMMIT` de desactivación de Conexión A, falló con `ERROR: Product is inactive` vía EPQ y dejó `0` filas en `order_items`).
3. **Compilación Android y pruebas unitarias JVM (`./gradlew assembleDebug testDebugUnitTest`):**
   - **BUILD SUCCESSFUL** — todas las pruebas de Fases 1–5 en verde (`SupabaseSessionCoordinatorTest`, `SupabaseMappersTest`, `SupabaseErrorMapperTest`, `SupabaseRepositoriesTest`, `RealtimeSyncViewModelTest`, `ArchitectureBoundaryTest` ampliado y suites previas).

### No ejecutadas por limitaciones de entorno (declaración explícita)
- **Despliegue remoto (`supabase db push`):** no ejecutado por restricción explícita de no modificar proyectos Supabase remotos sin aprobación del usuario.
- **Pruebas E2E en vivo con 2 dispositivos/emuladores físicos contra un proyecto Supabase real:** bloqueadas porque el entorno no dispone de `local.properties` con credenciales reales ni de 2 dispositivos/emuladores conectados. El código, la configuración y `local.properties.example` quedan listos para probar en cuanto se provean credenciales reales.

---

## 6. Commits realizados y publicación en GitHub (`origin/main`)

| Commit | Mensaje | Hash | Estado |
|---|---|---|---|
| 1 | `feat(base-datos): agregar migraciones iniciales, RLS, Realtime y RPCs SECURITY DEFINER` | `3ef8363` | Publicado en `origin/main` |
| 2 | `test(seguridad): agregar pruebas pgTAP de RLS, RPCs, dinero y concurrencia real` | `7ee14cd` | Publicado en `origin/main` |
| 3 | `feat(backend): configurar cliente Supabase, Auth anónima, NetworkMonitor y dependencias` | `d5fb5fc` | Publicado en `origin/main` |
| 4 | `feat(backend): implementar DTOs, mapeadores exactos y DataSources de Supabase` | `a9bca66` | Publicado en `origin/main` |
| 5 | `feat(realtime): implementar repositorios Supabase, RealtimeSyncManager y cableado en AppContainer` | `e44b309` | Publicado en `origin/main` |
| 6 | `test(backend): agregar pruebas de Auth, mapeadores, repositorios, Realtime y límites de arquitectura` | `ac742c9` | Publicado en `origin/main` |

*(El commit final `docs(fase-5): documentar integración Supabase y resultados` registra este informe y la reconciliación de `TECHNICAL_PLAN.md`.)*

---

## 7. Estado final y siguiente paso
La **Fase 5** queda completada y lista para revisión. **No se ha iniciado la Fase 6 (Auditoría final)** a la espera de revisión y autorización explícita del usuario.
