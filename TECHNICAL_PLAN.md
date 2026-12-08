# TECHNICAL_PLAN.md — YupayApp

**Documento técnico maestro: auditoría integral, arquitectura, modelo de datos, seguridad, concurrencia y plan de implementación**

- **Proyecto:** YupayApp (`com.yupay.app`)
- **Fecha de auditoría y verificación de fuentes:** 2026-12-07
- **Alcance:** Base técnica completa para ejecutar las Fases 1 a 6 sin contradicciones ni supuestos no verificados.

---

# 1. STACK TECNOLÓGICO Y VERSIONES VERIFICADAS

| Componente | Coordenada / Versión | Estado | Justificación |
|---|---|---|---|
| **JDK** | OpenJDK `21.0.13` (mínimo `17`) | Verificado en entorno | Compatible con Gradle 9.4.1 y AGP 9.2.1 |
| **Gradle Wrapper** | `9.4.1` | Verificado (doc oficial) | Versión mínima y predeterminada exigida por AGP `9.2.x` |
| **Android Gradle Plugin (AGP)** | `9.2.1` | Verificado (doc oficial + `supabase-kt 3.9.0`) | Soporta `compileSdk = 36` (máx. API `37.0`) y **built-in Kotlin** |
| **Kotlin (Built-in + Plugins)** | `2.4.21` | Verificado (`supabase-kt 3.9.0` + AGP 9.x) | Alineado con `supabase-kt 3.9.0`; sin `kotlin-android` |
| **Android SDK (`compileSdk`/`targetSdk`)** | `36` | Verificado en entorno | Instalado en `/opt/android-sdk/platforms/android-36` |
| **Android SDK (`minSdk`)** | `26` (Android 8.0) | Definido | Requisito nativo de `supabase-kt` sin *core library desugaring* |
| **Android SDK Build Tools** | `36.0.0` | **Pendiente de instalar** | Mínimo requerido por AGP `9.2.1`; actualmente solo hay `33.0.2`, `34.0.0`, `35.0.0` |
| **Jetpack Compose BOM** | `androidx.compose:compose-bom:2026.09.00` | Verificado y justificado | **Decisión temporal:** `2026.12.00` está publicada, pero requiere `compileSdk = 37` y el entorno solo tiene instalado SDK `36` (ver Sección 2.1) |
| **Activity Compose** | `androidx.activity:activity-compose:1.13.0` | Verificado (doc oficial) | Soporte `enableEdgeToEdge()` |
| **Navigation Compose** | `androidx.navigation:navigation-compose:2.10.2` | Verificado (doc oficial) | Estable con *predictive back* |
| **Lifecycle Compose** | `androidx.lifecycle:lifecycle-runtime-compose:2.11.0` y `lifecycle-viewmodel-compose:2.11.0` | Verificado (doc oficial) | `collectAsStateWithLifecycle()` y `viewModel()` |
| **Coroutines** | `org.jetbrains.kotlinx:kotlinx-coroutines-android:1.11.0` | Verificado (`supabase-kt 3.9.0`) | Concurrencia estructurada y `StateFlow` |
| **Serialization** | `org.jetbrains.kotlinx:kotlinx-serialization-json:1.11.0` | Verificado (`supabase-kt 3.9.0`) | DTOs Postgrest/Realtime/RPC y rutas |
| **DataStore Preferences** | `androidx.datastore:datastore-preferences:1.3.0` | Verificado (doc oficial) | Persistencia local del trabajador seleccionado |
| **Supabase Kotlin SDK** | `io.github.jan-tennert.supabase:bom:3.9.0` (`auth-kt`, `postgrest-kt`, `realtime-kt`) | Verificado (GitHub Releases) | Última estable (`4.0.0-alpha-1` bajo `io.supabase` sigue en alpha) |
| **Ktor Client Engine** | `io.ktor:ktor-client-okhttp:3.6.0` | Verificado (`supabase-kt 3.9.0` `libs.versions.toml`) | Versión exacta de `supabase-kt 3.9.0`; soporta HTTP + WebSockets |

---

# 2. COMPATIBILIDAD DE DEPENDENCIAS

## 2.1. Evaluación de Compose BOM: `2026.12.00` vs. `2026.09.00`
- **Comprobación oficial (2026-12-07):** `androidx.compose:compose-bom:2026.12.00` **sí está publicada** (4 de diciembre de 2026) y actualiza las bibliotecas Compose a la línea estable más reciente. La documentación oficial de Jetpack Compose indica el requisito de **`compileSdk = 37`** desde Compose 1.12+, y **AGP `9.2.1` sí admite hasta API `37.0`**.
- **Motivo real de mantener temporalmente `2026.09.00`:** El entorno de desarrollo verificado dispone actualmente hasta **`android-36`** (`platforms;android-36`), sin SDK `android-37` instalado.
- **Decisión técnica fundamentada:** Mantener temporalmente **`androidx.compose:compose-bom:2026.09.00`** mientras el proyecto compile con `compileSdk = 36`. Cuando se instale Android SDK `37`, se podrá actualizar directamente a `androidx.compose:compose-bom:2026.12.00` manteniendo `AGP 9.2.1` (sin necesidad de migrar a AGP 9.4+).

## 2.2. Reglas de AGP `9.2.1` y Built-in Kotlin
- AGP `9.0+` habilita **built-in Kotlin** por defecto:
  - **No aplicar** `org.jetbrains.kotlin.android` (`kotlin-android`) en `app/build.gradle.kts` (provoca error de compilación).
  - Declarar únicamente `org.jetbrains.kotlin.plugin.compose` y `org.jetbrains.kotlin.plugin.serialization` en versión **`2.4.21`**, lo que alinea automáticamente el Kotlin Gradle Plugin (KGP) de built-in Kotlin a `2.4.21` (cumpliendo el mínimo `2.2.10` de AGP 9.2 y alineándose con `supabase-kt 3.9.0`).
  - Utilizar `kotlin { compilerOptions { ... } }` en lugar del bloque eliminado `android { kotlinOptions { ... } }`.

## 2.3. Compatibilidad `supabase-kt 3.9.0` + `Ktor 3.6.0`
- Se inspeccionó `gradle/libs.versions.toml` en el tag `3.9.0` de `supabase-community/supabase-kt`: usa exactamente `ktor = "3.6.0"`, `kotlin = "2.4.21"`, `coroutines = "1.11.0"` y `serialization = "1.11.0"`.
- Se elige el motor **`ktor-client-okhttp:3.6.0`** (no `ktor-client-android`), porque `realtime-kt` requiere WebSockets y OkHttp ofrece soporte completo y maduro de HTTP/2 + WebSockets en Android.

---

# 3. ARQUITECTURA ANDROID

YupayApp adopta **MVVM + Clean Architecture pragmática** con inyección manual mediante **`AppContainer`** en `YupayApplication`:
- **Por qué pragmática:** El dominio tiene 3 agregados acotados (`WorkerProfile`, `Product`, `Order`) y 2 destinos principales. Introducir Hilt/Dagger/Koin, módulos Gradle separados o casos de uso vacíos que solo reenvían llamadas añadiría sobrecarga de compilación y código repetitivo sin beneficio funcional.
- **Regla de dependencia estricta:** `feature/*/presentation` → `domain` ← `data`. La capa de presentación **nunca** importa clases de `data` ni del SDK de Supabase.
- **Estado reactivo unidireccional (UDF):** Los `ViewModels` exponen un único `StateFlow<*UiState>` inmutable (observado en Compose con `collectAsStateWithLifecycle()`) y reciben eventos explícitos de usuario, ejecutando operaciones asíncronas en `viewModelScope`.

---

# 4. ESTRUCTURA DE PAQUETES (`com.yupay.app`)

```text
app/src/main/java/com/yupay/app/
├── YupayApplication.kt          # Inicializa AppContainer y ciclo de vida de sesión/red
├── MainActivity.kt              # enableEdgeToEdge(), YupayTheme, punto de entrada Compose
├── core/
│   ├── design/                  # Color, Type, Shape, Spacing, Theme (Fresh Market — Minimal Editorial)
│   ├── components/              # YupayFloatingNavBar, YupayBottomScrim, YupayIcons, StatusBanner, MoneyInputField, ConflictDialog
│   ├── navigation/              # Rutas tipadas (Precios, Pedidos, CrearPedido, DetallePedido, SeleccionTrabajador) y NavHost
│   ├── network/                 # SupabaseClientProvider, NetworkMonitor (ConnectivityManager), SyncConnectionState
│   └── utils/                   # MoneyParser/Formatter (BigDecimal PEN S/), DateTimeFormatter
├── data/
│   ├── local/                   # WorkerPreferencesDataStore (DataStore<Preferences>)
│   ├── models/                  # DTOs @Serializable y mapeadores DTO <-> Domain
│   ├── remote/                  # SupabaseAuthDataSource, SupabaseWorkerDataSource, SupabaseProductDataSource, SupabaseOrderDataSource
│   └── repository/              # InMemory*Repository (Fases 2-4) y Supabase*Repository (Fase 5)
├── domain/
│   ├── model/                   # WorkerProfile, Product, ProductUnit, Order, OrderItem, OrderLineDraft, ProductUpdateResult, SyncState
│   ├── repository/              # WorkerRepository, ProductRepository, OrderRepository
│   └── usecase/                 # Solo reglas compuestas: ValidateMoneyAmountUseCase, BuildOrderDraftUseCase, ResolvePriceConflictUseCase
└── feature/
    ├── workers/presentation/    # WorkerSelectionScreen, WorkerSwitchSheet, WorkersViewModel, WorkersUiState
    ├── prices/presentation/     # PricesScreen, ProductEditorSheet, PricesViewModel, PricesUiState
    └── orders/presentation/     # OrdersScreen, CreateOrderScreen, OrderDetailScreen, OrdersViewModel, OrdersUiState
```

**Validación de no duplicación:**
- `core/components` contiene exclusivamente componentes transversales reutilizados por más de una feature (navbar, scrim, banners de estado, campo monetario). Los componentes específicos de una pantalla permanecen privados/internos dentro de `feature/<nombre>/presentation`.
- `domain/usecase` se limita estrictamente a reglas con validación o composición real; lecturas simples van del `ViewModel` al contrato `domain/repository`.

---

# 5. RESPONSABILIDADES POR CAPA

| Capa | Responsabilidades | Prohibiciones |
|---|---|---|
| **Presentation (`feature/*/presentation`, `core/components`, `core/navigation`)** | Renderizar `UiState` en Compose, emitir eventos de usuario al `ViewModel`, gestionar foco/teclado/animaciones, mostrar estados `Loading`/`Success`/`Empty`/`Error`/`Offline`/`Syncing`/`UpdateConflict`. | Acceder a Supabase, Postgrest, DataStore, DTOs o lógica SQL. |
| **Domain (`domain/model`, `domain/repository`, `domain/usecase`)** | Modelos puros Kotlin (`BigDecimal`, UUID, timestamps), contratos `interface` de repositorios, validaciones monetarias y de borrador de pedido, tipos sellados de resultado (`Success`, `Conflict`, `ValidationError`, `NetworkError`). | Depender de Android UI, Compose, Supabase SDK o serialización JSON. |
| **Data (`data/local`, `data/remote`, `data/models`, `data/repository`)** | Serialización DTO, llamadas RPC/SELECT a Supabase, gestión de sesión anónima, suscripción Realtime, persistencia en DataStore, caché reactiva en `MutableStateFlow` y traducción de errores a tipos de dominio. | Contener lógica de navegación o estado de formularios UI. |

---

# 6. MODELO DE DATOS POSTGRESQL

Todas las tablas residen en `public` con claves primarias UUID generadas en servidor (`pg_catalog.gen_random_uuid()`), marcas de tiempo `timestamptz` en UTC y claves foráneas con **`ON DELETE RESTRICT`** (prohibido `ON DELETE CASCADE` sobre datos históricos).

## 6.1. `public.profiles` (catálogo compartido de trabajadores)
```sql
CREATE TABLE public.profiles (
    id                   uuid PRIMARY KEY DEFAULT pg_catalog.gen_random_uuid(),
    display_name         text NOT NULL,
    created_at           timestamptz NOT NULL DEFAULT pg_catalog.now(),
    created_by_device_id uuid NULL,
    CONSTRAINT profiles_display_name_len_chk
        CHECK (pg_catalog.char_length(pg_catalog.btrim(display_name)) BETWEEN 2 AND 60)
);

CREATE UNIQUE INDEX profiles_display_name_norm_uq
    ON public.profiles (pg_catalog.lower(pg_catalog.btrim(pg_catalog.regexp_replace(display_name, '\s+', ' ', 'g'))));
```
- **Relación con Supabase Auth:** `profiles.id` es el identificador operativo del trabajador (declarado), completamente independiente de `auth.uid()` (identidad técnica de instalación). `created_by_device_id` registra opcionalmente el `auth.uid()` que creó el perfil, sin acoplar el perfil a un único dispositivo ni permitir un único perfil por dispositivo.

## 6.2. `public.products`
```sql
CREATE TABLE public.products (
    id                   uuid PRIMARY KEY DEFAULT pg_catalog.gen_random_uuid(),
    name                 text NOT NULL,
    price                numeric(12,2) NOT NULL,
    unit                 text NOT NULL,
    is_active            boolean NOT NULL DEFAULT true,
    version              bigint NOT NULL DEFAULT 1,
    created_at           timestamptz NOT NULL DEFAULT pg_catalog.now(),
    updated_at           timestamptz NOT NULL DEFAULT pg_catalog.now(),
    updated_by_worker_id uuid NOT NULL REFERENCES public.profiles(id) ON DELETE RESTRICT,
    CONSTRAINT products_name_len_chk
        CHECK (pg_catalog.char_length(pg_catalog.btrim(name)) BETWEEN 1 AND 120),
    CONSTRAINT products_unit_chk
        CHECK (unit IN ('kg', 'und')),
    CONSTRAINT products_price_valid_chk
        CHECK (price <> 'NaN'::numeric AND price >= 0 AND price <= 9999999999.99),
    CONSTRAINT products_version_chk
        CHECK (version >= 1)
);

CREATE INDEX products_active_name_idx ON public.products (is_active, name);
```

## 6.3. `public.orders`
```sql
CREATE TABLE public.orders (
    id                   uuid PRIMARY KEY DEFAULT pg_catalog.gen_random_uuid(),
    worker_id            uuid NOT NULL REFERENCES public.profiles(id) ON DELETE RESTRICT,
    worker_name_snapshot text NOT NULL,
    total_amount         numeric(12,2) NOT NULL,
    status               text NOT NULL DEFAULT 'registered',
    created_at           timestamptz NOT NULL DEFAULT pg_catalog.now(),
    CONSTRAINT orders_worker_name_len_chk
        CHECK (pg_catalog.char_length(pg_catalog.btrim(worker_name_snapshot)) BETWEEN 2 AND 60),
    CONSTRAINT orders_total_valid_chk
        CHECK (total_amount <> 'NaN'::numeric AND total_amount >= 0 AND total_amount <= 9999999999.99),
    CONSTRAINT orders_status_chk
        CHECK (status IN ('registered'))
);

CREATE INDEX orders_created_at_desc_idx ON public.orders (created_at DESC);
```

## 6.4. `public.order_items`
```sql
CREATE TABLE public.order_items (
    id                    uuid PRIMARY KEY DEFAULT pg_catalog.gen_random_uuid(),
    order_id              uuid NOT NULL REFERENCES public.orders(id) ON DELETE RESTRICT,
    product_id            uuid NOT NULL REFERENCES public.products(id) ON DELETE RESTRICT,
    product_name_snapshot text NOT NULL,
    unit_snapshot         text NOT NULL,
    line_amount           numeric(12,2) NOT NULL,
    created_at            timestamptz NOT NULL DEFAULT pg_catalog.now(),
    CONSTRAINT order_items_name_len_chk
        CHECK (pg_catalog.char_length(pg_catalog.btrim(product_name_snapshot)) BETWEEN 1 AND 120),
    CONSTRAINT order_items_unit_chk
        CHECK (unit_snapshot IN ('kg', 'und')),
    CONSTRAINT order_items_line_amount_valid_chk
        CHECK (line_amount <> 'NaN'::numeric AND line_amount >= 0 AND line_amount <= 9999999999.99),
    CONSTRAINT order_items_order_product_uq
        UNIQUE (order_id, product_id)
);

CREATE INDEX order_items_order_id_idx ON public.order_items (order_id);
```

---

# 7. ESTRATEGIA DE REPOSITORIOS

### Contratos de dominio (`domain/repository`)
- `WorkerRepository`: observa catálogo de trabajadores (`Flow<List<WorkerProfile>>`), observa trabajador seleccionado (`Flow<WorkerProfile?>`), selecciona trabajador localmente, crea trabajador (`createWorker(name)`).
- `ProductRepository`: observa productos (`Flow<List<Product>>`), crea producto, actualiza producto/precio con control optimista (`updateProduct(id, expectedVersion, ...): ProductUpdateResult`), desactiva/reactiva vía `updateProduct`, fuerza recarga (`refresh()`).
- `OrderRepository`: observa historial de pedidos (`Flow<List<Order>>`), obtiene detalle por `orderId`, registra pedido atómicamente (`createOrder(workerId, items)`), fuerza recarga (`refresh()`).

### Sustitución sin reescritura entre Fases 2–4 y Fase 5
- **Fases 2, 3 y 4:** `AppContainer` provee `InMemoryWorkerRepository` (respaldado por `WorkerPreferencesDataStore` real), `InMemoryProductRepository` y `InMemoryOrderRepository`. Estas implementaciones replican exactamente las mismas reglas de negocio (normalización de nombres, validación monetaria estricta sin redondeo silencioso, incremento y chequeo de `version`, bloqueo de inactivos en pedidos, snapshots inmutables y suma exacta `BigDecimal`).
- **Fase 5:** `AppContainer` intercambia exclusivamente la instanciación hacia `SupabaseWorkerRepository`, `SupabaseProductRepository` y `SupabaseOrderRepository`. Las pantallas y `ViewModels` no cambian ni una línea porque solo dependen de las interfaces de `domain/repository`.

---

# 8. PERSISTENCIA LOCAL (`DataStore`)

`WorkerPreferencesDataStore` (`androidx.datastore:datastore-preferences:1.3.0`) almacena exclusivamente la selección operativa local del trabajador:
- **Claves guardadas:** `selected_worker_id: String` (UUID) y `selected_worker_name: String` (último nombre conocido para mostrar inmediatamente al arrancar mientras sincroniza).
- **Recuperación al iniciar:** Al arrancar la app, se lee el `Flow<SelectedWorker?>` desde DataStore. Si existe un `selected_worker_id`, se abre directamente el destino **Precios**; si es `null`, se muestra `WorkerSelectionScreen`.
- **Cambio de trabajador:** El usuario abre la hoja de cambio de trabajador (accesible desde la barra superior de Precios/Pedidos), elige otro nombre o crea uno nuevo, y DataStore actualiza las claves atómicamente.
- **Si el perfil deja de estar disponible:** Al sincronizar con el catálogo remoto (`profiles`), si `selected_worker_id` ya no existiera en el servidor (caso anómalo, ya que no hay borrado desde la app), se limpia la preferencia local y se redirige con aviso claro a `WorkerSelectionScreen` para elegir nuevamente sin bloquear la app.
- **Al reinstalar la aplicación:** DataStore se borra con los datos locales de la app; al abrirla tras reinstalar, se genera una nueva sesión anónima técnica de Supabase y se muestra `WorkerSelectionScreen` para elegir o crear el nombre en el catálogo compartido intacto.
- **Separación estricta:** DataStore nunca guarda tokens ni `auth.uid()` de Supabase (gestionados internamente por `auth-kt`).

---

# 9. VALIDACIONES MONETARIAS (ANDROID Y POSTGRESQL)

## 9.1. Corrección crítica sobre `NUMERIC` en PostgreSQL
- **`pg_catalog.isfinite(val)` NO existe para el tipo `NUMERIC` en PostgreSQL** (solo existe para tipos de fecha/hora e intervalos). Queda **eliminada**.
- Según la documentación oficial de PostgreSQL (*Section 8.1.2 — Arbitrary Precision Numbers*):
  - El tipo `numeric` acepta valores especiales `'NaN'`, `'Infinity'` y `'-Infinity'`.
  - Para permitir ordenamiento e índices B-Tree, PostgreSQL trata `'NaN'::numeric` como **igual a `'NaN'::numeric`** y **mayor que todos los valores no-NaN (incluido `'Infinity'::numeric`)**.
  - Un `Infinity` no puede almacenarse en una columna `NUMERIC(12,2)` (falla por desbordamiento), pero **`'NaN'` sí puede almacenarse** en `NUMERIC(12,2)` si no existe una restricción `CHECK` que lo rechace.
  - Además, al insertar un `numeric` con más de 2 decimales (p. ej. `10.999`) directamente en una columna `NUMERIC(12,2)`, **PostgreSQL lo redondea silenciosamente a `11.00`**.

## 9.2. Regla única y consistente (Android + PostgreSQL)
1. **Tipo exacto:** `BigDecimal` en Kotlin; `NUMERIC(12,2)` en tablas PostgreSQL; parámetro `numeric` sin restricción de escala en las RPCs (para validar antes de cualquier coerción de columna).
2. **Prohibido `Float` y `Double`** en todo el flujo de dinero.
3. **Máximo 2 posiciones decimales, incluso con ceros finales (`10.990`, `10.9900`, `10.900`, `10.000`):** Cualquier entrada con más de 2 posiciones decimales se rechaza tanto en Kotlin como en PostgreSQL, sin redondeo ni recorte silencioso. `RoundingMode.HALF_UP` **no** se aplica a entradas de usuario ni a sumas; únicamente se usaría si en el futuro existiera una operación legítima que requiera redondeo explícito.
4. **Rango exacto:** mínimo `0.00`, máximo `9999999999.99`.

### Validación exacta en PostgreSQL (en `create_product`, `update_product_with_version`, `create_order`)
```sql
IF p_val IS NULL
   OR p_val = 'NaN'::numeric
   OR p_val = 'Infinity'::numeric
   OR p_val = '-Infinity'::numeric
   OR p_val < 0
   OR p_val > 9999999999.99
   OR pg_catalog.scale(p_val) > 2
THEN
    RAISE EXCEPTION 'Invalid monetary amount: %', p_val
        USING ERRCODE = '22023';
END IF;
```
- **Por qué `pg_catalog.scale(p_val) > 2` (y no solo `p_val <> trunc(p_val, 2)`):**
  - En PostgreSQL, un parámetro `numeric` sin restricción de escala preserva la escala declarada de entrada (incluyendo ceros finales): `pg_catalog.scale(10.990::numeric)` devuelve `3`, `pg_catalog.scale(10.000::numeric)` devuelve `3` y `pg_catalog.scale(10.9900::numeric)` devuelve `4`.
  - Con `p_val <> trunc(p_val, 2)`, valores como `10.990` o `10.000` pasarían inadvertidos porque `10.990 = 10.99` numéricamente. En cambio, `pg_catalog.scale(p_val) > 2` rechaza **tanto** `10.999` **como** `10.990`, `10.9900`, `10.900` y `10.000`, logrando paridad exacta con la regex de Kotlin.
  - Asimismo, `jsonb` preserva internamente el tipo `numeric` con su escala original cuando el cliente envía números JSON (p. ej. `{"line_amount": 10.990}` → `pg_catalog.scale((elem->'line_amount')::numeric)` = `3`), y cuando se envía como string JSON se valida además el formato estricto `^\d{1,10}(\.\d{1,2})?$` antes del cast a `numeric`.
  - `p_val = 'NaN'::numeric`, `'Infinity'::numeric`, `'-Infinity'::numeric` y los límites `0..9999999999.99` rechazan todos los valores especiales y fuera de rango.

### Validación equivalente en Kotlin (`MoneyUtils`)
- Regex de entrada estricta: `^\d{1,10}(\.\d{1,2})?$` (tras `trim()`).
- Rechaza `""`, `"-0.01"`, `"NaN"`, `"Infinity"`, `"-Infinity"`, `"10.999"`, `"10.990"`, `"10.9900"`, `"10.900"`, `"10.000"`, `"10000000000"`.
- Parsea con `BigDecimal(input)`: verifica `parsed.scale() <= 2` y luego normaliza a 2 decimales únicamente para representación/almacenamiento con `parsed.setScale(2, RoundingMode.UNNECESSARY)`.
- Verifica `amount >= BigDecimal.ZERO && amount <= MAX_AMOUNT` (`BigDecimal("9999999999.99")`).
- Suma de totales: `items.fold(BigDecimal.ZERO) { acc, item -> acc.add(item.lineAmount) }`, verificando también que el total resultante no exceda `MAX_AMOUNT`.

## 9.3. Matriz obligatoria de pruebas monetarias (Kotlin, RPC directas y valores JSON en `create_order`)

| Entrada | Resultado esperado | Motivo |
|---|---|---|
| `NaN` | **Rechazar** | Valor especial no finito |
| `Infinity` | **Rechazar** | Valor especial no finito |
| `-Infinity` | **Rechazar** | Valor especial no finito |
| `-0.01` | **Rechazar** | Menor que `0.00` |
| `0.00` | **Aceptar** | Límite inferior válido |
| `10.99` | **Aceptar** | Escala válida de 2 decimales |
| `10.999` | **Rechazar** | Más de 2 posiciones decimales (sin redondeo silencioso) |
| `10.990` | **Rechazar** | Más de 2 posiciones decimales (ceros finales, `scale = 3`) |
| `10.9900` | **Rechazar** | Más de 2 posiciones decimales (ceros finales, `scale = 4`) |
| `10.900` | **Rechazar** | Más de 2 posiciones decimales (ceros finales, `scale = 3`) |
| `10.000` | **Rechazar** | Más de 2 posiciones decimales (ceros finales, `scale = 3`) |
| `9999999999.99` | **Aceptar** | Límite superior exacto de `NUMERIC(12,2)` |
| `10000000000` | **Rechazar** | Excede precisión `NUMERIC(12,2)` |
| Suma de líneas `> 9999999999.99` (ej. dos líneas de `6000000000.00`) | **Rechazar (rollback atómico)** | Total excede `NUMERIC(12,2)`; cero filas insertadas en `orders` ni `order_items` |

---

# 10. SUPABASE AUTH (AUTENTICACIÓN ANÓNIMA Y LIMITACIONES REALES)

- Al arrancar la app sin sesión válida, `SupabaseAuthDataSource` ejecuta `auth.signInAnonymously()` obteniendo un JWT de rol `authenticated` con `auth.uid()`.
- **Lo que SÍ aporta:** identidad técnica por instalación/sesión, cumplimiento del requisito de no pedir correo/contraseña, habilitación de RLS y Realtime para `authenticated` manteniendo bloqueado al rol `anon`.
- **Limitaciones de seguridad reales (declaración explícita):**
  1. La sesión anónima identifica una sesión/dispositivo, **no** a una persona verificable ni prueba que el trabajador sea quien afirma ser.
  2. La clave pública `SUPABASE_ANON_KEY` reside en el APK; cualquier tercero con capacidad de crear una sesión anónima obtiene el rol `authenticated` con `auth.uid() IS NOT NULL`.
  3. Por tanto, bajo el modelo de acceso compartido acordado, **un tercero que cree una sesión anónima podría consultar `profiles`, `products`, `orders` y `order_items`, y ejecutar las RPCs permitidas a `authenticated`**.
  4. **Conclusión:** El modelo acordado es un **sistema de confianza compartida entre quienes tienen acceso a YupayApp**, no un sistema de autenticación personal ni de privacidad individual. Medidas como CAPTCHA o *rate limiting* mitigan abuso automatizado, pero no convierten la autenticación anónima en autenticación personal.
  5. **Never-list:** La clave `service_role` **jamás** se incluye en el código, recursos ni `BuildConfig` de Android.

> **Alternativa opcional pendiente de aprobación (fuera del alcance actual):** Si en el futuro se desea impedir que terceros externos con la clave `anon` lean o modifiquen datos del negocio sin introducir correo/contraseña por usuario, se podría incorporar un código/invitación compartida de negocio verificado en una Edge Function o tabla de dispositivos autorizados. Esto se deja registrado como **decisión opcional pendiente de aprobación del usuario**; no se implementa en el alcance actual porque alteraría el flujo de primer uso acordado.

---

# 11. SEGURIDAD SQL, PRIVILEGIOS Y RLS

Se diferencian explícitamente las **4 capas de autorización** en Supabase/PostgreSQL:

| Capa | Configuración en YupayApp |
|---|---|
| **1. Privilegios de esquema y tabla (SQL `GRANT`/`REVOKE`)** | `REVOKE CREATE ON SCHEMA public FROM PUBLIC;`<br>`REVOKE ALL ON public.profiles, public.products, public.orders, public.order_items FROM PUBLIC, anon;`<br>`REVOKE INSERT, UPDATE, DELETE, TRUNCATE ON public.profiles, public.products, public.orders, public.order_items FROM authenticated;`<br>`GRANT SELECT ON public.profiles, public.products, public.orders, public.order_items TO authenticated;` |
| **2. Políticas RLS (`ENABLE ROW LEVEL SECURITY`)** | Activado en las 4 tablas. Política única por tabla: `CREATE POLICY "<tabla>_select_authenticated" ON public.<tabla> FOR SELECT TO authenticated USING (auth.uid() IS NOT NULL);`. Ninguna política `INSERT`/`UPDATE`/`DELETE` en tablas. |
| **3. Permisos de ejecución de funciones (`EXECUTE`)** | `REVOKE ALL ON FUNCTION public.<rpc>(...) FROM PUBLIC, anon;`<br>`GRANT EXECUTE ON FUNCTION public.<rpc>(...) TO authenticated;` |
| **4. Autorización de Realtime** | Tablas añadidas a `supabase_realtime` + `GRANT SELECT` + política RLS `SELECT` para `authenticated` (ver Sección 15). |

**Matriz de permisos efectivos verificables:**

| Objeto | Rol `anon` | Rol `authenticated` |
|---|---|---|
| `public.profiles` (`SELECT` / `INSERT` / `UPDATE` / `DELETE`) | Denegado / Denegado / Denegado / Denegado | **Permitido** / Denegado / Denegado / Denegado |
| `public.products` (`SELECT` / `INSERT` / `UPDATE` / `DELETE`) | Denegado / Denegado / Denegado / Denegado | **Permitido** / Denegado / Denegado / Denegado |
| `public.orders` (`SELECT` / `INSERT` / `UPDATE` / `DELETE`) | Denegado / Denegado / Denegado / Denegado | **Permitido** / Denegado / Denegado / Denegado |
| `public.order_items` (`SELECT` / `INSERT` / `UPDATE` / `DELETE`) | Denegado / Denegado / Denegado / Denegado | **Permitido** / Denegado / Denegado / Denegado |
| 4 RPCs (`EXECUTE`) | **Denegado** | **Permitido** (con validación `auth.uid() IS NOT NULL`) |

---

# 12. FUNCIONES RPC (`SECURITY DEFINER`)

**Por qué `SECURITY DEFINER`:** Al estar revocados `INSERT`, `UPDATE` y `DELETE` directos para `authenticated` sobre las 4 tablas, una función `SECURITY INVOKER` fallaría al escribir. El uso de `SECURITY DEFINER` (propietario: rol de migraciones `postgres`) permite que las tablas permanezcan cerradas a escritura directa mientras las RPCs imponen el 100% de las reglas de negocio en servidor.

**Controles obligatorios en las 4 RPCs:**
- `SECURITY DEFINER` + `SET search_path = ''`.
- Referencias completamente cualificadas (`public.profiles`, `public.products`, `public.orders`, `public.order_items`, `auth.uid()`, `pg_catalog.*`).
- `REVOKE ALL ON FUNCTION ... FROM PUBLIC, anon;` y `GRANT EXECUTE ON FUNCTION ... TO authenticated;`.
- Guardia inicial: `IF auth.uid() IS NULL THEN RAISE EXCEPTION 'Authentication required' USING ERRCODE = '42501'; END IF;`.

## 12.1. `public.create_worker_profile(p_display_name text) RETURNS public.profiles`
- **Validaciones:** normaliza `v_name := pg_catalog.btrim(pg_catalog.regexp_replace(p_display_name, '\s+', ' ', 'g'))`; valida longitud `2..60`; verifica que no exista ya en `profiles_display_name_norm_uq` (maneja `unique_violation` devolviendo error claro).
- **Campos fijados en servidor:** `id`, `created_at = pg_catalog.now()`, `created_by_device_id = auth.uid()`.

## 12.2. `public.create_product(p_name text, p_price numeric, p_unit text, p_worker_id uuid) RETURNS public.products`
- **Validaciones:** `v_name` normalizado (`1..120`); `p_price` validado con regla monetaria estricta (Sección 9.2); `p_unit IN ('kg', 'und')`; `p_worker_id` existente en `public.profiles`.
- **Campos fijados en servidor:** `id`, `is_active = true`, `version = 1`, `created_at = pg_catalog.now()`, `updated_at = pg_catalog.now()`, `updated_by_worker_id = p_worker_id`.

## 12.3. `public.update_product_with_version(p_id uuid, p_expected_version bigint, p_name text, p_price numeric, p_unit text, p_is_active boolean, p_worker_id uuid) RETURNS jsonb`
- **Validaciones:** `p_expected_version >= 1`, `v_name` (`1..120`), `p_price` con regla monetaria estricta, `p_unit IN ('kg', 'und')`, `p_is_active IS NOT NULL`, `p_worker_id` existente en `public.profiles`.
- **Operación atómica:**
  ```sql
  UPDATE public.products
     SET name = v_name,
         price = p_price,
         unit = p_unit,
         is_active = p_is_active,
         version = version + 1,
         updated_at = pg_catalog.now(),
         updated_by_worker_id = p_worker_id
   WHERE id = p_id
     AND version = p_expected_version
  RETURNING * INTO v_updated;
  ```
- **Resultado estructurado:**
  - Si `FOUND`: `{"status": "UPDATED", "product": {...}}`.
  - Si `NOT FOUND`: consulta `SELECT * INTO v_current FROM public.products WHERE id = p_id`; si existe devuelve `{"status": "CONFLICT", "current_product": {...}}`; si no existe devuelve `{"status": "NOT_FOUND"}`.

## 12.4. `public.create_order(p_worker_id uuid, p_items jsonb) RETURNS jsonb`
- **Validaciones controladas de entrada (sin depender de errores inesperados de cast):**
  1. `p_worker_id IS NOT NULL` y existe en `public.profiles` → obtiene `v_worker_name` desde `public.profiles` (nunca desde el cliente); si no existe, lanza `RAISE EXCEPTION 'Worker profile not found' USING ERRCODE = '22023'`.
  2. `p_items IS NOT NULL`, `pg_catalog.jsonb_typeof(p_items) = 'array'` y `pg_catalog.jsonb_array_length(p_items) > 0`; si no, lanza error controlado (`'Order items must be a non-empty JSON array'`, `ERRCODE = '22023'`).
  3. Para cada elemento del arreglo, antes de cualquier conversión de tipo:
     - Verifica `pg_catalog.jsonb_typeof(elem) = 'object'`.
     - Verifica presencia explícita de claves (`elem ? 'product_id'` y `elem ? 'line_amount'`).
     - **Validación de `product_id`:** verifica `pg_catalog.jsonb_typeof(elem->'product_id') = 'string'` y formato UUID válido mediante regex (`^[0-9a-fA-F]{8}-[0-9a-fA-F]{4}-[0-9a-fA-F]{4}-[0-9a-fA-F]{4}-[0-9a-fA-F]{12}$`) antes de convertir a `uuid` (evita excepciones crudas de `invalid_text_representation`).
     - **Validación de `line_amount`:** rechaza `null`, `boolean`, `array` u `object` (`pg_catalog.jsonb_typeof(elem->'line_amount') IN ('number', 'string')`); si es `'string'`, valida formato estricto `^\d{1,10}(\.\d{1,2})?$` antes del cast; si es `'number'`, extrae `(elem->'line_amount')::numeric`; en ambos casos aplica la regla monetaria estricta (`NaN`/`Infinity`/`-Infinity`, rango `0..9999999999.99` y `pg_catalog.scale(v_amount) <= 2`).
  4. **Unicidad de productos:** verifica que no existan `product_id` repetidos dentro de `p_items` antes de bloquear o insertar (`'Duplicate product_id in order'`, `ERRCODE = '22023'`).
  5. **Bloqueo y verificación de activos:** bloquea las filas de `public.products` con `SELECT ... FOR SHARE` en orden determinista (`ORDER BY id`) y verifica que el conteo coincida con los `product_id` solicitados (todos existen) y que cada uno tenga `is_active = true` (ver Sección 14.2).
  6. **Snapshots en servidor:** obtiene `product_name_snapshot` y `unit_snapshot` directamente desde `public.products`.
  7. **Cálculo y validación del total antes de insertar:** calcula `v_total_amount := SUM(line_amount)` en PostgreSQL y valida `v_total_amount <= 9999999999.99` **antes** de ejecutar `INSERT INTO public.orders`; si excede el máximo, lanza `RAISE EXCEPTION 'Order total exceeds maximum allowed' USING ERRCODE = '22023'` garantizando rollback atómico (cero registros en `orders` ni `order_items`).
  8. **Persistencia atómica:** inserta en `public.orders` y `public.order_items` dentro de la misma transacción y devuelve el pedido creado con sus ítems.

---

# 13. INTEGRIDAD HISTÓRICA

Garantizada a nivel de base de datos para los **roles de la aplicación (`anon` y `authenticated`)** — sin depender de la UI (se precisa que esta protección aplica a los roles de aplicación y no a propietarios de objetos o administradores/superusuarios de PostgreSQL):
1. `orders` y `order_items` tienen `UPDATE`, `DELETE` y `TRUNCATE` revocados para `anon` y `authenticated`, y queda prohibido crear cualquier RPC que modifique o elimine pedidos históricos o sus detalles.
2. `orders.worker_name_snapshot`, `order_items.product_name_snapshot` y `order_items.unit_snapshot` se capturan exclusivamente en servidor al registrar el pedido.
3. Todas las claves foráneas usan `ON DELETE RESTRICT`, impidiendo borrados en cascada accidentales.
4. `profiles` y `products` también tienen `DELETE` revocado para `anon` y `authenticated`; la baja de productos es estrictamente lógica (`is_active = false`).

---

# 14. CONCURRENCIA

## 14.1. Control optimista de productos
- El cliente lee `product.version` junto con el producto.
- Al guardar una edición inline o cambio de ficha/estado, envía `p_expected_version`.
- `update_product_with_version` solo actualiza si `WHERE id = p_id AND version = p_expected_version`, incrementando `version = version + 1`.
- Si otro dispositivo guardó antes, la RPC devuelve `CONFLICT` + `current_product`. El `PricesViewModel` muestra el precio y trabajador más recientes del servidor y permite revisar y volver a intentar sobre la nueva versión sin sobrescribir silenciosamente.

## 14.2. Bloqueo `SELECT ... FOR SHARE` al crear pedidos (análisis transaccional)
Bajo el nivel de aislamiento predeterminado de PostgreSQL (**`READ COMMITTED`**):
- **Filas bloqueadas:** `create_order` ejecuta:
  ```sql
  SELECT id, name, unit, is_active
    FROM public.products
   WHERE id = ANY(v_product_ids)
   ORDER BY id
     FOR SHARE;
  ```
  Ordenar por `id` impide deadlocks cuando dos pedidos concurrentes comparten varios productos en distinto orden.
- **Escenario A — Desactivación (`UPDATE`) inicia primero y aún no hace `COMMIT`:**
  - `UPDATE` en `update_product_with_version` adquiere un bloqueo exclusivo (`FOR NO KEY UPDATE` / `FOR UPDATE`) sobre la fila del producto.
  - Cuando `create_order` ejecuta `SELECT ... FOR SHARE` sobre esa misma fila, **PostgreSQL bloquea y espera** hasta que la transacción de desactivación haga `COMMIT` o `ROLLBACK`.
  - Si la desactivación hace **`COMMIT`**, el mecanismo **EvalPlanQual (EPQ)** de PostgreSQL en `READ COMMITTED` relee la nueva versión confirmada de la fila. Al devolver esa fila, `is_active` vale `false`; la validación explícita `IF NOT r.is_active THEN RAISE EXCEPTION 'Product is inactive'` **rechaza el pedido y revierte la transacción**.
  - Si la desactivación hace **`ROLLBACK`**, `create_order` adquiere `FOR SHARE` sobre la fila activa y registra el pedido normalmente.
- **Escenario B — `create_order` (`FOR SHARE`) adquiere el bloqueo primero:**
  - El producto está confirmado como `is_active = true` durante toda la transacción de `create_order`.
  - Si `update_product_with_version` intenta desactivarlo mientras `create_order` aún inserta `orders`/`order_items`, el `UPDATE` **espera** a que `create_order` haga `COMMIT`, y luego aplica la desactivación. El pedido queda serializado lógicamente antes de la desactivación.
- **Escenario C — El producto ya estaba desactivado antes de iniciar `create_order`:**
  - `SELECT ... FOR SHARE` retorna la fila inmediatamente con `is_active = false` y la función lanza excepción rechazando el pedido.

---

# 15. SUPABASE REALTIME

Según la documentación oficial de Supabase (*Postgres Changes*), los eventos solo llegan a un suscriptor si se cumplen **simultáneamente**:
1. **Publicación:** `ALTER PUBLICATION supabase_realtime ADD TABLE public.profiles, public.products, public.orders, public.order_items;`
2. **Privilegio SQL:** `GRANT SELECT` sobre las 4 tablas para el rol `authenticated` (revocado para `anon`).
3. **Política RLS:** Política `FOR SELECT TO authenticated USING (auth.uid() IS NOT NULL)` en las 4 tablas.
4. **Sesión activa antes de suscribirse:** El cliente ejecuta `signInAnonymously()` y obtiene el JWT válido **antes** de abrir el canal Realtime; el servidor evalúa la política RLS con ese JWT (sin `GRANT SELECT`, los eventos fallan con `401 Unauthorized`; sin política RLS, los eventos se silencian).

### Suscripciones, eventos y resiliencia
- **Suscripciones por repositorio:**
  - `SupabaseWorkerRepository`: `INSERT` en `public.profiles`.
  - `SupabaseProductRepository`: `INSERT` y `UPDATE` en `public.products`.
  - `SupabaseOrderRepository`: `INSERT` en `public.orders` (al recibir un nuevo pedido, recarga o incorpora sus `order_items` asociados para evitar mostrar pedidos parciales).
  - *(No hay `DELETE` porque el borrado físico está prohibido.)*
- **Conectividad y recuperación:** `NetworkMonitor` (`ConnectivityManager`) + estado del canal `RealtimeChannel.Status` alimentan `SyncState` (`Connected`, `Syncing`, `Offline`). Al perder conexión se muestra banner discreto `Sin conexión`; al reconectar se re-suscribe el canal y se ejecuta `refresh()` automático de productos, perfiles y pedidos para recuperar cualquier evento perdido durante la desconexión.
- **Protección de borradores locales:** Si llega un `UPDATE` Realtime sobre `product.id` mientras el usuario tiene abierta la edición inline de ese mismo producto (`editingProductId == product.id`), `PricesViewModel` **no sobrescribe el texto que el usuario está escribiendo**: actualiza el estado remoto subyacente (`remotePrice`, `remoteVersion`) y muestra un aviso en la fila indicando el nuevo precio disponible.

---

# 16. DISEÑO VISUAL Y COMPONENTES

- **Dirección visual:** **Fresh Market — Minimal Editorial**, guiada por `apple-design` (`dickwu/apple-design-skill`, instalada localmente) adaptada a Jetpack Compose y Material 3.
- **Tokens iniciales (Light-first con soporte Dark y alto contraste):**
  - Fondos cálidos (`#FAF8F3` fondo, `#F3EFE6` superficie secundaria, `#FFFFFF` superficie elevada puntual).
  - Primario verde bosque (`#1E5631`, contraste > 7:1 sobre blanco/crema) reservado para acciones primarias y selección activa.
  - Tipografía escalable en `sp` con `fontFeatureSettings = "tnum"` para todos los importes `S/`.
  - Objetivos táctiles mínimos `48.dp × 48.dp`.

### Navbar personalizada (*clean-room* original)
- **Decisión de licencia:** El repositorio `israelhuamanh/compose-ios-liquid-glass-navbar` está bajo **GPL-3.0**. Incorporar código GPL-3.0 en una aplicación distribuida implica obligaciones de *copyleft* (exigiendo disponibilizar el código fuente completo de la obra derivada bajo términos compatibles con GPL-3.0 al distribuirla), lo cual es incompatible con una eventual distribución propietaria o cerrada salvo autorización de todos los titulares correspondientes.
- **Arquitectura acordada:** **No copiar código ni fragmentos del repositorio de referencia.** Implementar en Fase 2 una solución **100% original (*clean-room*) en Jetpack Compose**:
  - `YupayFloatingNavBar`: píldora flotante centrada sobre `WindowInsets.navigationBars`, exactamente 2 destinos (**Precios**, **Pedidos**), indicador deslizante con animación de resorte suave, respuesta háptica discreta, `semantics { selected = ... }` y targets `>= 48.dp`.
  - `YupayBottomScrim`: degradado inferior suave que evita cortes abruptos del contenido y expone el cálculo de padding inferior (`yupayNavBarBottomClearance()`) para todas las listas.
  - `YupayIcons`: iconos vectoriales originales (`ImageVector`) minimalistas y consistentes.

---

# 17. ESTRATEGIA DE PRUEBAS

| Nivel | Herramienta | Cobertura obligatoria |
|---|---|---|
| **Unitarias Kotlin (JVM)** | JUnit 5/4 + `kotlinx-coroutines-test` | `MoneyUtils` (matriz completa de la Sección 9.3, incluyendo `10.990`, `10.9900`, `10.900`, `10.000` y desbordamiento de suma), casos de uso, `PricesViewModel` (edición inline, baja lógica, reactivación, conflicto, protección de borrador), `OrdersViewModel` (unicidad, exclusión de inactivos, suma `BigDecimal`, snapshots), `WorkersViewModel`. |
| **SQL Seguridad e Integridad (`supabase test db`)** | pgTAP (`supabase/tests/*.sql`) | Permisos efectivos de `anon` y `authenticated` sobre las 4 tablas y 4 RPCs; rechazo de `INSERT`/`UPDATE`/`DELETE` directos; validaciones monetarias (matriz Sección 9.3 tanto en parámetros `numeric` directos como en valores numéricos/string JSON de `create_order`, incluyendo `10.990`, `10.9900`, `10.900`, `10.000`); validaciones controladas de `create_order` (JSON malformado/no-array, elementos no-objeto, campos ausentes, UUID inválidos, importes nulos/tipos incorrectos, productos duplicados); desbordamiento del total del pedido (`> 9999999999.99`) verificando **rollback atómico** (cero filas en `orders` ni `order_items`); normalización/unicidad de `profiles`; inmutabilidad histórica para `anon`/`authenticated`; rechazo de productos inactivos; conflictos de `version`. |
| **Concurrencia real PostgreSQL** | Script de integración con **dos conexiones independientes** (`psql` / test harness) | Conexión A inicia `BEGIN; SELECT public.update_product_with_version(..., p_is_active => false);` (sin commit); Conexión B ejecuta `SELECT public.create_order(...)` sobre ese producto y verifica bloqueo en `FOR SHARE`; Conexión A ejecuta `COMMIT`; Conexión B despierta, reevalúa `is_active = false` vía EPQ y aborta el pedido sin insertar registros. |
| **UI / Accesibilidad** | Compose UI Test + auditoría `apple-design` | Navegación entre 2 destinos, insets, contraste WCAG AA, objetivos `48.dp`, escalado de fuente y estados `Loading`/`Empty`/`Error`/`Offline`/`Syncing`/`UpdateConflict`. |

---

# 18. RIESGOS TÉCNICOS Y LIMITACIONES

| Riesgo / Limitación | Severidad | Mitigación / Postura |
|---|---|---|
| **`build-tools;36.0.0` no instalado en el entorno** | **Bloqueante para Fase 1** | Instalar mediante `sdkmanager "build-tools;36.0.0"` antes de compilar con AGP `9.2.1`. |
| **Exposición de datos bajo Auth anónima + clave `anon` pública** | **Estructural (aceptada por alcance)** | Documentada explícitamente en Sección 10; RLS/RPC protegen integridad e inmutabilidad para `anon`/`authenticated` pero no autentican personas ni bloquean terceros con sesión anónima. Mejorable solo si el usuario aprueba un mecanismo adicional (p. ej. código de negocio). |
| **Actualización futura a Compose BOM `2026.12.00`** | Baja | Requiere instalar Android SDK `37` (`compileSdk = 37`); AGP `9.2.1` ya soporta API `37.0`. Se mantiene temporalmente `2026.09.00` mientras el entorno disponga solo de SDK `36`. |
| **Pérdida de eventos Realtime por desconexión móvil** | Media | `NetworkMonitor` + estado del canal + `refresh()` automático al reconectar. |
| **Disponibilidad de proyecto Supabase remoto / Docker local** | Media (Fase 5) | Las Fases 1–4 operan al 100% con repositorios `InMemory*` y pruebas unitarias JVM; en Fase 5 se requiere proyecto Supabase o Supabase CLI local para `supabase test db`. |

---

# 19. DECISIONES CONFIRMADAS Y ALTERNATIVAS DESCARTADAS

| Tema | Decisión confirmada | Alternativa descartada y motivo |
|---|---|---|
| **Gradle / AGP / Kotlin** | Gradle `9.4.1`, AGP `9.2.1`, built-in Kotlin `2.4.21` | Gradle `9.3.1` (incompatible con AGP 9.2) y plugin `kotlin-android` (incompatible con built-in Kotlin de AGP 9). |
| **Compose BOM** | `2026.09.00` (temporal con `compileSdk = 36`) | `2026.12.00` (publicada y compatible con AGP `9.2.1` hasta API `37.0`, pero requiere `compileSdk = 37`, no instalado en el entorno actual). |
| **Inyección de dependencias** | `AppContainer` manual | Hilt / Koin (complejidad y generación de código innecesaria para 3 repositorios). |
| **Validación `NUMERIC` en PG** | Comparación explícita `NaN`/`Infinity`/`-Infinity` + rango + `pg_catalog.scale(val) <= 2` | `pg_catalog.isfinite(val)` (inválida para `NUMERIC`), `val = trunc(val, 2)` solo (dejaba pasar `10.990`/`10.000`) y redondeo `HALF_UP` silencioso. |
| **Escrituras en Supabase** | Tablas solo lectura (`SELECT`) + 4 RPCs `SECURITY DEFINER` (`SET search_path = ''`) | Inserciones directas en `profiles`/`products` o `SECURITY INVOKER` (permitirían manipular campos técnicos o romperían al revocar permisos). |
| **Navbar** | Implementación original *clean-room* (`YupayFloatingNavBar`, `YupayBottomScrim`, `YupayIcons`) | Copiar código GPL-3.0 de `compose-ios-liquid-glass-navbar` (riesgo copyleft sin decisión de distribución GPL-3.0) o usar `GlassNavBar` (diseñado para 3+ tabs con botón independiente y shaders AGSL innecesarios). |

---

# 20. PRERREQUISITOS DEL ENTORNO

1. **Verificación realizada (2026-12-07):**
   - `java -version`: OpenJDK `21.0.13` (OK).
   - `sdkmanager --list_installed`: `platforms;android-34`, `platforms;android-35`, `platforms;android-36` (OK); `build-tools;33.0.2`, `build-tools;34.0.0`, `build-tools;35.0.0` (**FALTA `build-tools;36.0.0`**).
2. **Cómo comprobar e instalar el prerrequisito bloqueante antes de compilar en Fase 1:**
   ```bash
   sdkmanager --list_installed | grep "build-tools;36.0.0"
   # Si no aparece, instalar con:
   sdkmanager "build-tools;36.0.0"
   ```
3. **Prerrequisito diferido para Fase 5:** URL y clave pública `anon` del proyecto Supabase en `local.properties` (no versionado en Git) + Supabase CLI para ejecutar `supabase test db`.

---

# 21. PLAN DETALLADO DE IMPLEMENTACIÓN POR FASES

## Fase 0 — Especificación y auditoría *(En revisión)*
- **Objetivo:** Consolidar especificación funcional y plan técnico validado contra documentación oficial.
- **Entregables:** `PROJECT_SPEC.md`, `TECHNICAL_PLAN.md`.
- **Condición de cierre:** Aprobación explícita del usuario.

## Fase 1 — Fundamentos *(Completada)*
- **Objetivo:** Crear proyecto Android compilable con sistema de diseño **Fresh Market — Minimal Editorial**, contratos de dominio y utilidades monetarias exactas.
- **Dependencias:** Aprobación de Fase 0 + instalación de `build-tools;36.0.0` y `platforms;android-37.0` (verificados e instalados).
- **Tareas:** Configurar Gradle `9.4.1`, AGP `9.2.1` (built-in Kotlin `2.4.21`), `compileSdk = 37`, `targetSdk = 36`, `libs.versions.toml`, `AppContainer`; implementar `domain/model/*`, `domain/repository/*`, `MoneyUtils` (`BigDecimal`); implementar `core/design/*` (`Color`, `Type`, `Shape`, `Spacing`, `YupayTheme`) y componentes base (`YupayButtons`, `YupayTextFields`, `YupayDisplayComponents`, `YupayStatusComponents`).
- **Pruebas:** Suite unitaria completa (`MoneyUtilsTest`, `DomainModelsTest`, `ArchitectureBoundaryTest`) en verde.
- **Criterios de aceptación:** `./gradlew assembleDebug` y `./gradlew testDebugUnitTest` pasan sin errores; `DESIGN_SYSTEM.md` y `PHASE_1_REPORT.md` entregados.

## Fase 2 — Navegación y trabajadores *(Completada)*
- **Objetivo:** Navegación principal de 2 destinos con navbar *clean-room* y flujo completo de selección/alta/cambio de trabajador con `DataStore`.
- **Dependencias:** Fase 1 completada.
- **Tareas:** Implementados `YupayFloatingNavBar`, `YupayBottomScrim`, `YupayIcons`; configurado Navigation Compose (`Precios`, `Pedidos` en `YupayMainScaffold`); implementados `WorkerPreferencesDataStore`, `InMemoryWorkerRepository`, `WorkersViewModel`, `WorkerSelectionScreen` y `WorkerSwitchSheet`, integrados mediante `AppContainer`.
- **Pruebas:** `WorkerPreferencesDataStoreTest`, `InMemoryWorkerRepositoryTest`, `WorkersViewModelTest` y `YupayNavigationTest` en verde (`./gradlew assembleDebug testDebugUnitTest`).
- **Criterios de aceptación:** Cumplidos y documentados en `PHASE_2_REPORT.md`.

## Fase 3 — Gestión de precios *(Completada)*
- **Objetivo:** Catálogo completo de productos con edición inline, validaciones monetarias, baja lógica, reactivación y manejo de conflictos optimistas.
- **Dependencias:** Fase 2 completada.
- **Tareas:** Implementados `InMemoryProductRepository` (thread-safe con `Mutex`, control optimista `version`, `simulateExternalUpdate` para pruebas), `ProductValidationException`, `PricesViewModel`, `PricesUiState`, `PricesScreen` (búsqueda, filtro Activos/Inactivos, edición inline Guardar/Cancelar, confirmación de baja lógica y diálogo de conflicto) y `ProductEditorSheet`, integrados en `AppContainer` y `YupayMainScaffold`.
- **Pruebas:** `InMemoryProductRepositoryTest` y `PricesViewModelTest` en verde (`./gradlew assembleDebug testDebugUnitTest`).
- **Criterios de aceptación:** Cumplidos y documentados en `PHASE_3_REPORT.md` (catálogo temporal en memoria hasta Fase 5).

## Fase 4 — Pedidos *(Completada)*
- **Objetivo:** Creación de pedidos con importes manuales (`line_amount`), historial y detalle histórico inmutable.
- **Dependencias:** Fase 3 completada.
- **Tareas:** Implementados `InMemoryOrderRepository` (thread-safe con `Mutex`, reutilizando `WorkerRepository` y `ProductRepository` como fuente única de verdad, snapshots inmutables y cálculo `BigDecimal` vía `MoneyUtils`), `OrderValidationException`, `OrdersViewModel`, `OrdersUiState`, `OrdersScreen` (historial cronológico), `CreateOrderScreen` (rutas secundarias `"orders/create"` y `"orders/{orderId}"`, selección exclusiva de activos, unicidad, `line_amount` manual diferenciado del precio de referencia, protección de borrador ante desactivación o cambio de trabajador) y `OrderDetailScreen`.
- **Pruebas:** `InMemoryOrderRepositoryTest` (incluyendo inmutabilidad explícita de snapshots de producto y trabajador) y `OrdersViewModelTest` en verde (`./gradlew assembleDebug testDebugUnitTest`).
- **Criterios de aceptación:** Cumplidos y documentados en `PHASE_4_REPORT.md` (historial temporal en memoria hasta Fase 5).

## Fase 5 — Backend Supabase y sincronización
- **Objetivo:** Conectar la app a Supabase (migraciones SQL, RLS, 4 RPCs `SECURITY DEFINER`, Auth anónimo, repositorios remotos y Realtime) sin reescribir pantallas ni ViewModels.
- **Dependencias:** Fase 4 completada + credenciales Supabase (`local.properties`).
- **Tareas:** Escribir migraciones en `supabase/migrations/`; escribir pruebas pgTAP en `supabase/tests/` y script de concurrencia con 2 conexiones; implementar `SupabaseClientProvider`, `NetworkMonitor`, `Supabase*DataSource` y `Supabase*Repository`; intercambiar implementaciones en `AppContainer`; integrar Realtime con reconexión y protección de borradores.
- **Pruebas:** `supabase test db` (pgTAP), prueba real de concurrencia con 2 sesiones (`FOR SHARE` vs. desactivación), `./gradlew assembleDebug` y `./gradlew testDebugUnitTest`.
- **Criterios de aceptación:** 100% de pruebas SQL y de concurrencia en verde; sincronización automática entre 2 dispositivos y recuperación tras desconexión verificadas.

## Fase 6 — Auditoría final
- **Objetivo:** Verificación integral funcional, visual, de accesibilidad, seguridad, concurrencia y rendimiento antes del cierre.
- **Dependencias:** Fase 5 completada.
- **Tareas:** Auditoría `apple-design` de 5 lentes; verificación contra todos los criterios de `PROJECT_SPEC.md` y `TECHNICAL_PLAN.md`; revisión de ausencia de `service_role`, permisos RLS/RPC efectivos y manejo de estados de red; corrección de hallazgos críticos y altos.
- **Criterios de aceptación:** Cero hallazgos críticos/altos pendientes, compilación release/debug limpia y suite completa de pruebas en verde.

---

# 22. CRITERIOS DE ACEPTACIÓN TÉCNICOS

1. Compilación limpia con Gradle `9.4.1`, AGP `9.2.1` (built-in Kotlin `2.4.21`), `compileSdk = 36` y `build-tools;36.0.0`.
2. Cero usos de `Float`/`Double` en dinero; paridad total de validación monetaria entre `BigDecimal` (Kotlin) y `NUMERIC(12,2)` (PostgreSQL) sin redondeo silencioso.
3. Cero accesos directos a Supabase desde `feature/*/presentation` y cero presencia de `service_role` en Android.
4. Permisos SQL + RLS verificados mediante `supabase test db`: `anon` sin acceso a tablas ni RPCs; `authenticated` con `SELECT` en tablas y `EXECUTE` en las 4 RPCs `SECURITY DEFINER` (`SET search_path = ''`).
5. Concurrencia validada: `update_product_with_version` rechaza versiones obsoletas devolviendo `CONFLICT`; `create_order` con `FOR SHARE` impide registrar pedidos sobre productos desactivados concurrentemente (verificado con 2 conexiones independientes).
6. Navbar 100% original (*clean-room*) sin código GPL-3.0 copiado.

---

# 23. FUENTES OFICIALES CONSULTADAS (CONSULTA: 2026-12-07)

1. **Android Gradle Plugin 9.2 Release Notes** (Gradle `9.4.1`, Build Tools `36.0.0`, JDK `17+`, máx. API `37.0`):
   https://developer.android.com/build/releases/agp-9-2-0-release-notes
2. **Migrate to built-in Kotlin (AGP 9.0+)** (eliminación de `kotlin-android`, alineación de KGP, `kotlin.compilerOptions`):
   https://developer.android.com/build/migrate-to-built-in-kotlin
3. **Jetpack Compose BOM & Release Notes** (publicación de `2026.12.00` y requisito `compileSdk 37` desde Compose 1.12+):
   https://developer.android.com/develop/ui/compose/bom
   https://developer.android.com/jetpack/androidx/releases/compose
4. **AndroidX Releases** (`navigation 2.10.2`, `lifecycle 2.11.0`, `activity 1.13.0`, `datastore 1.3.0`):
   https://developer.android.com/jetpack/androidx/releases/navigation
   https://developer.android.com/jetpack/androidx/releases/lifecycle
   https://developer.android.com/jetpack/androidx/releases/activity
   https://developer.android.com/jetpack/androidx/releases/datastore
5. **Supabase Kotlin SDK (`supabase-kt 3.9.0`)** (`gradle/libs.versions.toml` en tag `3.9.0`: `kotlin 2.4.21`, `ktor 3.6.0`, `agp 9.2.1`, `coroutines 1.11.0`, `serialization 1.11.0`):
   https://github.com/supabase-community/supabase-kt/releases
   https://github.com/supabase-community/supabase-kt/blob/3.9.0/gradle/libs.versions.toml
6. **PostgreSQL Documentation — Section 8.1 Numeric Types** (`NaN`, `Infinity`, `-Infinity`, comparación B-Tree y coerción de escala en `NUMERIC(p,s)`):
   https://www.postgresql.org/docs/current/datatype-numeric.html
7. **PostgreSQL Documentation — Section 13.2 Transaction Isolation** (`READ COMMITTED`, `SELECT ... FOR SHARE`, espera de bloqueo y reevaluación EPQ):
   https://www.postgresql.org/docs/current/transaction-iso.html
8. **Supabase Documentation — Realtime Postgres Changes & Production Security Checklist** (publicación `supabase_realtime`, `GRANT SELECT`, políticas RLS y envío de JWT antes de suscribirse):
   https://supabase.com/docs/guides/realtime/postgres-changes
   https://supabase.com/docs/guides/security/production-checklist
9. **Referencias conceptuales de diseño:**
   - Apple Design Skill (MIT): https://github.com/dickwu/apple-design-skill
   - Navbar de referencia (GPL-3.0, **no copiado**): https://github.com/israelhuamanh/compose-ios-liquid-glass-navbar
