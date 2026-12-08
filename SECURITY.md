# Política de seguridad — YupayApp

## Manejo de credenciales

- El cliente Android utiliza exclusivamente `SUPABASE_URL` y la clave pública (`SUPABASE_ANON_KEY` / *publishable key*) configuradas en `local.properties` (ignorado por Git).
- **Nunca** debe incluirse la clave `service_role` ni credenciales administrativas en el código fuente, `local.properties.example`, pruebas ni flujos de CI.
- Las tablas en PostgreSQL mantienen **Row Level Security (RLS)** habilitado y las escrituras se canalizan únicamente mediante funciones RPC `SECURITY DEFINER` con `SET search_path = ''`.

## Reporte de vulnerabilidades

Si detectas una vulnerabilidad de seguridad (en la aplicación Android, políticas RLS o funciones RPC):

1. **No** publiques los detalles ni credenciales en un *Issue* público.
2. Contacta directamente al mantenedor del repositorio o abre un aviso privado de seguridad (*GitHub Security Advisories*) si está habilitado.
3. Incluye pasos reproducibles y el impacto esperado para poder corregirlo a la brevedad.
