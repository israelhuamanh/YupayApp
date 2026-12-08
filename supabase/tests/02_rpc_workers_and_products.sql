BEGIN;

SELECT plan(31);

SET LOCAL ROLE authenticated;
SELECT set_config(
    'request.jwt.claims',
    '{"sub":"22222222-2222-4222-8222-222222222222","role":"authenticated"}',
    true
);
SELECT set_config('request.jwt.claim.sub', '22222222-2222-4222-8222-222222222222', true);

-- ============================================================================
-- 1. create_worker_profile: normalización, unicidad y límites
-- ============================================================================
CREATE TEMP TABLE _ctx (
    worker_id  uuid,
    product_id uuid
);

DO $$
DECLARE
    v_w public.profiles;
BEGIN
    v_w := public.create_worker_profile('  María   Gómez  ');
    INSERT INTO _ctx (worker_id) VALUES (v_w.id);
END
$$;

SELECT is(
    (SELECT display_name FROM public.profiles WHERE id = (SELECT worker_id FROM _ctx)),
    'María Gómez',
    'create_worker_profile trims and collapses internal whitespace'
);

SELECT is(
    (SELECT created_by_device_id FROM public.profiles WHERE id = (SELECT worker_id FROM _ctx)),
    '22222222-2222-4222-8222-222222222222'::uuid,
    'create_worker_profile records auth.uid() in created_by_device_id'
);

SELECT throws_ok(
    $$SELECT public.create_worker_profile('maría   gómez')$$,
    '23505', NULL,
    'create_worker_profile rejects normalized duplicate worker name'
);

SELECT throws_ok(
    $$SELECT public.create_worker_profile('A')$$,
    '22023', NULL,
    'create_worker_profile rejects display name shorter than 2 chars'
);

SELECT throws_ok(
    $$SELECT public.create_worker_profile(repeat('a', 61))$$,
    '22023', NULL,
    'create_worker_profile rejects display name longer than 60 chars'
);

-- ============================================================================
-- 2. create_product: creación válida y matriz monetaria estricta
-- ============================================================================
DO $$
DECLARE
    v_p public.products;
BEGIN
    v_p := public.create_product('  Papa   Amarilla ', 4.50, 'kg', (SELECT worker_id FROM _ctx));
    UPDATE _ctx SET product_id = v_p.id;
END
$$;

SELECT is(
    (SELECT name FROM public.products WHERE id = (SELECT product_id FROM _ctx)),
    'Papa Amarilla',
    'create_product normalizes product name'
);
SELECT is(
    (SELECT version FROM public.products WHERE id = (SELECT product_id FROM _ctx)),
    1::bigint,
    'create_product starts at version 1'
);
SELECT is(
    (SELECT is_active FROM public.products WHERE id = (SELECT product_id FROM _ctx)),
    true,
    'create_product starts active'
);

-- Límites válidos: 0.00, 10.99 y 9999999999.99
SELECT lives_ok(
    $$SELECT public.create_product('Cebolla Cero', 0.00, 'kg', (SELECT worker_id FROM _ctx))$$,
    'create_product accepts 0.00'
);
SELECT lives_ok(
    $$SELECT public.create_product('Cebolla Normal', 10.99, 'und', (SELECT worker_id FROM _ctx))$$,
    'create_product accepts 10.99'
);
SELECT lives_ok(
    $$SELECT public.create_product('Cebolla Max', 9999999999.99, 'kg', (SELECT worker_id FROM _ctx))$$,
    'create_product accepts 9999999999.99'
);

-- Matriz monetaria de rechazos obligatorios (Sección 9.3)
SELECT throws_ok(
    $$SELECT public.create_product('Bad', 'NaN'::numeric, 'kg', (SELECT worker_id FROM _ctx))$$,
    '22023', NULL, 'create_product rejects NaN'
);
SELECT throws_ok(
    $$SELECT public.create_product('Bad', 'Infinity'::numeric, 'kg', (SELECT worker_id FROM _ctx))$$,
    '22023', NULL, 'create_product rejects Infinity'
);
SELECT throws_ok(
    $$SELECT public.create_product('Bad', '-Infinity'::numeric, 'kg', (SELECT worker_id FROM _ctx))$$,
    '22023', NULL, 'create_product rejects -Infinity'
);
SELECT throws_ok(
    $$SELECT public.create_product('Bad', -0.01, 'kg', (SELECT worker_id FROM _ctx))$$,
    '22023', NULL, 'create_product rejects -0.01'
);
SELECT throws_ok(
    $$SELECT public.create_product('Bad', 10.999, 'kg', (SELECT worker_id FROM _ctx))$$,
    '22023', NULL, 'create_product rejects 10.999 (no silent rounding)'
);
SELECT throws_ok(
    $$SELECT public.create_product('Bad', 10.990, 'kg', (SELECT worker_id FROM _ctx))$$,
    '22023', NULL, 'create_product rejects 10.990 (trailing zero scale=3)'
);
SELECT throws_ok(
    $$SELECT public.create_product('Bad', 10.9900, 'kg', (SELECT worker_id FROM _ctx))$$,
    '22023', NULL, 'create_product rejects 10.9900 (trailing zeros scale=4)'
);
SELECT throws_ok(
    $$SELECT public.create_product('Bad', 10.900, 'kg', (SELECT worker_id FROM _ctx))$$,
    '22023', NULL, 'create_product rejects 10.900 (trailing zeros scale=3)'
);
SELECT throws_ok(
    $$SELECT public.create_product('Bad', 10.000, 'kg', (SELECT worker_id FROM _ctx))$$,
    '22023', NULL, 'create_product rejects 10.000 (trailing zeros scale=3)'
);
SELECT throws_ok(
    $$SELECT public.create_product('Bad', 10000000000, 'kg', (SELECT worker_id FROM _ctx))$$,
    '22023', NULL, 'create_product rejects 10000000000 (exceeds NUMERIC(12,2))'
);
SELECT throws_ok(
    $$SELECT public.create_product('Bad', 5.00, 'caja', (SELECT worker_id FROM _ctx))$$,
    '22023', NULL, 'create_product rejects invalid unit'
);

-- ============================================================================
-- 3. update_product_with_version: UPDATED, CONFLICT, NOT_FOUND, baja/reactivación
-- ============================================================================
SELECT is(
    (public.update_product_with_version(
        (SELECT product_id FROM _ctx), 1, 'Papa Amarilla', 5.20, 'kg', true, (SELECT worker_id FROM _ctx)
    ))->>'status',
    'UPDATED',
    'update_product_with_version returns UPDATED when expected_version matches'
);

SELECT is(
    (SELECT version FROM public.products WHERE id = (SELECT product_id FROM _ctx)),
    2::bigint,
    'update_product_with_version increments version to 2'
);

SELECT is(
    (public.update_product_with_version(
        (SELECT product_id FROM _ctx), 1, 'Papa Amarilla', 6.00, 'kg', true, (SELECT worker_id FROM _ctx)
    ))->>'status',
    'CONFLICT',
    'update_product_with_version returns CONFLICT on stale expected_version'
);

SELECT is(
    ((public.update_product_with_version(
        (SELECT product_id FROM _ctx), 1, 'Papa Amarilla', 6.00, 'kg', true, (SELECT worker_id FROM _ctx)
    ))->'current_product'->>'version')::bigint,
    2::bigint,
    'CONFLICT payload returns latest current_product version'
);

SELECT is(
    (public.update_product_with_version(
        '99999999-9999-4999-8999-999999999999'::uuid, 1, 'X', 1.00, 'kg', true, (SELECT worker_id FROM _ctx)
    ))->>'status',
    'NOT_FOUND',
    'update_product_with_version returns NOT_FOUND for missing product'
);

-- Baja lógica y reactivación
SELECT is(
    ((public.update_product_with_version(
        (SELECT product_id FROM _ctx), 2, 'Papa Amarilla', 5.20, 'kg', false, (SELECT worker_id FROM _ctx)
    ))->'product'->>'is_active')::boolean,
    false,
    'update_product_with_version supports soft deactivation'
);

SELECT is(
    ((public.update_product_with_version(
        (SELECT product_id FROM _ctx), 3, 'Papa Amarilla', 5.20, 'kg', true, (SELECT worker_id FROM _ctx)
    ))->'product'->>'is_active')::boolean,
    true,
    'update_product_with_version supports reactivation'
);

-- Rechazos monetarios en update_product_with_version
SELECT throws_ok(
    $$SELECT public.update_product_with_version(
        (SELECT product_id FROM _ctx), 4, 'Papa Amarilla', 10.990, 'kg', true, (SELECT worker_id FROM _ctx)
    )$$,
    '22023', NULL, 'update_product_with_version rejects 10.990'
);
SELECT throws_ok(
    $$SELECT public.update_product_with_version(
        (SELECT product_id FROM _ctx), 4, 'Papa Amarilla', 10.999, 'kg', true, (SELECT worker_id FROM _ctx)
    )$$,
    '22023', NULL, 'update_product_with_version rejects 10.999'
);

RESET ROLE;

SELECT * FROM finish();
ROLLBACK;
