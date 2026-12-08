BEGIN;

SELECT plan(34);

SET LOCAL ROLE authenticated;
SELECT set_config(
    'request.jwt.claims',
    '{"sub":"33333333-3333-4333-8333-333333333333","role":"authenticated"}',
    true
);
SELECT set_config('request.jwt.claim.sub', '33333333-3333-4333-8333-333333333333', true);

CREATE TEMP TABLE _ctx (
    worker_id    uuid,
    prod_a_id    uuid,
    prod_b_id    uuid,
    prod_inact   uuid,
    order_id     uuid
);

DO $$
DECLARE
    v_w  public.profiles;
    v_pa public.products;
    v_pb public.products;
    v_pi public.products;
BEGIN
    v_w  := public.create_worker_profile('Carlos Quispe');
    v_pa := public.create_product('Zanahoria', 3.40, 'kg', v_w.id);
    v_pb := public.create_product('Lechuga', 2.00, 'und', v_w.id);
    v_pi := public.create_product('Producto Inactivo', 4.00, 'kg', v_w.id);
    PERFORM public.update_product_with_version(v_pi.id, 1, 'Producto Inactivo', 4.00, 'kg', false, v_w.id);
    INSERT INTO _ctx (worker_id, prod_a_id, prod_b_id, prod_inact)
    VALUES (v_w.id, v_pa.id, v_pb.id, v_pi.id);
END
$$;

-- ============================================================================
-- 1. Creación válida de pedido + snapshots en servidor + inmutabilidad tras editar producto
-- ============================================================================
DO $$
DECLARE
    v_res jsonb;
BEGIN
    v_res := public.create_order(
        (SELECT worker_id FROM _ctx),
        pg_catalog.jsonb_build_array(
            pg_catalog.jsonb_build_object('product_id', (SELECT prod_a_id FROM _ctx)::text, 'line_amount', '12.50'),
            pg_catalog.jsonb_build_object('product_id', (SELECT prod_b_id FROM _ctx)::text, 'line_amount', 7.25)
        )
    );
    UPDATE _ctx SET order_id = (v_res->'order'->>'id')::uuid;
END
$$;

SELECT is(
    (SELECT total_amount FROM public.orders WHERE id = (SELECT order_id FROM _ctx)),
    19.75::numeric(12,2),
    'create_order computes exact total_amount on server'
);
SELECT is(
    (SELECT worker_name_snapshot FROM public.orders WHERE id = (SELECT order_id FROM _ctx)),
    'Carlos Quispe',
    'create_order snapshots worker display_name on server'
);
SELECT is(
    (SELECT count(*)::int FROM public.order_items WHERE order_id = (SELECT order_id FROM _ctx)),
    2,
    'create_order inserts all order_items atomically'
);

-- Editar nombre, unidad y precio del producto A y verificar que el snapshot histórico permanece intacto
SELECT is(
    (public.update_product_with_version(
        (SELECT prod_a_id FROM _ctx), 1, 'Zanahoria Orgánica', 9.90, 'und', true, (SELECT worker_id FROM _ctx)
    ))->>'status',
    'UPDATED',
    'product update succeeds after order creation'
);
SELECT is(
    (SELECT product_name_snapshot FROM public.order_items
      WHERE order_id = (SELECT order_id FROM _ctx)
        AND product_id = (SELECT prod_a_id FROM _ctx)),
    'Zanahoria',
    'historical product_name_snapshot remains unchanged after product rename'
);
SELECT is(
    (SELECT unit_snapshot FROM public.order_items
      WHERE order_id = (SELECT order_id FROM _ctx)
        AND product_id = (SELECT prod_a_id FROM _ctx)),
    'kg',
    'historical unit_snapshot remains unchanged after product unit change'
);

-- ============================================================================
-- 2. Validaciones controladas de JSON, UUID, duplicados e inactivos
-- ============================================================================
SELECT throws_ok(
    $$SELECT public.create_order((SELECT worker_id FROM _ctx), '{}'::jsonb)$$,
    '22023', NULL, 'create_order rejects non-array JSON'
);
SELECT throws_ok(
    $$SELECT public.create_order((SELECT worker_id FROM _ctx), '[]'::jsonb)$$,
    '22023', NULL, 'create_order rejects empty array'
);
SELECT throws_ok(
    $$SELECT public.create_order((SELECT worker_id FROM _ctx), '[123]'::jsonb)$$,
    '22023', NULL, 'create_order rejects non-object element'
);
SELECT throws_ok(
    $$SELECT public.create_order((SELECT worker_id FROM _ctx), '[{"line_amount": 5.00}]'::jsonb)$$,
    '22023', NULL, 'create_order rejects missing product_id'
);
SELECT throws_ok(
    $$SELECT public.create_order((SELECT worker_id FROM _ctx), pg_catalog.jsonb_build_array(pg_catalog.jsonb_build_object('product_id', (SELECT prod_a_id FROM _ctx)::text)))$$,
    '22023', NULL, 'create_order rejects missing line_amount'
);
SELECT throws_ok(
    $$SELECT public.create_order((SELECT worker_id FROM _ctx), '[{"product_id":"not-a-uuid","line_amount":5.00}]'::jsonb)$$,
    '22023', NULL, 'create_order rejects invalid UUID format cleanly'
);
SELECT throws_ok(
    $$SELECT public.create_order((SELECT worker_id FROM _ctx), pg_catalog.jsonb_build_array(
        pg_catalog.jsonb_build_object('product_id', (SELECT prod_a_id FROM _ctx)::text, 'line_amount', 5.00),
        pg_catalog.jsonb_build_object('product_id', (SELECT prod_a_id FROM _ctx)::text, 'line_amount', 2.00)
    ))$$,
    '22023', NULL, 'create_order rejects duplicate product_id'
);
SELECT throws_ok(
    $$SELECT public.create_order((SELECT worker_id FROM _ctx), pg_catalog.jsonb_build_array(
        pg_catalog.jsonb_build_object('product_id', (SELECT prod_inact FROM _ctx)::text, 'line_amount', 5.00)
    ))$$,
    '22023', NULL, 'create_order rejects inactive product'
);
SELECT throws_ok(
    $$SELECT public.create_order((SELECT worker_id FROM _ctx), '[{"product_id":"88888888-8888-4888-8888-888888888888","line_amount":5.00}]'::jsonb)$$,
    '22023', NULL, 'create_order rejects non-existent product'
);
SELECT throws_ok(
    $$SELECT public.create_order('88888888-8888-4888-8888-888888888888'::uuid, pg_catalog.jsonb_build_array(
        pg_catalog.jsonb_build_object('product_id', (SELECT prod_a_id FROM _ctx)::text, 'line_amount', 5.00)
    ))$$,
    '22023', NULL, 'create_order rejects non-existent worker'
);
SELECT throws_ok(
    $$SELECT public.create_order((SELECT worker_id FROM _ctx), pg_catalog.jsonb_build_array(
        pg_catalog.jsonb_build_object('product_id', (SELECT prod_a_id FROM _ctx)::text, 'line_amount', NULL)
    ))$$,
    '22023', NULL, 'create_order rejects null line_amount'
);
SELECT throws_ok(
    $$SELECT public.create_order((SELECT worker_id FROM _ctx), pg_catalog.jsonb_build_array(
        pg_catalog.jsonb_build_object('product_id', (SELECT prod_a_id FROM _ctx)::text, 'line_amount', true)
    ))$$,
    '22023', NULL, 'create_order rejects boolean line_amount'
);

-- ============================================================================
-- 3. Matriz monetaria en create_order (números JSON y strings JSON)
-- ============================================================================
SELECT lives_ok(
    $$SELECT public.create_order((SELECT worker_id FROM _ctx), pg_catalog.jsonb_build_array(
        pg_catalog.jsonb_build_object('product_id', (SELECT prod_a_id FROM _ctx)::text, 'line_amount', 0.00)
    ))$$,
    'create_order accepts JSON numeric 0.00'
);
SELECT lives_ok(
    $$SELECT public.create_order((SELECT worker_id FROM _ctx), pg_catalog.jsonb_build_array(
        pg_catalog.jsonb_build_object('product_id', (SELECT prod_a_id FROM _ctx)::text, 'line_amount', 9999999999.99)
    ))$$,
    'create_order accepts JSON numeric 9999999999.99'
);

-- Números JSON con más de 2 decimales (incluyendo ceros finales)
SELECT throws_ok(
    $$SELECT public.create_order((SELECT worker_id FROM _ctx), ('[{"product_id":"' || (SELECT prod_a_id FROM _ctx)::text || '","line_amount":10.999}]')::jsonb)$$,
    '22023', NULL, 'create_order rejects JSON numeric 10.999'
);
SELECT throws_ok(
    $$SELECT public.create_order((SELECT worker_id FROM _ctx), ('[{"product_id":"' || (SELECT prod_a_id FROM _ctx)::text || '","line_amount":10.990}]')::jsonb)$$,
    '22023', NULL, 'create_order rejects JSON numeric 10.990'
);
SELECT throws_ok(
    $$SELECT public.create_order((SELECT worker_id FROM _ctx), ('[{"product_id":"' || (SELECT prod_a_id FROM _ctx)::text || '","line_amount":10.9900}]')::jsonb)$$,
    '22023', NULL, 'create_order rejects JSON numeric 10.9900'
);
SELECT throws_ok(
    $$SELECT public.create_order((SELECT worker_id FROM _ctx), ('[{"product_id":"' || (SELECT prod_a_id FROM _ctx)::text || '","line_amount":10.900}]')::jsonb)$$,
    '22023', NULL, 'create_order rejects JSON numeric 10.900'
);
SELECT throws_ok(
    $$SELECT public.create_order((SELECT worker_id FROM _ctx), ('[{"product_id":"' || (SELECT prod_a_id FROM _ctx)::text || '","line_amount":10.000}]')::jsonb)$$,
    '22023', NULL, 'create_order rejects JSON numeric 10.000'
);
SELECT throws_ok(
    $$SELECT public.create_order((SELECT worker_id FROM _ctx), ('[{"product_id":"' || (SELECT prod_a_id FROM _ctx)::text || '","line_amount":-0.01}]')::jsonb)$$,
    '22023', NULL, 'create_order rejects JSON numeric -0.01'
);
SELECT throws_ok(
    $$SELECT public.create_order((SELECT worker_id FROM _ctx), ('[{"product_id":"' || (SELECT prod_a_id FROM _ctx)::text || '","line_amount":10000000000}]')::jsonb)$$,
    '22023', NULL, 'create_order rejects JSON numeric 10000000000'
);

-- Strings JSON con más de 2 decimales y especiales
SELECT throws_ok(
    $$SELECT public.create_order((SELECT worker_id FROM _ctx), pg_catalog.jsonb_build_array(
        pg_catalog.jsonb_build_object('product_id', (SELECT prod_a_id FROM _ctx)::text, 'line_amount', '10.990')
    ))$$,
    '22023', NULL, 'create_order rejects JSON string 10.990'
);
SELECT throws_ok(
    $$SELECT public.create_order((SELECT worker_id FROM _ctx), pg_catalog.jsonb_build_array(
        pg_catalog.jsonb_build_object('product_id', (SELECT prod_a_id FROM _ctx)::text, 'line_amount', '10.9900')
    ))$$,
    '22023', NULL, 'create_order rejects JSON string 10.9900'
);
SELECT throws_ok(
    $$SELECT public.create_order((SELECT worker_id FROM _ctx), pg_catalog.jsonb_build_array(
        pg_catalog.jsonb_build_object('product_id', (SELECT prod_a_id FROM _ctx)::text, 'line_amount', '10.000')
    ))$$,
    '22023', NULL, 'create_order rejects JSON string 10.000'
);
SELECT throws_ok(
    $$SELECT public.create_order((SELECT worker_id FROM _ctx), pg_catalog.jsonb_build_array(
        pg_catalog.jsonb_build_object('product_id', (SELECT prod_a_id FROM _ctx)::text, 'line_amount', 'NaN')
    ))$$,
    '22023', NULL, 'create_order rejects JSON string NaN'
);

-- ============================================================================
-- 4. Desbordamiento de total > 9999999999.99 y rollback atómico
-- ============================================================================
CREATE TEMP TABLE _counts_before AS
SELECT
    (SELECT count(*)::int FROM public.orders)      AS orders_count,
    (SELECT count(*)::int FROM public.order_items) AS items_count;

SELECT throws_ok(
    $$SELECT public.create_order((SELECT worker_id FROM _ctx), pg_catalog.jsonb_build_array(
        pg_catalog.jsonb_build_object('product_id', (SELECT prod_a_id FROM _ctx)::text, 'line_amount', 6000000000.00),
        pg_catalog.jsonb_build_object('product_id', (SELECT prod_b_id FROM _ctx)::text, 'line_amount', 6000000000.00)
    ))$$,
    '22023', NULL, 'create_order rejects sum overflow 6000000000.00 + 6000000000.00'
);

SELECT is(
    (SELECT count(*)::int FROM public.orders),
    (SELECT orders_count FROM _counts_before),
    'total overflow inserts zero rows into public.orders (atomic rollback)'
);
SELECT is(
    (SELECT count(*)::int FROM public.order_items),
    (SELECT items_count FROM _counts_before),
    'total overflow inserts zero rows into public.order_items (atomic rollback)'
);

RESET ROLE;

SELECT * FROM finish();
ROLLBACK;
