-- =========================================================================
-- MIGRACIÓN: PERMISOS POR ROL (opción A - roles fijos)
-- Fecha: 2026-12-14
--
-- Qué hace:
--   1. Crea el módulo de permisos VACUNACION.
--   2. Reasigna los permisos de cada rol según la matriz aprobada.
--      El SuperUsuario conserva TODOS los permisos.
--
-- No modifica tablas ni borra datos de clientes, mascotas, facturas, etc.
-- Solo reescribe la tabla rol_permiso (y agrega filas a permiso).
-- Es idempotente: se puede ejecutar más de una vez.
--
-- ANTES DE EJECUTAR EN PRODUCCIÓN (Render): sacar respaldo de la base.
--   pg_dump -Fc "<URL de la base>" > respaldo_antes_permisos.dump
-- =========================================================================

BEGIN;

-- -------------------------------------------------------------------------
-- 1. Nuevo módulo VACUNACION
-- -------------------------------------------------------------------------
INSERT INTO permiso (modulo, accion)
SELECT v.modulo, v.accion
FROM (VALUES
    ('VACUNACION','LISTAR'), ('VACUNACION','VER'), ('VACUNACION','CREAR'),
    ('VACUNACION','EDITAR'), ('VACUNACION','ELIMINAR')
) AS v(modulo, accion)
WHERE NOT EXISTS (
    SELECT 1 FROM permiso p
    WHERE p.modulo = v.modulo AND p.accion = v.accion
);

-- -------------------------------------------------------------------------
-- 2. Matriz de permisos por rol
--    L = LISTAR+VER, C = CREAR, E = EDITAR, B = ELIMINAR
-- -------------------------------------------------------------------------
CREATE TEMP TABLE matriz_permisos (
    rol    VARCHAR(50),
    modulo VARCHAR(50),
    accion VARCHAR(20)
) ON COMMIT DROP;

INSERT INTO matriz_permisos (rol, modulo, accion)
-- Administrador Local / Global: todo lo de SU veterinaria.
SELECT r.rol, p.modulo, p.accion
FROM (VALUES ('Administrador Local'), ('Administrador Global')) AS r(rol)
CROSS JOIN permiso p
WHERE p.modulo IN (
    'CATEGORIAS','CITAS','CLIENTES','HISTORIALES','MASCOTAS','VACUNACION',
    'INVENTARIO','PRODUCTOS','USUARIOS','VETERINARIOS','FACTURAS','RECETAS'
)
UNION ALL
SELECT 'Veterinario', m.modulo, a.accion
FROM (VALUES
    ('CITAS',        'LISTAR,VER,CREAR,EDITAR'),
    ('CLIENTES',     'LISTAR,VER'),
    ('MASCOTAS',     'LISTAR,VER,EDITAR'),
    ('HISTORIALES',  'LISTAR,VER,CREAR,EDITAR'),
    ('VACUNACION',   'LISTAR,VER,CREAR,EDITAR'),
    ('RECETAS',      'LISTAR,VER,CREAR,EDITAR'),
    ('PRODUCTOS',    'LISTAR,VER'),          -- elegir medicamentos al recetar
    ('CATEGORIAS',   'LISTAR,VER'),          -- filtrar medicamentos por categoría
    ('VETERINARIOS', 'LISTAR,VER')
) AS m(modulo, acciones)
CROSS JOIN LATERAL unnest(string_to_array(m.acciones, ',')) AS a(accion)
UNION ALL
SELECT 'Recepcionista', m.modulo, a.accion
FROM (VALUES
    ('CITAS',        'LISTAR,VER,CREAR,EDITAR,ELIMINAR'),
    ('CLIENTES',     'LISTAR,VER,CREAR,EDITAR'),
    ('MASCOTAS',     'LISTAR,VER,CREAR,EDITAR'),
    ('VACUNACION',   'LISTAR,VER'),
    ('FACTURAS',     'LISTAR,VER,CREAR,EMITIR'),
    ('PRODUCTOS',    'LISTAR,VER'),
    ('VETERINARIOS', 'LISTAR,VER')
) AS m(modulo, acciones)
CROSS JOIN LATERAL unnest(string_to_array(m.acciones, ',')) AS a(accion)
UNION ALL
SELECT 'Asistente Clínico', m.modulo, a.accion
FROM (VALUES
    ('CITAS',        'LISTAR,VER,CREAR,EDITAR'),
    ('CLIENTES',     'LISTAR,VER,CREAR,EDITAR'),
    ('MASCOTAS',     'LISTAR,VER,CREAR,EDITAR'),
    ('HISTORIALES',  'LISTAR,VER'),
    ('VACUNACION',   'LISTAR,VER,CREAR'),
    ('RECETAS',      'LISTAR,VER'),
    ('PRODUCTOS',    'LISTAR,VER'),
    ('VETERINARIOS', 'LISTAR,VER')
) AS m(modulo, acciones)
CROSS JOIN LATERAL unnest(string_to_array(m.acciones, ',')) AS a(accion)
UNION ALL
SELECT 'Farmacéutico', m.modulo, a.accion
FROM (VALUES
    ('CLIENTES',     'LISTAR,VER,CREAR'),
    ('RECETAS',      'LISTAR,VER'),          -- para despachar lo recetado
    ('PRODUCTOS',    'LISTAR,VER,CREAR,EDITAR'),
    ('CATEGORIAS',   'LISTAR,VER,CREAR,EDITAR'),
    ('INVENTARIO',   'LISTAR,VER,CREAR,EDITAR'),
    ('FACTURAS',     'LISTAR,VER,CREAR,EMITIR')
) AS m(modulo, acciones)
CROSS JOIN LATERAL unnest(string_to_array(m.acciones, ',')) AS a(accion);

-- Quitar los permisos actuales de los roles de veterinaria...
DELETE FROM rol_permiso
WHERE id_rol IN (
    SELECT id_rol FROM rol
    WHERE nombre IN (
        'Administrador Local', 'Administrador Global', 'Veterinario',
        'Recepcionista', 'Asistente Clínico', 'Farmacéutico'
    )
);

-- ...y asignar los de la matriz.
INSERT INTO rol_permiso (id_rol, id_permiso)
SELECT DISTINCT r.id_rol, p.id_permiso
FROM matriz_permisos m
JOIN rol r     ON r.nombre = m.rol
JOIN permiso p ON p.modulo = m.modulo AND p.accion = m.accion;

-- SuperUsuario: todos los permisos (incluido VACUNACION).
INSERT INTO rol_permiso (id_rol, id_permiso)
SELECT r.id_rol, p.id_permiso
FROM rol r
CROSS JOIN permiso p
WHERE r.nombre = 'SuperUsuario'
  AND NOT EXISTS (
      SELECT 1 FROM rol_permiso rp
      WHERE rp.id_rol = r.id_rol AND rp.id_permiso = p.id_permiso
  );

COMMIT;

-- -------------------------------------------------------------------------
-- Verificación: permisos por rol después de la migración
-- -------------------------------------------------------------------------
SELECT r.nombre AS rol,
       p.modulo,
       string_agg(p.accion, ', ' ORDER BY p.accion) AS acciones
FROM rol_permiso rp
JOIN rol r     ON r.id_rol = rp.id_rol
JOIN permiso p ON p.id_permiso = rp.id_permiso
GROUP BY r.nombre, p.modulo
ORDER BY r.nombre, p.modulo;
