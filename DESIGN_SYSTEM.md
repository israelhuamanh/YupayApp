# DESIGN_SYSTEM.md — YupayApp

**Sistema de diseño visual — Fresh Market (Minimal Editorial)**

---

## 1. Identidad Visual

**Fresh Market — Minimal Editorial** orienta toda la interfaz de YupayApp hacia la claridad operativa en un negocio diario de comercialización de verduras:
- **Fresco y legible:** fondos cálidos tipo papel de mercado (`WarmCream`) que reducen el deslumbramiento frente al blanco puro y permiten lectura rápida bajo luz natural.
- **Verde bosque con moderación:** `ForestGreen (#1E5631)` se reserva exclusivamente para acciones primarias, estado activo de navegación y confirmaciones clave. No se tiñe toda la interfaz de verde.
- **Precios protagonistas:** todos los importes en soles (`S/`) utilizan pesos `SemiBold`/`Bold` y dígitos tabulares (`fontFeatureSettings = "tnum"`) para alineación vertical impecable.
- **Contención estructural:** divisores finos (`1.dp`), uso moderado de contenedores, sin gradientes decorativos, sin sombras pesadas y sin apariencia de hoja de cálculo.
- **Dynamic Color desactivado por defecto:** `YupayTheme(dynamicColor = false)` garantiza consistencia de marca y contraste verificado en todos los dispositivos.

---

## 2. Paleta de Colores (`YupayColors`)

### Tema Claro (Light-first)

| Token | Hex | Rol | Contraste verificado |
|---|---|---|---|
| `WarmCream` | `#FAF8F3` | Fondo principal (`background`, `surface`) | Base |
| `SoftSand` | `#F3EFE6` | Superficie secundaria (`surfaceVariant`, etiquetas de unidad) | Base secundaria |
| `CrispPaper` | `#FFFFFF` | Superficie elevada puntual (campos de texto, hojas) | Base elevada |
| `InkPrimary` | `#1B1E1A` | Texto principal y precios | ~15.8:1 sobre `WarmCream` |
| `InkSecondary` | `#525A51` | Texto secundario, fechas, metadatos | ~6.6:1 sobre `WarmCream` |
| `ForestGreen` | `#1E5631` | Acción principal (`primary`) | ~8.4:1 sobre `WarmCream`; ~8.8:1 con blanco encima |
| `SageWash` | `#E4EFE7` | Contenedor primario suave (`primaryContainer`, sincronizando) | ~10.8:1 con `OnSageWash (#143B21)` |
| `HarvestAmber` | `#8A5A00` | Aviso / conflicto de actualización (`tertiary`) | ~5.7:1 sobre `WarmCream` |
| `TerracottaError` | `#B33A2B` | Errores de validación y red (`error`) | ~5.6:1 sobre `WarmCream` |
| `SlateOffline` | `#475569` | Estado sin conexión (`Offline`) | ~7.1:1 sobre `SlateOfflineContainer (#ECEFF3)` |
| `HairlineDivider` | `#E3DDD0` | Separadores discretos entre filas (`outlineVariant`) | Sutil |

### Tema Oscuro (`YupayDarkColorScheme`)
- Fondo suavizado (`#141614`), superficie (`#1C201C`), texto principal cálido (`#F2F0EA`), primario accesible (`#7AD096` sobre `#0B2B16`) y errores accesibles (`#F28B82`), manteniendo legibilidad sin blancos estridentes.

---

## 3. Tipografía (`YupayTypography`)

Basada en la familia sans-serif del sistema escalable en `sp` (soporta ajuste de tamaño de fuente de Android):

| Estilo | Peso | Tamaño / Interlineado | Uso |
|---|---|---|---|
| `PriceLarge` | `Bold` | `24.sp / 30.sp` (`tnum`) | Totales de pedido y precios destacados |
| `PriceRow` | `SemiBold` | `18.sp / 24.sp` (`tnum`) | Precios en filas del catálogo e importes de línea |
| `UnitLabel` | `Medium` | `12.sp / 16.sp` | Etiqueta de unidad (`kg`, `und`) |
| `headlineMedium` | `SemiBold` | `26.sp / 32.sp` | Títulos principales de pantalla |
| `titleLarge` / `titleMedium` | `SemiBold` | `20.sp` / `16.sp` | Secciones y nombres de producto |
| `bodyLarge` / `bodyMedium` | `Normal` | `16.sp` / `14.sp` | Contenido general y metadatos |
| `labelLarge` / `labelMedium` / `labelSmall` | `SemiBold` / `Medium` | `14.sp` / `12.sp` / `11.sp` | Botones, etiquetas y controles |

---

## 4. Formas (`YupayShapes`) y Espaciado (`AppSpacing`)

- **Formas contenidas:** `ExtraSmall = 6.dp` (etiquetas), `Small = 10.dp` (botones, campos, banners), `Medium = 14.dp` (hojas/contenedores), `Large = 20.dp` (modales).
- **Espaciado:** escala de `4.dp` (`Xxs = 4.dp`, `Xs = 8.dp`, `Sm = 12.dp`, `Md = 16.dp`, `Lg = 20.dp`, `Xl = 24.dp`, `Xxl = 32.dp`).
- **Márgenes de pantalla:** `ScreenHorizontal = 20.dp`.
- **Divisores:** `DividerThickness = 1.dp`.
- **Ergonomía:** `MinTouchTarget = 48.dp`.

---

## 5. Componentes Base Disponibles (`core/components`)

| Componente | Archivo | Uso previsto |
|---|---|---|
| `YupayPrimaryButton`, `YupaySecondaryButton` | `YupayButtons.kt` | Acciones primarias (Guardar, Registrar) y secundarias (Cancelar) con objetivo táctil mínimo `48.dp` |
| `YupayTextField`, `YupayMoneyTextField` | `YupayTextFields.kt` | Entrada de texto general y entrada decimal con prefijo `S/`, teclado decimal y texto de error |
| `YupayPriceText`, `YupayUnitLabel`, `YupayDivider` | `YupayDisplayComponents.kt` | Formato tabular `S/ 0.00`, etiqueta `kg`/`und` y separador editorial |
| `YupayStatusBanner`, `YupayInlineLoadingIndicator`, `YupayEmptyState` | `YupayStatusComponents.kt` | Estados `Offline`, `Syncing`, `Conflict`, `Error`, carga no bloqueante y estados vacíos |

---

## 6. Criterios de Accesibilidad (Apple Design Skill + Android)

1. **Contraste WCAG AA:** ≥ 4.5:1 para texto normal y ≥ 3:1 para texto grande o en negrita, en modo claro y oscuro.
2. **Objetivos táctiles:** mínimo `48.dp × 48.dp` en todo botón o control interactivo.
3. **Nunca solo color:** todos los banners de estado (`Offline`, `Syncing`, `Conflict`, `Error`) combinan icono con `contentDescription` + texto descriptivo y `semantics(mergeDescendants = true)`.
4. **Escalado tipográfico:** todas las fuentes usan `sp`; se evitan alturas fijas que puedan cortar precios o botones con texto grande.
5. **Sin carga bloqueante innecesaria:** cuando ya hay contenido visible, las sincronizaciones usan `YupayInlineLoadingIndicator` o `YupayStatusBanner`.
