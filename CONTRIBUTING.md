# Guía de contribución — YupayApp

¡Gracias por tu interés en contribuir a **YupayApp**! Para mantener la calidad técnica, seguridad y coherencia visual del proyecto, sigue estas pautas.

## Flujo de trabajo

1. Crea una rama descriptiva desde `main`:
   - `feat/...` para nuevas funcionalidades
   - `fix/...` para corrección de errores
   - `docs/...` para documentación
   - `test/...` para pruebas
2. Realiza commits claros y enfocados siguiendo el estilo **Conventional Commits** (`feat(prices): ...`, `fix(ui): ...`, `test(orders): ...`).
3. Asegúrate de que todas las pruebas unitarias y la compilación pasen antes de abrir un Pull Request:
   ```bash
   ./gradlew testDebugUnitTest assembleDebug
   ```
4. Abre un Pull Request hacia `main` completando la plantilla correspondiente.

## Reglas de arquitectura y calidad

- **Límites de capas:** `domain` y `feature/*/presentation` **no** deben importar `io.github.jan.supabase`, `io.ktor`, `com.yupay.app.data` ni `com.yupay.app.core.network` (verificado por `ArchitectureBoundaryTest`).
- **Cálculos monetarios:** usa siempre `BigDecimal` (`MoneyUtils`); nunca uses `Float` o `Double` para precios o importes.
- **Base de datos y seguridad:** toda escritura desde Android debe pasar por funciones RPC `SECURITY DEFINER` con `SET search_path = ''` y validación estricta en PostgreSQL.
- **Secretos:** nunca incluyas claves privadas, tokens ni `local.properties` en commits o Pull Requests.
