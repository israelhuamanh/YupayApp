-- YupayApp — Funciones RPC SECURITY DEFINER con SET search_path = ''
-- Única puerta de escritura autorizada para el rol authenticated.
-- Alineado con TECHNICAL_PLAN.md (Secciones 9, 12, 13 y 14).

-- ============================================================================
-- 1. public.create_worker_profile(p_display_name text)
-- ============================================================================
CREATE OR REPLACE FUNCTION public.create_worker_profile(
    p_display_name text
)
RETURNS public.profiles
LANGUAGE plpgsql
SECURITY DEFINER
SET search_path = ''
AS $$
DECLARE
    v_caller_uid uuid;
    v_name       text;
    v_created    public.profiles;
BEGIN
    v_caller_uid := auth.uid();
    IF v_caller_uid IS NULL THEN
        RAISE EXCEPTION 'Authentication required'
            USING ERRCODE = '42501';
    END IF;

    IF p_display_name IS NULL THEN
        RAISE EXCEPTION 'Display name is required'
            USING ERRCODE = '22023';
    END IF;

    v_name := pg_catalog.btrim(
        pg_catalog.regexp_replace(p_display_name, '\s+', ' ', 'g')
    );

    IF pg_catalog.char_length(v_name) < 2 OR pg_catalog.char_length(v_name) > 60 THEN
        RAISE EXCEPTION 'Display name must be between 2 and 60 characters'
            USING ERRCODE = '22023';
    END IF;

    BEGIN
        INSERT INTO public.profiles (
            display_name,
            created_at,
            created_by_device_id
        )
        VALUES (
            v_name,
            pg_catalog.now(),
            v_caller_uid
        )
        RETURNING * INTO v_created;
    EXCEPTION
        WHEN unique_violation THEN
            RAISE EXCEPTION 'Worker profile already exists: %', v_name
                USING ERRCODE = '23505';
    END;

    RETURN v_created;
END;
$$;

REVOKE ALL ON FUNCTION public.create_worker_profile(text) FROM PUBLIC, anon;
GRANT EXECUTE ON FUNCTION public.create_worker_profile(text) TO authenticated;

-- ============================================================================
-- 2. public.create_product(p_name text, p_price numeric, p_unit text, p_worker_id uuid)
-- ============================================================================
CREATE OR REPLACE FUNCTION public.create_product(
    p_name      text,
    p_price     numeric,
    p_unit      text,
    p_worker_id uuid
)
RETURNS public.products
LANGUAGE plpgsql
SECURITY DEFINER
SET search_path = ''
AS $$
DECLARE
    v_name    text;
    v_now     timestamptz;
    v_created public.products;
BEGIN
    IF auth.uid() IS NULL THEN
        RAISE EXCEPTION 'Authentication required'
            USING ERRCODE = '42501';
    END IF;

    IF p_name IS NULL THEN
        RAISE EXCEPTION 'Product name is required'
            USING ERRCODE = '22023';
    END IF;

    v_name := pg_catalog.btrim(
        pg_catalog.regexp_replace(p_name, '\s+', ' ', 'g')
    );

    IF pg_catalog.char_length(v_name) < 1 OR pg_catalog.char_length(v_name) > 120 THEN
        RAISE EXCEPTION 'Product name must be between 1 and 120 characters'
            USING ERRCODE = '22023';
    END IF;

    IF p_unit IS NULL OR p_unit NOT IN ('kg', 'und') THEN
        RAISE EXCEPTION 'Invalid product unit: %', p_unit
            USING ERRCODE = '22023';
    END IF;

    IF p_price IS NULL
       OR p_price = 'NaN'::numeric
       OR p_price = 'Infinity'::numeric
       OR p_price = '-Infinity'::numeric
       OR p_price < 0
       OR p_price > 9999999999.99
       OR pg_catalog.scale(p_price) > 2
    THEN
        RAISE EXCEPTION 'Invalid monetary amount: %', p_price
            USING ERRCODE = '22023';
    END IF;

    IF p_worker_id IS NULL OR NOT EXISTS (
        SELECT 1
          FROM public.profiles
         WHERE id = p_worker_id
    ) THEN
        RAISE EXCEPTION 'Worker profile not found'
            USING ERRCODE = '22023';
    END IF;

    v_now := pg_catalog.now();

    INSERT INTO public.products (
        name,
        price,
        unit,
        is_active,
        version,
        created_at,
        updated_at,
        updated_by_worker_id
    )
    VALUES (
        v_name,
        p_price,
        p_unit,
        true,
        1,
        v_now,
        v_now,
        p_worker_id
    )
    RETURNING * INTO v_created;

    RETURN v_created;
END;
$$;

REVOKE ALL ON FUNCTION public.create_product(text, numeric, text, uuid) FROM PUBLIC, anon;
GRANT EXECUTE ON FUNCTION public.create_product(text, numeric, text, uuid) TO authenticated;

-- ============================================================================
-- 3. public.update_product_with_version(...)
-- ============================================================================
CREATE OR REPLACE FUNCTION public.update_product_with_version(
    p_id               uuid,
    p_expected_version bigint,
    p_name             text,
    p_price            numeric,
    p_unit             text,
    p_is_active        boolean,
    p_worker_id        uuid
)
RETURNS jsonb
LANGUAGE plpgsql
SECURITY DEFINER
SET search_path = ''
AS $$
DECLARE
    v_name    text;
    v_updated public.products;
    v_current public.products;
BEGIN
    IF auth.uid() IS NULL THEN
        RAISE EXCEPTION 'Authentication required'
            USING ERRCODE = '42501';
    END IF;

    IF p_id IS NULL THEN
        RAISE EXCEPTION 'Product id is required'
            USING ERRCODE = '22023';
    END IF;

    IF p_expected_version IS NULL OR p_expected_version < 1 THEN
        RAISE EXCEPTION 'Expected version must be >= 1'
            USING ERRCODE = '22023';
    END IF;

    IF p_name IS NULL THEN
        RAISE EXCEPTION 'Product name is required'
            USING ERRCODE = '22023';
    END IF;

    v_name := pg_catalog.btrim(
        pg_catalog.regexp_replace(p_name, '\s+', ' ', 'g')
    );

    IF pg_catalog.char_length(v_name) < 1 OR pg_catalog.char_length(v_name) > 120 THEN
        RAISE EXCEPTION 'Product name must be between 1 and 120 characters'
            USING ERRCODE = '22023';
    END IF;

    IF p_unit IS NULL OR p_unit NOT IN ('kg', 'und') THEN
        RAISE EXCEPTION 'Invalid product unit: %', p_unit
            USING ERRCODE = '22023';
    END IF;

    IF p_is_active IS NULL THEN
        RAISE EXCEPTION 'Product active flag is required'
            USING ERRCODE = '22023';
    END IF;

    IF p_price IS NULL
       OR p_price = 'NaN'::numeric
       OR p_price = 'Infinity'::numeric
       OR p_price = '-Infinity'::numeric
       OR p_price < 0
       OR p_price > 9999999999.99
       OR pg_catalog.scale(p_price) > 2
    THEN
        RAISE EXCEPTION 'Invalid monetary amount: %', p_price
            USING ERRCODE = '22023';
    END IF;

    IF p_worker_id IS NULL OR NOT EXISTS (
        SELECT 1
          FROM public.profiles
         WHERE id = p_worker_id
    ) THEN
        RAISE EXCEPTION 'Worker profile not found'
            USING ERRCODE = '22023';
    END IF;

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

    IF FOUND THEN
        RETURN pg_catalog.jsonb_build_object(
            'status', 'UPDATED',
            'product', pg_catalog.to_jsonb(v_updated)
        );
    END IF;

    SELECT *
      INTO v_current
      FROM public.products
     WHERE id = p_id;

    IF FOUND THEN
        RETURN pg_catalog.jsonb_build_object(
            'status', 'CONFLICT',
            'current_product', pg_catalog.to_jsonb(v_current)
        );
    END IF;

    RETURN pg_catalog.jsonb_build_object(
        'status', 'NOT_FOUND'
    );
END;
$$;

REVOKE ALL ON FUNCTION public.update_product_with_version(uuid, bigint, text, numeric, text, boolean, uuid) FROM PUBLIC, anon;
GRANT EXECUTE ON FUNCTION public.update_product_with_version(uuid, bigint, text, numeric, text, boolean, uuid) TO authenticated;

-- ============================================================================
-- 4. public.create_order(p_worker_id uuid, p_items jsonb)
-- ============================================================================
CREATE OR REPLACE FUNCTION public.create_order(
    p_worker_id uuid,
    p_items     jsonb
)
RETURNS jsonb
LANGUAGE plpgsql
SECURITY DEFINER
SET search_path = ''
AS $$
DECLARE
    v_worker_name    text;
    v_elem           jsonb;
    v_product_id_txt text;
    v_product_id     uuid;
    v_amount_type    text;
    v_amount_txt     text;
    v_amount         numeric;
    v_product_ids    uuid[] := ARRAY[]::uuid[];
    v_line_amounts   numeric[] := ARRAY[]::numeric[];
    v_total_amount   numeric := 0;
    v_prod           RECORD;
    v_locked_count   integer := 0;
    v_now            timestamptz;
    v_order          public.orders;
    v_items_json     jsonb;
BEGIN
    IF auth.uid() IS NULL THEN
        RAISE EXCEPTION 'Authentication required'
            USING ERRCODE = '42501';
    END IF;

    IF p_worker_id IS NULL THEN
        RAISE EXCEPTION 'Worker profile not found'
            USING ERRCODE = '22023';
    END IF;

    SELECT display_name
      INTO v_worker_name
      FROM public.profiles
     WHERE id = p_worker_id;

    IF NOT FOUND THEN
        RAISE EXCEPTION 'Worker profile not found'
            USING ERRCODE = '22023';
    END IF;

    IF p_items IS NULL
       OR pg_catalog.jsonb_typeof(p_items) <> 'array'
       OR pg_catalog.jsonb_array_length(p_items) = 0
    THEN
        RAISE EXCEPTION 'Order items must be a non-empty JSON array'
            USING ERRCODE = '22023';
    END IF;

    FOR v_elem IN
        SELECT value
          FROM pg_catalog.jsonb_array_elements(p_items)
    LOOP
        IF v_elem IS NULL OR pg_catalog.jsonb_typeof(v_elem) <> 'object' THEN
            RAISE EXCEPTION 'Each order item must be a JSON object'
                USING ERRCODE = '22023';
        END IF;

        IF NOT (v_elem OPERATOR(pg_catalog.?) 'product_id')
           OR NOT (v_elem OPERATOR(pg_catalog.?) 'line_amount')
        THEN
            RAISE EXCEPTION 'Each order item requires product_id and line_amount'
                USING ERRCODE = '22023';
        END IF;

        IF pg_catalog.jsonb_typeof(v_elem -> 'product_id') <> 'string' THEN
            RAISE EXCEPTION 'Invalid product_id type'
                USING ERRCODE = '22023';
        END IF;

        v_product_id_txt := v_elem ->> 'product_id';
        IF v_product_id_txt IS NULL
           OR NOT (v_product_id_txt OPERATOR(pg_catalog.~) '^[0-9a-fA-F]{8}-[0-9a-fA-F]{4}-[0-9a-fA-F]{4}-[0-9a-fA-F]{4}-[0-9a-fA-F]{12}$')
        THEN
            RAISE EXCEPTION 'Invalid product_id format: %', v_product_id_txt
                USING ERRCODE = '22023';
        END IF;

        v_product_id := v_product_id_txt::uuid;

        IF v_product_id = ANY(v_product_ids) THEN
            RAISE EXCEPTION 'Duplicate product_id in order: %', v_product_id
                USING ERRCODE = '22023';
        END IF;

        v_amount_type := pg_catalog.jsonb_typeof(v_elem -> 'line_amount');
        IF v_amount_type = 'string' THEN
            v_amount_txt := v_elem ->> 'line_amount';
            IF v_amount_txt IS NULL
               OR NOT (v_amount_txt OPERATOR(pg_catalog.~) '^\d{1,10}(\.\d{1,2})?$')
            THEN
                RAISE EXCEPTION 'Invalid monetary amount: %', v_amount_txt
                    USING ERRCODE = '22023';
            END IF;
            v_amount := v_amount_txt::numeric;
        ELSIF v_amount_type = 'number' THEN
            v_amount := (v_elem -> 'line_amount')::numeric;
        ELSE
            RAISE EXCEPTION 'Invalid line_amount type: %', v_amount_type
                USING ERRCODE = '22023';
        END IF;

        IF v_amount IS NULL
           OR v_amount = 'NaN'::numeric
           OR v_amount = 'Infinity'::numeric
           OR v_amount = '-Infinity'::numeric
           OR v_amount < 0
           OR v_amount > 9999999999.99
           OR pg_catalog.scale(v_amount) > 2
        THEN
            RAISE EXCEPTION 'Invalid monetary amount: %', v_amount
                USING ERRCODE = '22023';
        END IF;

        v_product_ids := pg_catalog.array_append(v_product_ids, v_product_id);
        v_line_amounts := pg_catalog.array_append(v_line_amounts, v_amount);
        v_total_amount := v_total_amount + v_amount;
    END LOOP;

    IF v_total_amount > 9999999999.99 THEN
        RAISE EXCEPTION 'Order total exceeds maximum allowed: %', v_total_amount
            USING ERRCODE = '22023';
    END IF;

    -- Bloqueo determinista FOR SHARE por id para evitar deadlocks y garantizar
    -- evaluación consistente ante desactivaciones concurrentes (EPQ en READ COMMITTED).
    FOR v_prod IN
        SELECT id, name, unit, is_active
          FROM public.products
         WHERE id = ANY(v_product_ids)
         ORDER BY id
           FOR SHARE
    LOOP
        v_locked_count := v_locked_count + 1;
        IF NOT v_prod.is_active THEN
            RAISE EXCEPTION 'Product is inactive: %', v_prod.id
                USING ERRCODE = '22023';
        END IF;
    END LOOP;

    IF v_locked_count <> pg_catalog.array_length(v_product_ids, 1) THEN
        RAISE EXCEPTION 'One or more products not found'
            USING ERRCODE = '22023';
    END IF;

    v_now := pg_catalog.now();

    INSERT INTO public.orders (
        worker_id,
        worker_name_snapshot,
        total_amount,
        status,
        created_at
    )
    VALUES (
        p_worker_id,
        v_worker_name,
        v_total_amount,
        'registered',
        v_now
    )
    RETURNING * INTO v_order;

    WITH input_lines AS (
        SELECT pid, amt, ord
          FROM unnest(v_product_ids, v_line_amounts) WITH ORDINALITY AS t(pid, amt, ord)
    ),
    inserted_items AS (
        INSERT INTO public.order_items (
            order_id,
            product_id,
            product_name_snapshot,
            unit_snapshot,
            line_amount,
            created_at
        )
        SELECT v_order.id,
               p.id,
               p.name,
               p.unit,
               il.amt,
               v_now
          FROM input_lines il
          JOIN public.products p ON p.id = il.pid
         ORDER BY il.ord
        RETURNING *
    )
    SELECT pg_catalog.jsonb_agg(pg_catalog.to_jsonb(ii))
      INTO v_items_json
      FROM inserted_items ii;

    RETURN pg_catalog.jsonb_build_object(
        'order', pg_catalog.to_jsonb(v_order),
        'items', COALESCE(v_items_json, '[]'::jsonb)
    );
END;
$$;

REVOKE ALL ON FUNCTION public.create_order(uuid, jsonb) FROM PUBLIC, anon;
GRANT EXECUTE ON FUNCTION public.create_order(uuid, jsonb) TO authenticated;
