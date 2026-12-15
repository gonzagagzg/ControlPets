# Pruebas de validación — Registro de veterinarias

Módulo: **Configuración → Veterinarias (SaaS)** (usuario SuperUsuario).

Las validaciones se aplican en **dos capas**:

- **Frontend** (`Frontend/src/shared/lib/validacion.ts`): bloquea caracteres no permitidos mientras se escribe, muestra el error bajo el campo y desactiva el botón Guardar.
- **Backend** (`Backend/src/main/java/com/itq/validation/EmpresaValidator.java`): repite las mismas reglas. Es la capa que protege de verdad, porque el frontend se puede saltar con Postman o curl.

## 1. Pruebas automáticas (JUnit)

Desde la carpeta `Backend`:

```bash
mvn test
```

Resultado esperado: **157 pruebas, 0 fallidas** (validaciones, roles, vacunación y despacho).

## 2. Pruebas manuales en el formulario

| # | Campo | Valor ingresado | Resultado esperado |
|---|---|---|---|
| 1 | RUC | `172275959200` (12 dígitos) | Error: 13 dígitos |
| 2 | RUC | `1722759591001` (verificador mal) | "El RUC ecuatoriano no es válido" |
| 3 | RUC | `1722759592000` (establecimiento 000) | RUC no válido |
| 4 | RUC | uno ya registrado | "Este RUC ya está registrado" |
| 5 | RUC | válido pero inexistente en el SRI | "El RUC no consta registrado en el SRI" |
| 6 | RUC | escribir letras | No deja escribirlas |
| 7 | Razón social | `6356356386` | "Debe contener letras, no solo números" |
| 8 | Razón social | solo espacios | Obligatoria |
| 9 | Razón social | `ab` | Mínimo 3 caracteres |
| 10 | Razón social | `<script>alert(1)</script>` | No deja escribir `< > /` |
| 11 | Razón social | `Clínica Veterinaria Ñan & Cía. Ltda.` | ✅ Válida |
| 12 | Dirección | `123456789` | "Incluye el nombre de la calle o sector" |
| 13 | Dirección | `1234` | Mínimo 5 caracteres |
| 14 | Dirección | `Av. 10 de Agosto N24-35 y Colón` | ✅ Válida |
| 15 | Dirección | `Km 7 1/2 vía a Daule` | ✅ Válida |
| 16 | Correo | `vet@yahoo.com` | Solo @gmail.com o @outlook.com |
| 17 | Correo | `vet..norte@gmail.com` | Correo no válido |
| 18 | Teléfono | `123456` | Mínimo 7 dígitos |
| 19 | Teléfono | escribir letras o más de 10 dígitos | No deja escribirlos |
| 20 | Usuario admin | `adm` | Mínimo 4 caracteres |
| 21 | Usuario admin | `12345` | Debe contener una letra |
| 22 | Usuario admin | `admin ch` | No deja escribir espacios |
| 23 | Nombres admin | `Juan123` | No deja escribir números |
| 24 | Editar veterinaria | cambiar el RUC por uno de otra veterinaria | "Ya existe una veterinaria registrada con este RUC" |
| 25 | Editar veterinaria | razón social `6356356386` | Botón Guardar desactivado |

## 3. Pruebas saltándose el frontend (Postman / curl)

Primero inicie sesión (`POST /api/auth/login`) y copie el token. Luego envíe datos inválidos directo a la API:

```bash
curl -X POST http://localhost:8080/VETERINARIAITQ/api/empresas \
  -H "Authorization: Bearer <TOKEN>" \
  -H "Content-Type: application/json" \
  -d '{"ruc":"1722759592001abc","razonSocial":"6356356386","direccion":"12345","activo":true}'
```

Resultado esperado: **error 400** con el mensaje del primer campo inválido. **No se guarda nada.**

| Dato enviado | Antes de la corrección | Ahora |
|---|---|---|
| RUC `1722759592001abc` | Se borraban las letras y se aceptaba | Rechazado |
| Teléfono `096931237a` | Se borraba la letra y se aceptaba | Rechazado |
| Teléfono de 11 a 15 dígitos | Aceptado | Rechazado (máximo 10) |
| Correo `@yahoo.com` | Aceptado (solo lo bloqueaba el frontend) | Rechazado |
| Razón social / dirección solo números | Aceptado | Rechazado |
| Editar con RUC duplicado o inexistente en el SRI | Error genérico de base de datos / aceptado | Mensaje claro / rechazado |
| Usuario con espacios o símbolos | Aceptado | Rechazado |

## 4. Correo de confirmación

1. Crear una veterinaria con un correo @gmail.com real.
2. El correo llega desde `itqveterinaria@gmail.com` (revisar también Spam).
3. El administrador queda **"Sin confirmar"** y no puede iniciar sesión.
4. Abrir el enlace → la cuenta pasa a activa → ya puede iniciar sesión.
5. Abrir el mismo enlace otra vez → "El enlace no es válido o ya expiró".
6. Si el SMTP falla, la veterinaria **no** se crea (todo se revierte en una transacción).

---

# Pruebas de roles y permisos

Antes de probar, ejecutar en la base `BD/Migracion_2026_12_permisos_por_rol.sql` (con respaldo previo).

## 5. Menú visible por rol

| Rol | Debe ver | No debe ver |
|---|---|---|
| SuperUsuario | Panel, Veterinarias (SaaS), Datos generales, Roles y permisos, Usuarios | Agenda, Clientes, Facturación… |
| Administrador Local | Todo lo de su veterinaria + Categorías de productos + Roles y permisos (solo consulta) | Datos generales, Veterinarias (SaaS) |
| Veterinario | Agenda, Clientes, Mascotas, Historias clínicas, Vacunación, Recetas, Veterinarios | Productos, Categorías, Inventario, Facturación, Usuarios |
| Recepcionista | Agenda, Clientes, Mascotas, Vacunación (consulta), Facturación | Historias clínicas, Recetas, Productos |
| Asistente Clínico | Agenda, Clientes, Mascotas, Historias (consulta), Vacunación, Recetas (consulta) | Facturación, Productos |
| Farmacéutico | Clientes, Recetas (consulta), Productos, Categorías, Inventario, Facturación | Agenda, Mascotas, Historias clínicas |

## 6. Casos funcionales

| # | Rol | Acción | Resultado esperado |
|---|---|---|---|
| 1 | Veterinario | Nueva cita | El campo Veterinario solo lo ofrece a él; no aparece "Estado" |
| 2 | Recepcionista | Nueva cita | Puede elegir cualquier veterinario; la cita nace "Pendiente" |
| 3 | Veterinario | Historia clínica → Emitir receta → Añadir medicamento | Elige Categoría y luego Medicamento; solo aparecen productos con stock y sin caducar |
| 4 | Asistente Clínico | Abrir una historia con receta | Ve la receta pero no los botones de emitir/añadir/quitar |
| 5 | Cualquiera | Vacunación con fecha futura | "La fecha de aplicación no puede ser futura" |
| 6 | Cualquiera | Vacunación con fecha anterior al nacimiento | Rechazada con mensaje claro |
| 7 | Administrador Local | Roles y permisos | Ve la matriz, pero no puede marcar/desmarcar |
| 8 | Administrador Local | Usuarios → usuario `54245245` | "Debe contener al menos una letra" |
| 9 | Administrador Local | Clientes → dirección `4552211` | Rechazada (no puede ser solo números) |
| 10 | Farmacéutico | Categoría `12345` o repetida | Rechazada |
| 11 | Farmacéutico | Producto con precio 0 | "El precio unitario debe ser mayor que cero" |

## 7. Pruebas de seguridad con Postman (con token de cada rol)

| Petición | Rol | Esperado |
|---|---|---|
| `DELETE /api/especies/1` | Administrador Local | **403** |
| `POST /api/rol-permisos` (darse un permiso) | Recepcionista | **403** |
| `POST /api/roles` | Administrador Local | **403** |
| `GET /api/mascota-vacunas` | Administrador Local veterinaria A | Solo vacunaciones de la veterinaria A |
| `POST /api/mascota-vacunas` con mascota de otra veterinaria | Cualquiera | **400** "La mascota no pertenece a esta veterinaria" |
| `POST /api/recetas` | Recepcionista | **403** |
| `POST /api/receta-detalles` con producto sin stock | Veterinario | **400** "El medicamento no tiene stock disponible" |

Pruebas automáticas: `mvn test` → 142 pruebas (validaciones, fechas de vacunación y disponibilidad de medicamentos).

---

# Vacunación (próxima dosis) y despacho en farmacia

Antes de probar, ejecutar `BD/Migracion_2026_12_vacunas_y_despacho.sql` (después de la de permisos).

## 8. Vacunación

| # | Acción | Resultado esperado |
|---|---|---|
| 1 | SuperUsuario → Datos generales → Vacunas | Columna "Refuerzo"; Antirrábica "Cada 12 meses" |
| 2 | Registrar Antirrábica aplicada el 02/12/2026 | Próxima dosis **02/12/2027** (la calcula el sistema) |
| 3 | Vacuna sin intervalo | Próxima dosis "—" y etiqueta "Dosis única" |
| 4 | Vacuna aplicada hace 13 meses (anual) | Etiqueta roja "Vencida hace N d" |
| 5 | Próxima dosis dentro de 30 días | Etiqueta amarilla "En N días" |
| 6 | Lote `ab-1234/26` | Se guarda como `AB-1234/26` |
| 7 | Lote `<script>` | Rechazado |
| 8 | Veterinario registra una vacuna | Queda a su nombre automáticamente (no ve el campo "Aplicada por") |
| 9 | Recepción/Asistente registra una vacuna | Puede elegir qué veterinario la aplicó |

## 9. Receta y despacho

| # | Rol | Acción | Resultado esperado |
|---|---|---|---|
| 1 | Veterinario | Añadir medicamento con "Cantidad a entregar" = 3 | Línea "… · entregar 3 u." y receta "Pendiente de farmacia" |
| 2 | Farmacéutico | Recetas → pestaña Pendientes | Ve la receta con sus medicamentos y el botón **Despachar** |
| 3 | Farmacéutico | Despachar → Confirmar entrega | Receta "Despachada" con fecha; el stock baja 3 unidades; en Inventario aparece un movimiento DESPACHO |
| 4 | Farmacéutico | Despachar con stock insuficiente | Botón deshabilitado y aviso "No hay stock suficiente de …" |
| 5 | Veterinario | Intentar añadir/quitar medicamentos a una receta despachada | Controles ocultos; por API: "La receta ya fue despachada…" |
| 6 | Cualquiera | Despachar dos veces la misma receta (por API) | **400** "La receta ya fue despachada" |
| 7 | Recepcionista | `POST /api/recetas/{id}/despachar` | **403** (no tiene permiso DESPACHAR) |

Pruebas automáticas: `mvn test` → **157 pruebas** (se suman `VacunacionReglasTest` y `DespachoRecetaServiceTest`).
