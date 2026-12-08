#!/usr/bin/env bash
# YupayApp — Prueba real de concurrencia PostgreSQL con 2 conexiones independientes
# Verifica que SELECT ... FOR SHARE en public.create_order bloquea y espera ante una
# desactivación concurrente en public.update_product_with_version, y que tras COMMIT
# de la desactivación, EPQ reevalúa is_active = false y rechaza el pedido atómicamente.
#
# Uso:
#   DATABASE_URL="postgresql://postgres:postgres@127.0.0.1:54322/postgres" \
#     bash supabase/tests/integration/test_order_deactivation_concurrency.sh

set -euo pipefail

DATABASE_URL="${DATABASE_URL:-postgresql://postgres:postgres@127.0.0.1:54322/postgres}"
AUTH_UID="44444444-4444-4444-8444-444444444444"
AUTH_CLAIMS="{\"sub\":\"$AUTH_UID\",\"role\":\"authenticated\"}"

if ! command -v psql >/dev/null 2>&1; then
  echo "ERROR: psql no está instalado en PATH." >&2
  exit 1
fi

TMP_DIR="$(mktemp -d)"
CONN_A_LOG="$TMP_DIR/conn_a.log"
CONN_B_LOG="$TMP_DIR/conn_b.log"
CONN_B_EXIT="$TMP_DIR/conn_b.exit"
cleanup() {
  rm -rf "$TMP_DIR"
}
trap cleanup EXIT

echo "[1/5] Sembrando trabajador y producto de prueba..."
SUFFIX="$(date +%s%N)"
SEED_OUT="$(psql "$DATABASE_URL" -v ON_ERROR_STOP=1 -tA <<SQL
BEGIN;
SET LOCAL ROLE authenticated;
SELECT set_config('request.jwt.claims', '$AUTH_CLAIMS', true);
SELECT set_config('request.jwt.claim.sub', '$AUTH_UID', true);
WITH w AS (
    SELECT (public.create_worker_profile('Concurrencia $SUFFIX')).id AS worker_id
),
p AS (
    SELECT (public.create_product('Producto Concurrencia $SUFFIX', 8.50, 'kg', w.worker_id)).id AS product_id,
           w.worker_id
      FROM w
)
SELECT worker_id || '|' || product_id FROM p;
COMMIT;
SQL
)"
SEED_LINE="$(echo "$SEED_OUT" | grep '|' | tail -n 1)"
WORKER_ID="${SEED_LINE%%|*}"
PRODUCT_ID="${SEED_LINE##*|}"

echo "      worker_id=$WORKER_ID product_id=$PRODUCT_ID"

echo "[2/5] Conexión A: inicia transacción de desactivación (sin COMMIT durante 3s)..."
(
  psql "$DATABASE_URL" -v ON_ERROR_STOP=1 >"$CONN_A_LOG" 2>&1 <<SQL
BEGIN;
SET LOCAL ROLE authenticated;
SELECT set_config('request.jwt.claims', '$AUTH_CLAIMS', true);
SELECT set_config('request.jwt.claim.sub', '$AUTH_UID', true);
SELECT public.update_product_with_version(
    '$PRODUCT_ID'::uuid,
    1,
    'Producto Concurrencia $SUFFIX',
    8.50,
    'kg',
    false,
    '$WORKER_ID'::uuid
);
SELECT pg_catalog.pg_sleep(3);
COMMIT;
SQL
) &
PID_A=$!

# Esperar brevemente para que Conexión A adquiera el lock exclusivo sobre el producto
sleep 0.7

echo "[3/5] Conexión B: intenta create_order sobre el mismo producto (debe bloquear en FOR SHARE)..."
(
  set +e
  psql "$DATABASE_URL" -v ON_ERROR_STOP=1 >"$CONN_B_LOG" 2>&1 <<SQL
BEGIN;
SET LOCAL ROLE authenticated;
SELECT set_config('request.jwt.claims', '$AUTH_CLAIMS', true);
SELECT set_config('request.jwt.claim.sub', '$AUTH_UID', true);
SELECT public.create_order(
    '$WORKER_ID'::uuid,
    '[{"product_id":"$PRODUCT_ID","line_amount":15.00}]'::jsonb
);
COMMIT;
SQL
  echo "$?" >"$CONN_B_EXIT"
) &
PID_B=$!

# Comprobar que Conexión B está efectivamente bloqueada esperando lock
sleep 0.7
WAITING_COUNT="$(psql "$DATABASE_URL" -tA -c "
  SELECT count(*)
    FROM pg_catalog.pg_stat_activity
   WHERE wait_event_type = 'Lock'
     AND query ILIKE '%create_order%'
     AND state = 'active';
")"
echo "      Conexiones create_order esperando Lock (FOR SHARE): $WAITING_COUNT"

echo "[4/5] Esperando COMMIT de Conexión A y resolución de Conexión B..."
wait "$PID_A"
wait "$PID_B"

B_CODE="$(cat "$CONN_B_EXIT")"
echo "      Código de salida Conexión B: $B_CODE"
echo "      Salida Conexión B:"
sed 's/^/        /' "$CONN_B_LOG"

echo "[5/5] Verificando invariantes finales..."
ORDER_COUNT="$(psql "$DATABASE_URL" -tA -c "
  SELECT count(*)
    FROM public.order_items
   WHERE product_id = '$PRODUCT_ID'::uuid;
")"

if [[ "$WAITING_COUNT" -lt 1 ]]; then
  echo "FAIL: No se observó espera en Lock (FOR SHARE) en Conexión B." >&2
  exit 1
fi

if [[ "$B_CODE" -eq 0 ]]; then
  echo "FAIL: Conexión B debió fallar al reevaluar is_active = false tras COMMIT de Conexión A." >&2
  exit 1
fi

if ! grep -qi "Product is inactive" "$CONN_B_LOG"; then
  echo "FAIL: Conexión B falló, pero no con el error esperado 'Product is inactive'." >&2
  exit 1
fi

if [[ "$ORDER_COUNT" -ne 0 ]]; then
  echo "FAIL: Se insertaron $ORDER_COUNT filas en order_items para un producto desactivado." >&2
  exit 1
fi

echo "PASS: Concurrencia FOR SHARE + EPQ verificada (Conexión B esperó lock, falló con 'Product is inactive' y 0 filas insertadas)."
