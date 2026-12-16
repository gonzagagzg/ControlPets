import { useEffect, useMemo, useState, type FormEvent } from 'react'
import { Link } from 'react-router-dom'
import { ChevronLeft, ChevronRight, Pencil, Plus, Search, Trash2 } from 'lucide-react'
import { flexRender, getCoreRowModel, useReactTable, type ColumnDef } from '@tanstack/react-table'
import {
  Badge,
  Boton,
  CabeceraPagina,
  Campo,
  Cargando,
  Input,
  MensajeError,
  Modal,
  Select,
  SinDatos,
} from '@/shared/components/ui'
import { clientesApi, empresasApi, mascotasApi } from '@/shared/api/recursos'
import { useClientesPaginado } from './api'
import { cedulaEcuatorianaValida, rucEcuatorianoValido } from '@/shared/lib/sri'
import {
  MAX_DIGITOS_TELEFONO,
  mensajeErrorTelefono,
  PATRON_CORREO_VETERINARIA,
  PATRON_NOMBRE,
  errorDireccion,
  limpiarDigitos,
  limpiarDireccion,
  limpiarNombre,
  limpiarTelefono,
} from '@/shared/lib/validacion'
import { esSuperUsuario, useSesion } from '@/shared/session/sesion'
import type { Cliente, TipoDocumento } from '@/shared/types/api'
import { usePermisos } from '@/shared/session/permisos'

const TAMANIO_PAGINA = 20

/**
 * Clientes con paginación real de servidor (GET /api/clientes?pagina&tamanio,
 * ver ClienteService.listarPaginado) — este módulo, a diferencia del resto,
 * ya no puede usar TablaDatos/PaginaCrud genéricos porque esos paginan en
 * cliente sobre una lista completa que el backend ya no entrega.
 *
 * También muestra en el formulario las validaciones SRI (cédula ecuatoriana,
 * 10 dígitos) que el backend aplica en ClienteService.validar().
 */
export function PaginaClientes() {
  // El Veterinario solo consulta clientes; crear/editar/eliminar según permisos.
  const permisos = usePermisos()
  const puedeCrear = permisos.puede('CLIENTES', 'CREAR')
  const puedeEditar = permisos.puede('CLIENTES', 'EDITAR')
  const puedeEliminar = permisos.puede('CLIENTES', 'ELIMINAR')

  const [pagina, setPagina] = useState(0)

  // Buscador: espera 300 ms tras la última tecla para no consultar en cada letra.
  const [busqueda, setBusqueda] = useState('')
  const [busquedaAplicada, setBusquedaAplicada] = useState('')
  useEffect(() => {
    const t = setTimeout(() => {
      setBusquedaAplicada(busqueda.trim())
      setPagina(0)
    }, 300)
    return () => clearTimeout(t)
  }, [busqueda])

  const paginaResp = useClientesPaginado(pagina, TAMANIO_PAGINA, busquedaAplicada)
  const mascotas = mascotasApi.useLista()

  const [modalAbierto, setModalAbierto] = useState(false)
  const [registroEditado, setRegistroEditado] = useState<Cliente | null>(null)
  const [registroAEliminar, setRegistroAEliminar] = useState<Cliente | null>(null)

  const eliminar = clientesApi.useEliminar()

  const mascotasPorCliente = useMemo(() => {
    const conteo = new Map<string, number>()
    for (const m of mascotas.data ?? []) {
      conteo.set(m.idCliente, (conteo.get(m.idCliente) ?? 0) + 1)
    }
    return conteo
  }, [mascotas.data])

  const columnas = useMemo<ColumnDef<Cliente, unknown>[]>(
    () => [
      { accessorKey: 'identificacion', header: 'Identificación' },
      { accessorKey: 'nombres', header: 'Nombres' },
      {
        accessorKey: 'direccion',
        header: 'Dirección',
        cell: ({ getValue }) => (getValue() as string | null) || '—',
      },
      {
        accessorKey: 'correo',
        header: 'Correo',
        cell: ({ getValue }) => (getValue() as string | null) || '—',
      },
      {
        accessorKey: 'telefono',
        header: 'Teléfono',
        cell: ({ getValue }) => (getValue() as string | null) || '—',
      },
      {
        id: 'mascotas',
        header: 'Mascotas',
        cell: ({ row }) => {
          const total = mascotasPorCliente.get(row.original.idCliente) ?? 0
          return total === 0 ? (
            <Badge>Sin mascotas</Badge>
          ) : (
            <Link
              to={`/app/mascotas?cliente=${row.original.idCliente}`}
              className="text-acento-600 hover:text-acento-700 hover:underline"
            >
              {total}
              <span className="ml-1">{total === 1 ? 'mascota' : 'mascotas'}</span>
            </Link>
          )
        },
      },
      {
        id: 'acciones',
        header: '',
        cell: ({ row }) => (
          <div className="flex justify-end gap-1">
            {puedeEditar && (
            <button
              onClick={() => {
                setRegistroEditado(row.original)
                setModalAbierto(true)
              }}
              className="rounded-lg p-1.5 text-slate-500 hover:bg-slate-100 hover:text-brand-700"
              aria-label="Editar cliente"
            >
              <Pencil className="h-4 w-4" />
            </button>
            )}
            {puedeEliminar && (
            <button
              onClick={() => setRegistroAEliminar(row.original)}
              className="rounded-lg p-1.5 text-slate-500 hover:bg-red-50 hover:text-red-600"
              aria-label="Eliminar cliente"
            >
              <Trash2 className="h-4 w-4" />
            </button>
            )}
          </div>
        ),
      },
    ],
    [mascotasPorCliente, puedeEditar, puedeEliminar],
  )

  const tabla = useReactTable({
    data: paginaResp.data?.contenido ?? [],
    columns: columnas as ColumnDef<Cliente, unknown>[],
    getCoreRowModel: getCoreRowModel(),
  })

  function abrirCreacion() {
    setRegistroEditado(null)
    setModalAbierto(true)
  }

  return (
    <div>
      <CabeceraPagina
        titulo="Clientes"
        descripcion="Propietarios registrados en la clínica"
        acciones={
          puedeCrear ? (
            <Boton onClick={abrirCreacion}>
              <Plus className="h-4 w-4" />
              Nuevo
            </Boton>
          ) : undefined
        }
      />

      <div className="mb-3 max-w-md">
        <div className="relative">
          <Search className="pointer-events-none absolute left-3 top-1/2 h-4 w-4 -translate-y-1/2 text-slate-400" />
          <Input
            value={busqueda}
            onChange={(e) => setBusqueda(e.target.value)}
            placeholder="Buscar por nombre, cédula/RUC, correo o teléfono…"
            className="pl-9"
            maxLength={100}
          />
        </div>
      </div>

      {paginaResp.isLoading || mascotas.isLoading ? (
        <Cargando />
      ) : paginaResp.isError ? (
        <MensajeError error={paginaResp.error} />
      ) : (
        <div className="rounded-xl border border-slate-200 bg-white">
          <div className="overflow-x-auto">
            <table className="w-full text-sm">
              <thead className="bg-slate-50 text-left">
                {tabla.getHeaderGroups().map((grupo) => (
                  <tr key={grupo.id}>
                    {grupo.headers.map((header) => (
                      <th
                        key={header.id}
                        className="whitespace-nowrap px-4 py-2.5 text-xs font-semibold uppercase tracking-wide text-slate-500"
                      >
                        {header.isPlaceholder
                          ? null
                          : flexRender(header.column.columnDef.header, header.getContext())}
                      </th>
                    ))}
                  </tr>
                ))}
              </thead>
              <tbody className="divide-y divide-slate-100">
                {tabla.getRowModel().rows.map((fila) => (
                  <tr key={fila.id} className="hover:bg-slate-50/70">
                    {fila.getVisibleCells().map((celda) => (
                      <td key={celda.id} className="px-4 py-2.5 text-slate-700">
                        {flexRender(celda.column.columnDef.cell, celda.getContext())}
                      </td>
                    ))}
                  </tr>
                ))}
              </tbody>
            </table>
            {(paginaResp.data?.contenido.length ?? 0) === 0 && <SinDatos />}
          </div>

          <div className="flex items-center justify-between border-t border-slate-200 px-4 py-2.5 text-sm text-slate-600">
            <span>
              Página {(paginaResp.data?.pagina ?? 0) + 1} de {Math.max(paginaResp.data?.totalPaginas ?? 1, 1)}{' '}
              · {paginaResp.data?.totalRegistros ?? 0} clientes
            </span>
            <div className="flex gap-1">
              <button
                onClick={() => setPagina((p) => Math.max(0, p - 1))}
                disabled={pagina === 0}
                className="rounded-lg p-1.5 hover:bg-slate-100 disabled:opacity-40"
                aria-label="Página anterior"
              >
                <ChevronLeft className="h-4 w-4" />
              </button>
              <button
                onClick={() => setPagina((p) => p + 1)}
                disabled={pagina + 1 >= (paginaResp.data?.totalPaginas ?? 1)}
                className="rounded-lg p-1.5 hover:bg-slate-100 disabled:opacity-40"
                aria-label="Página siguiente"
              >
                <ChevronRight className="h-4 w-4" />
              </button>
            </div>
          </div>
        </div>
      )}

      <ModalCliente
        abierto={modalAbierto}
        registro={registroEditado}
        onCerrar={() => {
          setModalAbierto(false)
          setRegistroEditado(null)
        }}
      />

      <Modal
        abierto={Boolean(registroAEliminar)}
        titulo="Eliminar cliente"
        onCerrar={() => setRegistroAEliminar(null)}
      >
        <p className="text-sm text-slate-600">
          Esta acción no se puede deshacer. Si el cliente tiene mascotas o facturas asociadas, el
          servidor rechazará la operación.
        </p>
        {eliminar.error && (
          <div className="mt-3">
            <MensajeError error={eliminar.error} />
          </div>
        )}
        <div className="mt-5 flex justify-end gap-2">
          <Boton variante="secundario" onClick={() => setRegistroAEliminar(null)}>
            Cancelar
          </Boton>
          <Boton
            variante="peligro"
            cargando={eliminar.isPending}
            onClick={() =>
              registroAEliminar &&
              eliminar.mutate(registroAEliminar.idCliente, {
                onSuccess: () => setRegistroAEliminar(null),
              })
            }
          >
            Eliminar
          </Boton>
        </div>
      </Modal>
    </div>
  )
}

function ModalCliente({
  abierto,
  registro,
  onCerrar,
}: {
  abierto: boolean
  registro: Cliente | null
  onCerrar: () => void
}) {
  const crear = clientesApi.useCrear()
  const actualizar = clientesApi.useActualizar()

  // El SuperUsuario no tiene una empresa propia en su token (ve todas las
  // veterinarias), así que el backend le exige `idEmpresa` explícito en el
  // body de creación/edición (ver ClienteService.crear/actualizar). Para
  // cualquier otro rol el backend lo resuelve solo desde el token y este
  // selector ni se muestra.
  const idEmpresaSesion = useSesion((s) => s.idEmpresa)
  const rol = useSesion((s) => s.rol)
  const esSuper = esSuperUsuario(rol)
  const empresas = empresasApi.useLista({ enabled: esSuper })

  const [identificacion, setIdentificacion] = useState('')
  const [nombres, setNombres] = useState('')
  const [idEmpresa, setIdEmpresa] = useState('')
  const [tipoDocumento, setTipoDocumento] = useState<TipoDocumento>('CEDULA')
  const [direccion, setDireccion] = useState('')
  const [correo, setCorreo] = useState('')
  const [telefono, setTelefono] = useState('')

  // Sincroniza el formulario cada vez que se abre el modal (nuevo o edición).
  useEffect(() => {
    if (abierto) {
      setIdentificacion(registro?.identificacion ?? '')
      setNombres(registro?.nombres ?? '')
      setIdEmpresa(registro?.idEmpresa ?? '')
      setTipoDocumento((registro?.tipoDocumento as TipoDocumento | undefined) ?? 'CEDULA')
      setDireccion(registro?.direccion ?? '')
      setCorreo(registro?.correo ?? '')
      setTelefono(registro?.telefono ?? '')
    }
  }, [abierto, registro])

  function cerrarYLimpiar() {
    setIdentificacion('')
    setNombres('')
    setIdEmpresa('')
    setTipoDocumento('CEDULA')
    setDireccion('')
    setCorreo('')
    setTelefono('')
    crear.reset()
    actualizar.reset()
    onCerrar()
  }

  const documentoLimpio = identificacion.replace(/\D/g, '')
  const esRuc = tipoDocumento === 'RUC'
  const documentoCompleto = esRuc ? documentoLimpio.length === 13 : documentoLimpio.length === 10
  const documentoValido =
    documentoCompleto &&
    (esRuc ? rucEcuatorianoValido(identificacion) : cedulaEcuatorianaValida(identificacion))
  const errorDocumento = documentoCompleto && !documentoValido
    ? esRuc
      ? 'El RUC ecuatoriano no es válido'
      : 'La cédula ecuatoriana no es válida'
    : undefined

  // Para un RUC la razón social puede contener números (ej. "Distribuidora
  // 2000 S.A."), así que el formato de solo letras se aplica únicamente a los
  // nombres de persona natural.
  const nombresInvalidos = !esRuc && nombres.length > 0 && !PATRON_NOMBRE.test(nombres)
  const errorNombres = nombresInvalidos
    ? 'Los nombres solo pueden contener letras y espacios'
    : undefined

  // Igual que en Veterinarias: solo @gmail.com, @hotmail.com u @outlook.com.
  const correoInvalido =
    correo.length > 0 && !PATRON_CORREO_VETERINARIA.test(correo.trim().toLowerCase())
  const errorCorreo = correoInvalido
    ? 'Solo se permiten correos @gmail.com, @hotmail.com u @outlook.com'
    : undefined

  const telefonoCorto = Boolean(mensajeErrorTelefono(telefono))
  const errorTelefono = telefonoCorto
    ? mensajeErrorTelefono(telefono)
    : undefined

  function enviar(e: FormEvent) {
    e.preventDefault()
    // El backend exige `idEmpresa` en el body cuando quien crea/edita es
    // SuperUsuario (ve clientes de todas las veterinarias, no puede inferir
    // el tenant); para el resto de roles lo ignora y usa el de su token.
    const empresaEnviada = esSuper ? idEmpresa : (registro?.idEmpresa ?? idEmpresaSesion)

    if (registro) {
      actualizar.mutate(
        {
          id: registro.idCliente,
          datos: {
            identificacion,
            nombres,
            tipoDocumento,
            idEmpresa: empresaEnviada ?? undefined,
            direccion: direccion || undefined,
            correo: correo || undefined,
            telefono: telefono || undefined,
          },
        },
        { onSuccess: cerrarYLimpiar },
      )
    } else {
      crear.mutate(
        {
          identificacion,
          nombres,
          tipoDocumento,
          idEmpresa: empresaEnviada || undefined,
          direccion: direccion || undefined,
          correo: correo || undefined,
          telefono: telefono || undefined,
        } as Partial<Cliente>,
        { onSuccess: cerrarYLimpiar },
      )
    }
  }

  const error = crear.error ?? actualizar.error
  const enviando = crear.isPending || actualizar.isPending
  const faltaEmpresa = esSuper && !idEmpresa

  return (
    <Modal
      abierto={abierto}
      titulo={registro ? 'Editar cliente' : 'Nuevo cliente'}
      onCerrar={cerrarYLimpiar}
      ancho="max-w-lg"
    >
      <form className="space-y-4" onSubmit={enviar}>
        {esSuper && (
          <Campo etiqueta="Veterinaria" requerido ayuda="Como SuperUsuario, elige a qué veterinaria pertenece">
            <Select value={idEmpresa} onChange={(e) => setIdEmpresa(e.target.value)}>
              <option value="">Seleccionar</option>
              {(empresas.data ?? []).map((emp) => (
                <option key={emp.idEmpresa} value={emp.idEmpresa}>
                  {emp.razonSocial} · {emp.ruc}
                </option>
              ))}
            </Select>
          </Campo>
        )}

        <Campo etiqueta="Tipo de documento" requerido>
          <Select value={tipoDocumento} onChange={(e) => setTipoDocumento(e.target.value as TipoDocumento)}>
            <option value="CEDULA">Cédula</option>
            <option value="RUC">RUC</option>
          </Select>
        </Campo>

        <Campo
          etiqueta={esRuc ? 'RUC' : 'Cédula'}
          requerido
          ayuda={esRuc ? '13 dígitos, RUC ecuatoriano' : '10 dígitos, cédula ecuatoriana'}
          error={errorDocumento}
        >
          <Input
            value={identificacion}
            onChange={(e) => setIdentificacion(limpiarDigitos(e.target.value))}
            maxLength={esRuc ? 13 : 10}
            inputMode="numeric"
            placeholder={esRuc ? '1790012345001' : '1712345678'}
          />
        </Campo>

        <Campo
          etiqueta={esRuc ? 'Razón social' : 'Nombres completos'}
          requerido
          ayuda={esRuc ? undefined : 'Solo letras y espacios, sin números'}
          error={errorNombres}
        >
          <Input
            value={nombres}
            onChange={(e) =>
              setNombres(esRuc ? e.target.value : limpiarNombre(e.target.value))
            }
            maxLength={150}
          />
        </Campo>

        <Campo
          etiqueta="Dirección"
          ayuda="Opcional. Calle, número y referencia; no puede ser solo números."
          error={direccion.length > 0 ? errorDireccion(direccion) : undefined}
        >
          <Input
            value={direccion}
            onChange={(e) => setDireccion(limpiarDireccion(e.target.value))}
            maxLength={200}
          />
        </Campo>

        <Campo etiqueta="Correo" error={errorCorreo}>
          <Input
            type="email"
            value={correo}
            onChange={(e) => setCorreo(e.target.value)}
            maxLength={100}
            placeholder="correo@gmail.com"
          />
        </Campo>

        <Campo
          etiqueta="Teléfono"
          ayuda={`${MAX_DIGITOS_TELEFONO} dígitos, empieza por 0 (ej. 0991234567)`}
          error={errorTelefono}
        >
          <Input
            value={telefono}
            onChange={(e) => setTelefono(limpiarTelefono(e.target.value))}
            maxLength={MAX_DIGITOS_TELEFONO}
            inputMode="tel"
            placeholder="0991234567"
          />
        </Campo>

        {error && <MensajeError error={error} />}

        <div className="flex justify-end gap-2 pt-2">
          <Boton type="button" variante="secundario" onClick={cerrarYLimpiar}>
            Cancelar
          </Boton>
          <Boton
            type="submit"
            cargando={enviando}
            disabled={
              (documentoCompleto && !documentoValido) ||
              nombresInvalidos ||
              (direccion.length > 0 && Boolean(errorDireccion(direccion))) ||
              correoInvalido ||
              telefonoCorto ||
              faltaEmpresa
            }
          >
            {registro ? 'Guardar cambios' : 'Crear cliente'}
          </Boton>
        </div>
      </form>
    </Modal>
  )
}
