# PROJECT_SPEC.md — YupayApp

**Especificación funcional maestra del proyecto**

| Propiedad | Definición |
|---|---|
| Proyecto | YupayApp |
| Identidad | Proyecto Android independiente (`com.yupay.app`) |
| Plataforma | Android (Kotlin + Jetpack Compose + Material 3) |
| Backend | Supabase (PostgreSQL + Auth anónimo + Realtime) |
| Dirección visual | Fresh Market — Minimal Editorial + criterios de Apple Design Skill |
| Navegación principal | Dos destinos: **Precios** y **Pedidos** (barra flotante original *clean-room*) |
| Moneda | Sol peruano (PEN — `S/`) |

---

# 1. DESCRIPCIÓN Y OBJETIVOS

YupayApp es una aplicación Android independiente destinada a facilitar la gestión compartida de precios de productos y el registro de pedidos de un negocio dedicado a la comercialización de verduras.

Varios trabajadores utilizan sus propios dispositivos para consultar y actualizar precios de productos, registrar pedidos y consultar el historial compartido. Todos los trabajadores cuentan exactamente con las mismas capacidades operativas; no existe una cuenta administradora ni jerarquía de roles dentro de la aplicación.

## Objetivos operativos
- **Rapidez de operación:** edición directa de precios sin navegación innecesaria y carga ágil de pedidos.
- **Simplicidad de uso:** flujos directos sin pantallas ni módulos ajenos al trabajo diario.
- **Claridad visual:** precios protagonistas, jerarquía editorial limpia y legibilidad en condiciones reales de mercado.
- **Sincronización automática:** propagación en tiempo real entre dispositivos sin recargas manuales.
- **Consistencia e integridad histórica:** protección frente a ediciones concurrentes y preservación intacta de todos los pedidos pasados.

> **Independencia del proyecto:** YupayApp no reutiliza código, configuraciones, documentación, recursos gráficos ni decisiones heredadas de otros proyectos.

---

# 2. ALCANCE DEL PROYECTO

La aplicación se compone exclusivamente de **dos destinos principales** y un flujo ligero de identificación declarada de trabajador:

1. **Precios** (destino inicial): catálogo de productos activos, búsqueda, edición inline de precios, alta, modificación, desactivación lógica y reactivación de productos.
2. **Pedidos**: historial de pedidos registrados, detalle histórico de cada pedido y creación de nuevos pedidos con importes manuales.
3. **Selección de trabajador**: pantalla en primer uso y acción accesible en la interfaz para seleccionar un nombre existente, registrar uno nuevo o cambiar de trabajador en cualquier momento.

---

# 3. REQUISITOS FUNCIONALES

## RF-01 — Catálogo y búsqueda de productos
- Mostrar un listado vertical de todos los productos activos (`is_active = true`).
- Mostrar por cada producto: nombre, unidad de comercialización (`kg` o `und`), precio actual en `S/` y referencia de última actualización.
- Permitir búsqueda instantánea por nombre.

## RF-02 — Edición inline de precios
- Cada producto en el listado dispone de una acción directa para editar su precio **inline**, sin navegar a otra pantalla.
- Al activar la edición:
  1. El precio actual pasa a un campo numérico editable.
  2. Se muestran las acciones **Guardar** y **Cancelar**.
  3. El cambio **no** se propaga a otros dispositivos mientras el trabajador está escribiendo.
  4. Al guardar, se valida el importe y se persiste en el servidor controlando concurrencia optimista.
  5. Si otro dispositivo modificó el producto mientras tanto, se informa el conflicto mostrando el precio actualizado del servidor sin sobrescribir silenciosamente.

## RF-03 — Gestión completa de productos
- Cualquier trabajador puede registrar productos nuevos indicando nombre, precio inicial y unidad (`kg` o `und`).
- Cualquier trabajador puede modificar los datos de un producto existente (nombre, precio, unidad).
- Cualquier trabajador puede desactivar un producto (`is_active = false`, baja lógica) con confirmación clara.
- Cualquier trabajador puede reactivar un producto previamente desactivado desde la gestión de productos.
- No existe borrado físico de productos en la interfaz.

## RF-04 — Registro de pedidos
- Cualquier trabajador puede iniciar un nuevo pedido desde **Pedidos**.
- Buscar y seleccionar exclusivamente productos **activos** (`is_active = true`).
- Introducir manualmente el importe correspondiente a cada producto (`line_amount`).
- Agregar tantos productos activos como sea necesario (cada producto aparece una sola vez por pedido).
- Visualizar el importe individual de cada producto y el total calculado automáticamente a partir de la suma de los `line_amount`.
- Guardar el pedido de forma atómica asociando al trabajador seleccionado actualmente.

## RF-05 — Historial y detalle de pedidos
- Consultar el historial cronológico de todos los pedidos registrados mostrando como mínimo: fecha, hora, nombre del trabajador responsable y total del pedido (`S/`).
- Abrir cualquier pedido para consultar sus líneas: producto (nombre y unidad al momento del pedido) e importe individual (`line_amount`), más el total.

## RF-06 — Selección y cambio de trabajador
- Al abrir la aplicación por primera vez en un dispositivo (sin selección local guardada), mostrar la pantalla de selección de trabajador.
- Permitir elegir un nombre existente del catálogo compartido o registrar un nombre nuevo.
- Recordar localmente la selección para aperturas posteriores.
- Permitir cambiar de trabajador mediante una acción accesible desde la interfaz principal.
- Impedir la eliminación de nombres de trabajadores desde la aplicación.

## RF-07 — Sincronización y estados de experiencia de usuario
- Los cambios en productos, precios, desactivaciones, trabajadores y pedidos se sincronizan automáticamente entre dispositivos conectados.
- Todas las pantallas contemplan explícitamente los estados: `Loading`, `Success`, `Empty`, `Error`, `Offline`, `Syncing` y `UpdateConflict`.
- Nunca mostrar falsos estados de éxito ni ocultar contenido ya cargado detrás de pantallas bloqueantes cuando se realiza una resincronización.

---

# 4. REGLAS DEL NEGOCIO

1. **Igualdad operativa:** Todos los trabajadores poseen exactamente las mismas capacidades sobre productos, precios y pedidos. No existen roles ni cuentas administradoras.
2. **Identificación declarada:** La selección de trabajador es una declaración operativa de quién registra la operación; **no** constituye autenticación personal ni prueba criptográfica de identidad.
3. **Baja lógica obligatoria:** Ningún producto, trabajador ni pedido puede eliminarse físicamente desde la aplicación.
4. **Independencia del importe de pedido (`line_amount`):** El importe introducido para cada producto en un pedido es manual e independiente del precio de referencia del catálogo. No se calcula multiplicando precio × cantidad.
5. **Unicidad de producto por pedido:** Un mismo producto aparece como máximo una sola vez dentro de un mismo pedido.
6. **Exclusión de inactivos en nuevos pedidos:** Un producto con `is_active = false` no puede seleccionarse ni registrarse en un pedido nuevo, incluso si fue desactivado simultáneamente desde otro dispositivo.
7. **Inmutabilidad del historial:** Ninguna edición posterior de precio, nombre, unidad, estado de producto o nombre de trabajador puede alterar pedidos ya registrados.
8. **Sin sobrescritura silenciosa:** Si dos trabajadores editan el mismo producto concurrentemente, el segundo guardado detecta el conflicto, muestra el estado actualizado y permite revisar antes de volver a guardar.

---

# 5. GESTIÓN DE TRABAJADORES

- **Sin inicio de sesión tradicional:** No se solicitan correos electrónicos, contraseñas, PIN personales ni cuentas de usuario.
- **Catálogo compartido:** Los nombres de los trabajadores se almacenan de forma compartida (`profiles`). Al agregar un nombre nuevo, se normalizan espacios sobrantes y se evita registrar duplicados por diferencias de mayúsculas/minúsculas o espacios (por ejemplo, `"Juan"` y `" juan  "`).
- **Persistencia local:** El dispositivo recuerda el trabajador seleccionado mediante almacenamiento local (`DataStore`).
- **Cambio de trabajador:** Accesible en cualquier momento desde la interfaz principal sin perder datos sincronizados.
- **Sin eliminación:** Los nombres registrados no pueden eliminarse desde la aplicación para preservar las referencias históricas.

---

# 6. GESTIÓN DE PRODUCTOS Y PRECIOS

Cada producto gestiona la siguiente información:

| Campo funcional | Descripción |
|---|---|
| Identificador único | UUID generado en servidor |
| Nombre | Nombre descriptivo del producto (no vacío) |
| Unidad de comercialización | Kilogramo (`kg`) o Unidad (`und`), seleccionable al crear y editable |
| Precio actual | Precio de referencia vigente en PEN (`S/`) |
| Estado | Activo (`true`) o Inactivo (`false`) |
| Versión | Contador de control optimista de concurrencia |
| Fechas | Fecha de creación y última actualización |
| Último trabajador | Trabajador que realizó la última modificación |

### Comportamiento de desactivación y reactivación
- Al desactivar (`is_active = false`), el producto sale del listado principal de precios y queda bloqueado para nuevos pedidos, conservándose en la base de datos para integridad histórica.
- Dentro de la gestión de productos existe una vista/filtro para consultar productos desactivados y reactivarlos (`is_active = true`) cuando vuelvan a comercializarse.

---

# 7. CREACIÓN Y CONSULTA DE PEDIDOS

### Flujo de creación
1. Ingresar al destino **Pedidos** y pulsar **Nuevo pedido**.
2. Buscar y seleccionar productos activos del catálogo.
3. Introducir manualmente el `line_amount` (`S/`) de cada producto seleccionado.
4. Agregar o retirar productos del borrador antes de confirmar (sin duplicar productos).
5. Revisar los importes individuales y el total calculado automáticamente como suma de los `line_amount`.
6. Confirmar y guardar el pedido.

### Información conservada por pedido
- **Cabecera (`orders`):** identificador, fecha, hora, trabajador responsable (`worker_id`), nombre del trabajador al momento del pedido (`worker_name_snapshot`), total (`total_amount`) y estado (`registered`).
- **Detalle (`order_items`):** identificador, pedido asociado (`order_id`), producto relacionado (`product_id`), nombre del producto al momento del pedido (`product_name_snapshot`), unidad al momento del pedido (`unit_snapshot`) e importe manual (`line_amount`).

---

# 8. REGLAS MONETARIAS DESDE LA PERSPECTIVA FUNCIONAL

- **Moneda única:** Sol peruano (PEN), mostrado siempre con el prefijo `S/` y dos decimales (ejemplo: `S/ 10.99`, `S/ 0.00`).
- **Regla única de entrada (Android y PostgreSQL):**
  - El valor debe ser numérico y finito (se rechazan valores vacíos, no numéricos, `NaN`, `Infinity` y `-Infinity`).
  - No se permiten valores negativos (mínimo permitido: `0.00`).
  - Importe máximo permitido: `9999999999.99`.
  - Se admiten como máximo **dos decimales**. Cualquier entrada con más de dos decimales (ejemplo: `10.999`) **se rechaza explícitamente**; nunca se redondea silenciosamente.
- **Exactitud:** El total de un pedido es siempre la suma decimal exacta de sus `line_amount`, calculada y validada de forma autoritativa en el servidor.

---

# 9. INTEGRIDAD HISTÓRICA

Los pedidos registrados y sus detalles son **inmutables** desde la operación normal de la aplicación:

- Cambiar el precio actual de un producto **jamás** modifica el `line_amount` ni el `total_amount` de pedidos anteriores.
- Renombrar un producto o cambiar su unidad **jamás** altera `product_name_snapshot` ni `unit_snapshot` de pedidos anteriores.
- Desactivar un producto **jamás** oculta ni rompe su visualización en pedidos históricos.
- Un cambio futuro en el nombre de un trabajador **jamás** altera `worker_name_snapshot` en pedidos históricos.
- No existen operaciones de edición o eliminación de pedidos registrados ni borrados en cascada destructivos.

---

# 10. NAVEGACIÓN PRINCIPAL

La navegación principal cuenta exclusivamente con **dos destinos**:

1. **Precios**
2. **Pedidos**

La barra de navegación inferior es una implementación original (*clean-room*) en Jetpack Compose (`YupayFloatingNavBar`, `YupayBottomScrim`, `YupayIcons`) inspirada conceptualmente en barras flotantes modernas estilo iOS, sin copiar código ni fragmentos del repositorio de referencia bajo licencia GPL-3.0 (`israelhuamanh/compose-ios-liquid-glass-navbar`).

Requisitos de navegación:
- Integración limpia con Navigation Compose y estado de selección preservado.
- Respeto estricto de insets del sistema (*edge-to-edge*) y holgura inferior en todas las listas desplazables.
- Accesibilidad completa (objetivos táctiles mínimos de `48.dp`, etiquetas legibles y `contentDescription`).
- Adaptación a distintos tamaños de pantalla y escalado de texto del sistema.

---

# 11. DIRECCIÓN VISUAL

Dirección artística: **Fresh Market — Minimal Editorial**, guiada por los criterios de accesibilidad, jerarquía y oficio de `apple-design-skill` adaptados nativamente a Jetpack Compose y Material 3.

### Principios clave
- **Paleta:** fondos crema o blanco cálido; verde bosque profundo reservado exclusivamente para acciones principales, estado activo y confirmaciones clave (no teñir toda la interfaz de verde); acentos naturales y semánticos con contraste WCAG AA.
- **Jerarquía editorial:** precios como protagonistas con dígitos tabulares (`tnum`), nombres claros, unidades discretas pero inmediatas y divisores finos.
- **Moderación estructural:** uso moderado de tarjetas, sombras muy discretas, espaciado consistente y sin exceso de gradientes, ornamentos ni apariencia de hoja de cálculo.
- **Accesibilidad:** objetivos táctiles mínimos de `48.dp × 48.dp`, soporte de escalado tipográfico (`sp`) sin truncar precios ni acciones, y estados comunicados siempre con icono + texto (nunca solo color).

---

# 12. RESTRICCIONES Y FUNCIONALIDADES EXCLUIDAS

Quedan expresamente **fuera del alcance** de YupayApp:
- Inicio de sesión con correo/contraseña, cuentas personales verificadas o roles administrativos.
- Módulos de administración, paneles de control (dashboards), estadísticas, gráficos o reportes financieros.
- Cálculo automático de pedidos mediante multiplicación de precio × cantidad o gestión de inventario/stock.
- Eliminación física de productos, trabajadores o pedidos desde la interfaz.
- Terceros destinos en la navegación principal.
- Reutilización de código fuente bajo licencia GPL-3.0 sin aprobación explícita de distribución bajo esa licencia.

---

# 13. CRITERIOS DE ACEPTACIÓN FUNCIONALES

YupayApp cumplirá su especificación funcional cuando:

1. Dos o más dispositivos operen sobre el mismo catálogo compartido de productos, trabajadores y pedidos.
2. Cualquier trabajador pueda buscar productos, editar precios inline (con Guardar/Cancelar), crear productos, modificarlos, desactivarlos lógicamente y reactivarlos.
3. Las actualizaciones de precios, productos, trabajadores y pedidos se reflejen automáticamente en otros dispositivos conectados mediante sincronización en tiempo real.
4. Dos ediciones simultáneas sobre el mismo producto jamás se sobrescriban silenciosamente: se detecta el conflicto, se muestra el precio actualizado y se permite revisar y reintentar.
5. Los productos desactivados no aparezcan en el listado habitual de precios ni puedan registrarse en nuevos pedidos (incluso ante desactivación concurrente).
6. Los pedidos se registren únicamente con productos activos, sin duplicados, con `line_amount` manuales válidos (máximo 2 decimales, sin redondeos silenciosos) y total exacto calculado a partir de los importes individuales.
7. Todos los pedidos históricos y sus detalles permanezcan intactos ante cualquier cambio posterior de precio, nombre, unidad, estado de producto o trabajador.
8. El trabajador pueda seleccionarse al primer inicio, agregarse sin duplicados, recordarse localmente y cambiarse en cualquier momento sin login tradicional ni eliminación de perfiles.
9. La interfaz respete la dirección **Fresh Market — Minimal Editorial**, sea accesible y maneje claramente los estados `Loading`, `Success`, `Empty`, `Error`, `Offline`, `Syncing` y `UpdateConflict`.
