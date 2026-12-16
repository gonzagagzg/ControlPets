# ControlPets — Informe de cambios (diciembre 2026)

**Autor de los cambios:** Ángel Galarza
**Rama:** `mejoras/seguridad-roles-vacunas` → para unir en `Desarrollo`
**Fecha:** 15/12/2026
**Estado:** probado en local (backend Tomcat 10.1 + PostgreSQL 18 + frontend Vite) con todos los roles.

---

## 1. Resumen

| Área | Qué se hizo |
|---|---|
| Seguridad | 10 módulos del backend no revisaban permisos. Ahora todos los validan. |
| Roles | Matriz de permisos por rol (roles fijos, definidos por el SuperUsuario). Menú y botones según permisos. |
| Validaciones | RUC, cédula, razón social, dirección, correo, teléfono, usuario, nombres, mascotas, categorías y productos, en backend y frontend. |
| Vacunación | Próxima dosis calculada automáticamente, lote, veterinario que aplicó, observaciones y estado (vencida / por vencer / al día). |
| Recetas | El veterinario receta eligiendo Categoría → Medicamento con stock. Farmacia despacha y el stock se descuenta automáticamente. |
| Facturación | La factura se puede vincular a una receta despachada sin descontar el stock dos veces. |
| Citas | Corregida la detección de citas duplicadas (no funcionaba en el backend). |
| Usuarios | Cédula, teléfono y dirección. Corregida la creación del rol Farmacéutico. |
| Usabilidad | Buscadores en formularios y en Clientes, ficha de mascotas por cliente, nombres en lugar de códigos. |
| Pruebas | 175 pruebas automáticas JUnit (`mvn test`). |

**Observaciones del profesor atendidas:** RUC válido (solo termina en 001 y existe en el SRI), citas sin conflicto de horario, categorías reconocidas, sin números negativos.

---

## 2. Pasos para subir a producción (IMPORTANTE: en este orden)

### 2.1 Respaldo de la base de Render
```bash
pg_dump -Fc "<URL externa de la base en Render>" > respaldo_antes_dic2026.dump
```

### 2.2 Ejecutar las migraciones en la base de Render (en este orden)
Todas están en la carpeta `BD/`. Solo **agregan** columnas, índices y permisos; no borran datos. Se pueden ejecutar más de una vez sin problema.

| # | Archivo | Qué agrega |
|---|---|---|
| 1 | `Migracion_2026_12_permisos_por_rol.sql` | Matriz de permisos por rol y módulo VACUNACION |
| 2 | `Migracion_2026_12_vacunas_y_despacho.sql` | Intervalo de refuerzo, lote, próxima dosis, estado de receta, cantidad a entregar, permiso DESPACHAR |
| 3 | `Migracion_2026_12_factura_receta.sql` | `factura.id_receta` (factura vinculada a la receta) |
| 4 | `Migracion_2026_12_datos_usuario.sql` | Cédula, teléfono y dirección del usuario |

> ⚠️ Si se despliega el código **antes** de las migraciones, el backend falla con
> `no existe la columna ...` (por ejemplo, Facturación muestra "Ocurrió un error inesperado").

Comprobación (debe devolver 5 filas):
```sql
SELECT table_name, column_name FROM information_schema.columns
WHERE (table_name = 'factura' AND column_name = 'id_receta')
   OR (table_name = 'usuario' AND column_name IN ('cedula','telefono','direccion'))
   OR (table_name = 'vacuna'  AND column_name = 'intervalo_meses');
```

El script completo `BD/Script_Aplicacion_Veterinaria.sql` ya incluye las 4 migraciones al final, para instalaciones nuevas.

### 2.3 Variables de entorno en Render (backend)
| Variable | Valor en producción |
|---|---|
| `FRONTEND_URL` | `https://controlpets.vercel.app` (si queda en `localhost`, el enlace del correo de confirmación no funciona) |
| `CORS_ORIGIN` | `https://controlpets.vercel.app` (no dejar `*`) |
| `JWT_SECRET` | una clave larga y propia (no el valor de ejemplo del `.env.example`) |
| `SRI_VALIDATION_SKIP` | `false` |

### 2.4 Desplegar
1. Unir el Pull Request en `Desarrollo`.
2. Render: redeploy del backend (usa el `Dockerfile`; las pruebas no se ejecutan en el build).
3. Vercel: redeploy del frontend (`VITE_API_URL` apuntando al backend de Render).

### 2.5 Para quien clone el proyecto
- **No** subir los `.env` (están en `.gitignore`). Copiar `Backend/.env.example` → `Backend/.env` y `Frontend/.env.example` → `Frontend/.env`, y completar los valores.
- `Backend/conf/` y `Backend/logs/` se quitaron del repositorio (eran la configuración de Tomcat de un PC con rutas `C:\Users\...` y los logs). Ahora están en `.gitignore`.
- Si alguien usa SmartTomcat en IntelliJ: *Deployment directory* = `Backend/src/main/webapp` y *classpath* del módulo Maven `VETERINARIAITQ`.

---

## 3. Roles y permisos (opción A: roles fijos)

- **SuperUsuario:** administra la plataforma. Crea las veterinarias con su Administrador Local; es el único que modifica los datos comunes (especies, razas, vacunas, IVA) y la matriz de permisos.
- **Administrador Local:** administra **su** veterinaria; crea usuarios y les asigna un rol. Ve "Roles y permisos" en modo consulta.
- **Personal:** cada rol ve solo su parte.

L = listar/ver · C = crear · E = editar · B = borrar

| Módulo | Admin Local | Veterinario | Recepcionista | Asistente Clínico | Farmacéutico |
|---|---|---|---|---|---|
| Citas | LCEB | LCE | LCEB | LCE | — |
| Clientes | LCEB | L | LCE | LCE | LC |
| Mascotas | LCEB | LE | LCE | LCE | — |
| Historias clínicas | LCEB | LCE | — | L | — |
| Vacunación | LCEB | LCE | L | LC | — |
| Recetas | LCEB + despachar | LCE | — | L | L + **despachar** |
| Productos | LCEB | L | L | L | LCE |
| Categorías | LCEB | L | — | — | LCE |
| Inventario | LCEB | — | — | — | LCE |
| Facturación | LCEB | — | LC + emitir | — | LC + emitir |
| Usuarios / Veterinarios | LCEB | L (veterinarios) | L (veterinarios) | L (veterinarios) | — |

**Menú:** "Catálogos" se dividió en **Comercial → Categorías de productos** (de cada veterinaria) y **Configuración → Datos generales** (especies, razas, vacunas, IVA; solo SuperUsuario).

---

## 4. Detalle de los cambios

### 4.1 Seguridad (backend)
- Se agregó control de permisos a 10 servlets que no lo tenían: `Especie`, `Raza`, `Vacuna`, `SriIva`, `Rol`, `Permiso`, `RolPermiso`, `MascotaVacuna`, `Receta`, `RecetaDetalle`. Antes cualquier usuario autenticado podía, por ejemplo, **darse todos los permisos** vía `/api/rol-permisos`.
- Datos comunes a todas las veterinarias: lectura para todos, escritura solo SuperUsuario.
- Vacunación: la empresa se toma de la sesión (antes del formulario) y cada veterinaria ve solo sus registros (antes se listaban los de todas).
- Helpers nuevos en `Autorizacion`: `exigirSuperUsuario`, `exigirSegunMetodo`, `exigirLecturaLibreEscrituraSuperUsuario`, `tieneRol`.
- Prueba automatizada de seguridad: 62 casos simulando peticiones por rol (todos correctos).

### 4.2 Validaciones (backend y frontend)
Nuevas clases `EmpresaValidator` y `CampoValidator` (paquete `validation`). Los datos inválidos **se rechazan**; antes algunos se "limpiaban" en silencio (p. ej. `1722759592001abc` se convertía en un RUC válido).

| Campo | Regla |
|---|---|
| RUC | 13 dígitos, dígito verificador, **termina en 001**, existe en el SRI (veterinarias y clientes) |
| Cédula | 10 dígitos y dígito verificador; única entre usuarios |
| Teléfono | **10 dígitos, empieza por 0** |
| Correo | solo `@gmail.com`, `@hotmail.com` u `@outlook.com` |
| Razón social | 3–150 caracteres, debe tener letras |
| Dirección | 5–255 caracteres, al menos 3 letras (no solo números) |
| Usuario | 4–50 caracteres, al menos una letra, sin espacios |
| Nombres | solo letras |
| Mascota | solo letras; nacimiento no futuro ni de hace más de 40 años |
| Categoría | debe tener letras; sin duplicados en la misma veterinaria |
| Producto | nombre con letras; precio > 0; no se puede escribir el signo "-" en cantidades |

### 4.3 Vacunación
- Catálogo de vacunas: **"Refuerzo cada (meses)"** (Antirrábica, Parvovirus, etc. = 12).
- Al registrar una vacuna el sistema **calcula la próxima dosis**. La migración la completa también para las vacunas ya registradas.
- Campos nuevos: lote, veterinario que la aplicó (automático si es un Veterinario), observaciones.
- La fecha de aplicación debe ser hoy o anterior y no previa al nacimiento (la regla estaba invertida).
- La tabla muestra el estado: 🔴 vencida, 🟡 por vencer (≤30 días), 🟢 al día.

### 4.4 Recetas y despacho en farmacia
- El veterinario emite la receta **desde la consulta** (Agenda → *Atender* → *Emitir receta*). Elige **Categoría → Medicamento** (solo con stock y sin caducar) e indica la **cantidad a entregar**.
- Farmacia (pantalla Recetas): ve las pendientes con **mascota, propietario, fecha y veterinario**, revisa el stock y pulsa **Despachar**. En una sola transacción se descuenta el stock, se registra el movimiento `DESPACHO` en Inventario y la receta queda *Despachada*. No se puede despachar dos veces ni modificar una receta despachada.

### 4.5 Facturación vinculada a la receta
- Recepción elige al cliente y aparecen sus **recetas despachadas pendientes de cobro**. Al seleccionarla se cargan sus medicamentos.
- Esas unidades **se cobran pero no se vuelven a descontar** del stock (ya salieron en el despacho). Solo se descuenta lo adicional.
- Una receta se factura una sola vez (índice único en la base; las facturas anuladas no cuentan).
- Endpoint nuevo: `GET /api/facturas/recetas-por-facturar?idCliente=` (permiso FACTURAS/CREAR).

### 4.6 Citas
- **Error corregido:** el backend comparaba las horas con `OffsetDateTime.equals()`, que también compara la zona horaria (la base devuelve UTC y el formulario −05:00). Nunca detectaba el choque; solo lo frenaba el frontend.
- Ahora cada cita ocupa **30 minutos**, se compara el instante real y las citas canceladas liberan el horario.
- Al crear, la cita siempre es *Pendiente*; el Veterinario solo agenda a su nombre y ve su agenda por defecto.

### 4.7 Usuarios
- **Error corregido:** el Administrador Local no podía crear Farmacéuticos porque los roles permitidos estaban fijos por id (`3, 4, 5, 9`) y el id cambia según la base. Ahora se valida por nombre de rol.
- Datos nuevos: **cédula, teléfono y dirección** (obligatorios al crear).
- *Activo* = "Sí" por defecto y se corrigió el texto de ayuda de la contraseña.

### 4.8 Usabilidad
- **Selector con buscador** en mascota, propietario, raza, producto y medicamento (y en cualquier lista de más de 8 opciones).
- **Buscador en Clientes** por nombre, cédula/RUC, correo o teléfono (en el servidor, funciona con paginación).
- "1 mascota" en Clientes abre **"Mascotas de [cliente]"** con especie, raza, edad, próxima vacuna y última consulta (antes daba error 404).
- Se muestran nombres de veterinarios en lugar de identificadores internos.
- Títulos con género correcto ("Nueva mascota", "Nueva categoría").

---

## 5. Pruebas

### 5.1 Automáticas
```bash
cd Backend
mvn test
```
Resultado esperado: **175 pruebas, 0 fallidas**.

| Clase | Qué prueba |
|---|---|
| `EmpresaValidatorTest` | RUC, razón social, dirección, correo, teléfono, usuario, nombres |
| `CampoValidatorTest` | Validaciones de usuarios, clientes, mascotas, categorías, productos |
| `VacunacionReglasTest`, `MascotaVacunaServiceTest` | Próxima dosis, lote, fechas de vacunación |
| `RecetaDetalleServiceTest`, `DespachoRecetaServiceTest` | Stock y caducidad al recetar y despachar |
| `FacturaRecetaTest` | No descontar dos veces lo despachado |
| `CitaConflictoTest` | Choque de horarios (incluye distinta zona horaria) |

### 5.2 Manuales
Guía con casos por rol, por formulario y con Postman: `Test_documentacion/Pruebas_validacion_veterinarias.md`.

---

## 6. Archivos principales

**Nuevos (backend):** `validation/EmpresaValidator.java`, `validation/CampoValidator.java`, `service/DespachoRecetaService.java`, `service/RecetaPorFacturarService.java`, 8 clases de prueba en `src/test`.
**Nuevos (frontend):** `features/catalogos/PaginaCategorias.tsx`, componente `SelectBuscable` en `shared/components/ui.tsx`.
**Nuevos (BD):** las 4 migraciones de la sección 2.2.
**`pom.xml`:** se agregó JUnit 5 y `maven-surefire-plugin` (solo para pruebas).

---

## 7. Pendientes

| Pendiente | Responsable / nota |
|---|---|
| Reporte de vacunas tipo ficha y carné | Los datos ya existen (lote, veterinario, próxima dosis) |
| Actualizar manual de usuario y manual técnico con estos cambios | Este informe sirve de base |
| Despliegue en producción | Seguir la sección 2 en orden |
| Cambiar la etiqueta "Anamnesis" por "Motivo de consulta y síntomas" | Propuesta, pendiente de confirmar |
| Eliminar el rol "Administrador Global" si no se usa | No se puede asignar desde la aplicación |
