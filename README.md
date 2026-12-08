# YupayApp

<p align="left">
  <img src="https://img.shields.io/badge/Platform-Android%20(API%2026%2B)-3DDC84?style=flat-square&logo=android&logoColor=white" alt="Android API 26+" />
  <img src="https://img.shields.io/badge/Kotlin-2.4.21-7F52FF?style=flat-square&logo=kotlin&logoColor=white" alt="Kotlin" />
  <img src="https://img.shields.io/badge/Jetpack%20Compose-Material%203-4285F4?style=flat-square&logo=jetpackcompose&logoColor=white" alt="Jetpack Compose" />
  <img src="https://img.shields.io/badge/Backend-Supabase%20(PostgreSQL%20%2B%20Realtime)-3ECF8E?style=flat-square&logo=supabase&logoColor=white" alt="Supabase" />
  <img src="https://img.shields.io/badge/License-MIT-blue?style=flat-square" alt="MIT License" />
</p>

**YupayApp** (`com.yupay.app`) es una aplicación Android colaborativa para la gestión compartida de precios de productos y el registro inmutable de pedidos en tiempo real, construida con **Kotlin**, **Jetpack Compose (Material 3)** y **Supabase** (PostgreSQL + Auth anónimo + Realtime).

---

## Características principales

- **Precios en tiempo real:** catálogo de productos activos (`kg` / `und`) en soles peruanos (`S/`), búsqueda instantánea y **edición inline de precios** con control de concurrencia optimista (`version`).
- **Gestión completa de productos:** alta, edición, baja lógica (`is_active = false`) y reactivación sin borrado físico.
- **Pedidos atómicos e inmutables:** registro de pedidos con importes manuales (`BigDecimal`, sin errores de punto flotante) y *snapshots* históricos en servidor (`worker_name_snapshot`, `product_name_snapshot`, `unit_snapshot`).
- **Identificación operativa ligera:** selección y cambio rápido de trabajador sin fricción de contraseñas, con persistencia local en `DataStore`.
- **Sincronización automática:** propagación en vivo entre dispositivos mediante **Supabase Realtime** y manejo explícito de estados (`Loading`, `Success`, `Empty`, `Error`, `Offline`, `Syncing`, `UpdateConflict`).
- **Diseño *Fresh Market — Minimal Editorial*:** soporte completo para Modo Claro/Oscuro, contraste WCAG AA y accesibilidad TalkBack.

---

## Arquitectura y stack tecnológico

El proyecto sigue una arquitectura limpia por capas (`feature/*/presentation` → `domain` ← `data`) verificada mediante pruebas automatizadas de límites ([`ArchitectureBoundaryTest`](app/src/test/java/com/yupay/app/domain/ArchitectureBoundaryTest.kt)).

| Capa / Área | Tecnología |
|---|---|
| **UI & Navegación** | Jetpack Compose (BOM `2026.09.00`), Material 3, Navigation Compose |
| **Estado & Concurrencia** | `StateFlow` inmutable, `collectAsStateWithLifecycle()`, Kotlin Coroutines |
| **Persistencia local** | Jetpack `DataStore` Preferences |
| **Backend & Red** | `supabase-kt 3.9.0` (`auth-kt`, `postgrest-kt`, `realtime-kt`), `ktor-client-okhttp 3.6.0` |
| **Base de datos** | PostgreSQL en Supabase, RLS estricto y 4 RPCs `SECURITY DEFINER` |
| **Build System** | Gradle `9.4.1`, AGP `9.2.1`, JDK `21`, `minSdk = 26`, `targetSdk = 36`, `compileSdk = 37` |

---

## Estructura del repositorio

```text
YupayApp/
├── app/
│   └── src/
│       ├── main/java/com/yupay/app/
│       │   ├── core/          # Red, navegación, tema, componentes UI y utilidades monetarias
│       │   ├── data/          # Repositorios Supabase/InMemory, mappers y DataStore
│       │   ├── domain/        # Modelos e interfaces puras (sin dependencias de Supabase/Android)
│       │   └── feature/       # Pantallas y ViewModels (prices, orders, workers)
│       └── test/              # 17 suites de pruebas unitarias Kotlin JVM (60 pruebas)
├── supabase/
│   ├── config.toml            # Configuración local de Supabase CLI
│   ├── migrations/            # Esquema inicial, RLS, publicación Realtime y RPCs SECURITY DEFINER
│   └── tests/                 # Pruebas pgTAP (102 aserciones) y prueba de concurrencia psql
├── .github/                   # Workflows CI, plantillas de Issues y Pull Requests
├── PROJECT_SPEC.md            # Especificación funcional maestra
├── TECHNICAL_PLAN.md          # Plan técnico y contratos SQL/RPC
├── DESIGN_SYSTEM.md           # Sistema de diseño Fresh Market
└── local.properties.example   # Plantilla de configuración local
```

---

## Configuración rápida

### 1. Requisitos previos
- **Android Studio** (compatible con AGP `9.2.1` y JDK `21`)
- Un proyecto en **[Supabase](https://supabase.com/)** (o Supabase CLI local)

### 2. Configurar Supabase
1. Aplica las migraciones en orden sobre tu proyecto de Supabase:
   - `supabase/migrations/202612070001_initial_schema.sql`
   - `supabase/migrations/202612070002_rpc_functions.sql`
2. En el Dashboard de Supabase (**Authentication → Providers / Signups**), habilita **Allow anonymous sign-ins**.

### 3. Configurar credenciales locales en Android
Copia `local.properties.example` como `local.properties` en la raíz del proyecto (o agrega estas líneas sin borrar `sdk.dir`):

```properties
SUPABASE_URL=https://TU-PROYECTO.supabase.co
SUPABASE_ANON_KEY=TU_CLAVE_ANON_O_PUBLISHABLE_PUBLICA
```

> [!CAUTION]
> **Nunca** incluyas la clave `service_role` ni subas `local.properties` al repositorio.

### 4. Compilar y ejecutar
```bash
./gradlew assembleDebug
```

---

## Pruebas y verificación

```bash
# Compilar y ejecutar las 60 pruebas unitarias (17 suites)
./gradlew testDebugUnitTest assembleDebug

# Compilar versión Release (sin firma)
./gradlew assembleRelease
```

La carpeta `supabase/tests/` incluye además:
- **102 aserciones pgTAP** para esquema, RLS, privilegios, validación monetaria y RPCs.
- **Prueba de concurrencia real** (`supabase/tests/integration/test_order_deactivation_concurrency.sh`) para bloqueo `FOR SHARE` ante desactivaciones simultáneas.

---

## Documentación adicional

- [Especificación funcional (`PROJECT_SPEC.md`)](PROJECT_SPEC.md)
- [Plan técnico (`TECHNICAL_PLAN.md`)](TECHNICAL_PLAN.md)
- [Sistema de diseño (`DESIGN_SYSTEM.md`)](DESIGN_SYSTEM.md)
- [Guía de contribución (`CONTRIBUTING.md`)](CONTRIBUTING.md)
- [Política de seguridad (`SECURITY.md`)](SECURITY.md)

---

## Licencia

Este proyecto se distribuye bajo la licencia **MIT**. Consulta el archivo [LICENSE](LICENSE) para más detalles.
