BEGIN;

SELECT plan(37);

-- ============================================================================
-- Helper: configurar JWT claim sub (auth.uid()) para pruebas de roles efectivos
-- ============================================================================
SELECT is(
    (SELECT count(*)::int FROM pg_catalog.pg_tables
      WHERE schemaname = 'public'
        AND tablename IN ('profiles', 'products', 'orders', 'order_items')
        AND rowsecurity = true),
    4,
    'RLS must be enabled on all 4 public tables'
);

-- Sembrar 1 trabajador, 1 producto y 1 pedido como authenticated con auth.uid() válido
SET LOCAL ROLE authenticated;
SELECT set_config(
    'request.jwt.claims',
    '{"sub":"11111111-1111-4111-8111-111111111111","role":"authenticated"}',
    true
);
SELECT set_config('request.jwt.claim.sub', '11111111-1111-4111-8111-111111111111', true);

CREATE TEMP TABLE _seed (
    worker_id  uuid,
    product_id uuid,
    order_id   uuid
);

DO $$
DECLARE
    v_worker  public.profiles;
    v_product public.products;
    v_order   jsonb;
BEGIN
    v_worker := public.create_worker_profile('Ana Torres');
    v_product := public.create_product('Tomate Italiano', 5.50, 'kg', v_worker.id);
    v_order := public.create_order(
        v_worker.id,
        pg_catalog.jsonb_build_array(
            pg_catalog.jsonb_build_object('product_id', v_product.id::text, 'line_amount', 11.00)
        )
    );
    INSERT INTO _seed VALUES (v_worker.id, v_product.id, (v_order->'order'->>'id')::uuid);
END
$$;

-- ============================================================================
-- 1. Rol authenticated con auth.uid() válido: SELECT permitido, DML directo denegado
-- ============================================================================
SELECT ok((SELECT count(*) >= 1 FROM public.profiles), 'authenticated can SELECT public.profiles');
SELECT ok((SELECT count(*) >= 1 FROM public.products), 'authenticated can SELECT public.products');
SELECT ok((SELECT count(*) >= 1 FROM public.orders), 'authenticated can SELECT public.orders');
SELECT ok((SELECT count(*) >= 1 FROM public.order_items), 'authenticated can SELECT public.order_items');

SELECT throws_ok(
    $$INSERT INTO public.profiles (display_name) VALUES ('Directo')$$,
    '42501', NULL,
    'authenticated cannot INSERT directly into public.profiles'
);
SELECT throws_ok(
    $$UPDATE public.profiles SET display_name = 'Editado'$$,
    '42501', NULL,
    'authenticated cannot UPDATE directly on public.profiles'
);
SELECT throws_ok(
    $$DELETE FROM public.profiles$$,
    '42501', NULL,
    'authenticated cannot DELETE directly from public.profiles'
);

SELECT throws_ok(
    $$INSERT INTO public.products (name, price, unit, updated_by_worker_id)
      VALUES ('Directo', 1.00, 'kg', (SELECT worker_id FROM _seed))$$,
    '42501', NULL,
    'authenticated cannot INSERT directly into public.products'
);
SELECT throws_ok(
    $$UPDATE public.products SET price = 9.99$$,
    '42501', NULL,
    'authenticated cannot UPDATE directly on public.products'
);
SELECT throws_ok(
    $$DELETE FROM public.products$$,
    '42501', NULL,
    'authenticated cannot DELETE directly from public.products'
);

SELECT throws_ok(
    $$INSERT INTO public.orders (worker_id, worker_name_snapshot, total_amount)
      VALUES ((SELECT worker_id FROM _seed), 'Ana Torres', 5.00)$$,
    '42501', NULL,
    'authenticated cannot INSERT directly into public.orders'
);
SELECT throws_ok(
    $$UPDATE public.orders SET total_amount = 99.99$$,
    '42501', NULL,
    'authenticated cannot UPDATE historical public.orders'
);
SELECT throws_ok(
    $$DELETE FROM public.orders$$,
    '42501', NULL,
    'authenticated cannot DELETE historical public.orders'
);

SELECT throws_ok(
    $$INSERT INTO public.order_items (order_id, product_id, product_name_snapshot, unit_snapshot, line_amount)
      VALUES ((SELECT order_id FROM _seed), (SELECT product_id FROM _seed), 'X', 'kg', 1.00)$$,
    '42501', NULL,
    'authenticated cannot INSERT directly into public.order_items'
);
SELECT throws_ok(
    $$UPDATE public.order_items SET line_amount = 99.99$$,
    '42501', NULL,
    'authenticated cannot UPDATE historical public.order_items'
);
SELECT throws_ok(
    $$DELETE FROM public.order_items$$,
    '42501', NULL,
    'authenticated cannot DELETE historical public.order_items'
);

-- ============================================================================
-- 2. Rol authenticated SIN auth.uid(): RLS oculta filas y RPCs rechazan con 42501
-- ============================================================================
SELECT set_config('request.jwt.claims', '{}', true);
SELECT set_config('request.jwt.claim.sub', '', true);

SELECT is((SELECT count(*)::int FROM public.profiles), 0, 'authenticated without auth.uid() sees 0 profiles');
SELECT is((SELECT count(*)::int FROM public.products), 0, 'authenticated without auth.uid() sees 0 products');
SELECT is((SELECT count(*)::int FROM public.orders), 0, 'authenticated without auth.uid() sees 0 orders');
SELECT is((SELECT count(*)::int FROM public.order_items), 0, 'authenticated without auth.uid() sees 0 order_items');

SELECT throws_ok(
    $$SELECT public.create_worker_profile('Sin Auth')$$,
    '42501', NULL,
    'create_worker_profile rejects NULL auth.uid()'
);
SELECT throws_ok(
    $$SELECT public.create_product('Papa', 3.00, 'kg', (SELECT worker_id FROM _seed))$$,
    '42501', NULL,
    'create_product rejects NULL auth.uid()'
);
SELECT throws_ok(
    $$SELECT public.update_product_with_version((SELECT product_id FROM _seed), 1, 'Papa', 3.00, 'kg', true, (SELECT worker_id FROM _seed))$$,
    '42501', NULL,
    'update_product_with_version rejects NULL auth.uid()'
);
SELECT throws_ok(
    $$SELECT public.create_order((SELECT worker_id FROM _seed), '[]'::jsonb)$$,
    '42501', NULL,
    'create_order rejects NULL auth.uid()'
);

-- ============================================================================
-- 3. Rol anon: denegado en todas las tablas y en las 4 RPCs
-- ============================================================================
RESET ROLE;
SET LOCAL ROLE anon;
SELECT set_config('request.jwt.claims', '{}', true);
SELECT set_config('request.jwt.claim.sub', '', true);

SELECT throws_ok($$SELECT * FROM public.profiles$$, '42501', NULL, 'anon cannot SELECT public.profiles');
SELECT throws_ok($$SELECT * FROM public.products$$, '42501', NULL, 'anon cannot SELECT public.products');
SELECT throws_ok($$SELECT * FROM public.orders$$, '42501', NULL, 'anon cannot SELECT public.orders');
SELECT throws_ok($$SELECT * FROM public.order_items$$, '42501', NULL, 'anon cannot SELECT public.order_items');

SELECT throws_ok(
    $$INSERT INTO public.profiles (display_name) VALUES ('Anon')$$,
    '42501', NULL,
    'anon cannot INSERT into public.profiles'
);
SELECT throws_ok(
    $$UPDATE public.products SET price = 1.00$$,
    '42501', NULL,
    'anon cannot UPDATE public.products'
);
SELECT throws_ok(
    $$DELETE FROM public.orders$$,
    '42501', NULL,
    'anon cannot DELETE from public.orders'
);
SELECT throws_ok(
    $$DELETE FROM public.order_items$$,
    '42501', NULL,
    'anon cannot DELETE from public.order_items'
);

SELECT throws_ok(
    $$SELECT public.create_worker_profile('Anon Worker')$$,
    '42501', NULL,
    'anon cannot EXECUTE create_worker_profile'
);
SELECT throws_ok(
    $$SELECT public.create_product('Anon Prod', 1.00, 'kg', '11111111-1111-4111-8111-111111111111'::uuid)$$,
    '42501', NULL,
    'anon cannot EXECUTE create_product'
);
SELECT throws_ok(
    $$SELECT public.update_product_with_version('11111111-1111-4111-8111-111111111111'::uuid, 1, 'X', 1.00, 'kg', true, '11111111-1111-4111-8111-111111111111'::uuid)$$,
    '42501', NULL,
    'anon cannot EXECUTE update_product_with_version'
);
SELECT throws_ok(
    $$SELECT public.create_order('11111111-1111-4111-8111-111111111111'::uuid, '[]'::jsonb)$$,
    '42501', NULL,
    'anon cannot EXECUTE create_order'
);

RESET ROLE;

SELECT * FROM finish();
ROLLBACK;
