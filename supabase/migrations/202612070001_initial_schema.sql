-- YupayApp — Migración inicial: esquema, restricciones, privilegios, RLS y publicación Realtime.
-- Alineado con TECHNICAL_PLAN.md (Secciones 6, 11, 13 y 15).

REVOKE CREATE ON SCHEMA public FROM PUBLIC;

-- 1. Catálogo compartido de trabajadores (identidad operativa declarada, independiente de auth.uid())
CREATE TABLE public.profiles (
    id                   uuid PRIMARY KEY DEFAULT pg_catalog.gen_random_uuid(),
    display_name         text NOT NULL,
    created_at           timestamptz NOT NULL DEFAULT pg_catalog.now(),
    created_by_device_id uuid NULL,
    CONSTRAINT profiles_display_name_len_chk
        CHECK (pg_catalog.char_length(pg_catalog.btrim(display_name)) BETWEEN 2 AND 60)
);

CREATE UNIQUE INDEX profiles_display_name_norm_uq
    ON public.profiles (
        pg_catalog.lower(
            pg_catalog.btrim(
                pg_catalog.regexp_replace(display_name, '\s+', ' ', 'g')
            )
        )
    );

-- 2. Catálogo compartido de productos y precios vigentes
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

CREATE INDEX products_active_name_idx
    ON public.products (is_active, name);

-- 3. Registro histórico inmutable de pedidos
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

CREATE INDEX orders_created_at_desc_idx
    ON public.orders (created_at DESC);

-- 4. Detalle histórico inmutable de líneas de pedido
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

CREATE INDEX order_items_order_id_idx
    ON public.order_items (order_id);

-- 5. Privilegios explícitos por rol de aplicación
-- anon: sin acceso directo a ninguna tabla.
-- authenticated: únicamente SELECT; toda escritura pasa por las 4 RPCs SECURITY DEFINER.
REVOKE ALL ON TABLE
    public.profiles,
    public.products,
    public.orders,
    public.order_items
FROM PUBLIC, anon;

REVOKE INSERT, UPDATE, DELETE, TRUNCATE ON TABLE
    public.profiles,
    public.products,
    public.orders,
    public.order_items
FROM authenticated;

GRANT SELECT ON TABLE
    public.profiles,
    public.products,
    public.orders,
    public.order_items
TO authenticated;

-- 6. Row Level Security (RLS)
ALTER TABLE public.profiles ENABLE ROW LEVEL SECURITY;
ALTER TABLE public.products ENABLE ROW LEVEL SECURITY;
ALTER TABLE public.orders ENABLE ROW LEVEL SECURITY;
ALTER TABLE public.order_items ENABLE ROW LEVEL SECURITY;

CREATE POLICY "profiles_select_authenticated"
    ON public.profiles
    FOR SELECT
    TO authenticated
    USING (auth.uid() IS NOT NULL);

CREATE POLICY "products_select_authenticated"
    ON public.products
    FOR SELECT
    TO authenticated
    USING (auth.uid() IS NOT NULL);

CREATE POLICY "orders_select_authenticated"
    ON public.orders
    FOR SELECT
    TO authenticated
    USING (auth.uid() IS NOT NULL);

CREATE POLICY "order_items_select_authenticated"
    ON public.order_items
    FOR SELECT
    TO authenticated
    USING (auth.uid() IS NOT NULL);

-- 7. Publicación Supabase Realtime (idempotente)
DO $$
DECLARE
    v_table text;
BEGIN
    IF EXISTS (
        SELECT 1
          FROM pg_catalog.pg_publication
         WHERE pubname = 'supabase_realtime'
    ) THEN
        FOREACH v_table IN ARRAY ARRAY['profiles', 'products', 'orders', 'order_items'] LOOP
            IF NOT EXISTS (
                SELECT 1
                  FROM pg_catalog.pg_publication_tables
                 WHERE pubname = 'supabase_realtime'
                   AND schemaname = 'public'
                   AND tablename = v_table
            ) THEN
                EXECUTE pg_catalog.format(
                    'ALTER PUBLICATION supabase_realtime ADD TABLE public.%I',
                    v_table
                );
            END IF;
        END LOOP;
    END IF;
END
$$;
