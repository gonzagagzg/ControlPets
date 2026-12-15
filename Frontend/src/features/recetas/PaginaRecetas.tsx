import { useMemo, useState } from 'react'
import { useNavigate } from 'react-router-dom'
import type { ColumnDef } from '@tanstack/react-table'
import { useMutation, useQueryClient } from '@tanstack/react-query'
import { CalendarDays, Info, PackageCheck } from 'lucide-react'
import {
  citasApi,
  historialesApi,
  mascotasApi,
  movimientosApi,
  productosApi,
  recetaDetallesApi,
  recetasApi,
} from '@/shared/api/recursos'
import { api } from '@/shared/api/client'
import { TablaDatos } from '@/shared/components/TablaDatos'
import { Badge, Boton, CabeceraPagina, Cargando, MensajeError, Modal } from '@/shared/components/ui'
import { cn, formatearFechaHora, indexarPor } from '@/shared/lib/utils'
import type { Receta } from '@/shared/types/api'
import { usePermisos } from '@/shared/session/permisos'

/**
 * Recetas emitidas desde las consultas clínicas.
 *
 * Farmacia (rol con RECETAS/DESPACHAR) entrega los medicamentos desde aquí:
 * al despachar, el backend descuenta el stock y registra la salida en
 * Inventario en una sola transacción. La factura la emite Recepción.
 */

const FILTROS = ['Pendientes', 'Despachadas', 'Todas'] as const
type Filtro = (typeof FILTROS)[number]

export function PaginaRecetas() {
  const navigate = useNavigate()
  const permisos = usePermisos()
  const puedeDespachar = permisos.puede('RECETAS', 'DESPACHAR')
  const puedeRecetar = permisos.puede('RECETAS', 'CREAR')

  const recetas = recetasApi.useLista()
  const detalles = recetaDetallesApi.useLista()
  const productos = productosApi.useLista({ enabled: permisos.puede('PRODUCTOS', 'LISTAR') })
  // El Farmacéutico consulta recetas pero no tiene acceso a la parte clínica:
  // solo se piden los datos que su rol puede ver (si no, se muestra "—").
  const historiales = historialesApi.useLista({ enabled: permisos.puede('HISTORIALES', 'LISTAR') })
  const citas = citasApi.useLista({ enabled: permisos.puede('CITAS', 'LISTAR') })
  const mascotas = mascotasApi.useLista({ enabled: permisos.puede('MASCOTAS', 'LISTAR') })

  const [filtro, setFiltro] = useState<Filtro>('Pendientes')
  const [recetaAbierta, setRecetaAbierta] = useState<Receta | null>(null)

  const porHistorial = useMemo(() => indexarPor(historiales.data, 'idHistorial'), [historiales.data])
  const porCita = useMemo(() => indexarPor(citas.data, 'idCita'), [citas.data])
  const porMascota = useMemo(() => indexarPor(mascotas.data, 'idMascota'), [mascotas.data])
  const porProducto = useMemo(() => indexarPor(productos.data, 'idProducto'), [productos.data])

  const lineasPorReceta = useMemo(() => {
    const mapa = new Map<string, NonNullable<typeof detalles.data>>()
    for (const d of detalles.data ?? []) {
      mapa.set(d.idReceta, [...(mapa.get(d.idReceta) ?? []), d])
    }
    return mapa
  }, [detalles.data])

  // El backend ya filtra por empresa activa a partir del token.
  const datos = useMemo(() => {
    const todas = recetas.data ?? []
    if (filtro === 'Pendientes') return todas.filter((r) => r.estado !== 'Despachada')
    if (filtro === 'Despachadas') return todas.filter((r) => r.estado === 'Despachada')
    return todas
  }, [recetas.data, filtro])

  const citaDeReceta = (r: Receta) => {
    const historial = porHistorial.get(r.idHistorial)
    return historial ? porCita.get(historial.idCita) : undefined
  }

  const columnas = useMemo<ColumnDef<Receta, unknown>[]>(
    () => [
      {
        id: 'fecha',
        header: 'Fecha',
        accessorFn: (r) =>
          formatearFechaHora(r.fechaConsulta ?? citaDeReceta(r)?.fechaHora ?? undefined),
      },
      {
        id: 'mascota',
        header: 'Mascota',
        accessorFn: (r) => {
          if (r.mascota) return r.mascota
          const cita = citaDeReceta(r)
          return cita ? (porMascota.get(cita.idMascota)?.nombre ?? '—') : '—'
        },
      },
      {
        id: 'propietario',
        header: 'Propietario',
        accessorFn: (r) => r.propietario ?? '—',
      },
      {
        id: 'medicamentos',
        header: 'Medicamentos',
        accessorFn: (r) =>
          (lineasPorReceta.get(r.idReceta) ?? [])
            .map((l) => porProducto.get(l.idProducto)?.nombre ?? 'Producto')
            .join(', ') || '—',
        cell: ({ getValue }) => (
          <span className="line-clamp-2 max-w-xs">{getValue() as string}</span>
        ),
      },
      {
        id: 'estado',
        header: 'Estado',
        accessorFn: (r) => r.estado,
        cell: ({ row }) =>
          row.original.estado === 'Despachada' ? (
            <div className="flex flex-col gap-0.5">
              <Badge tono="exito">Despachada</Badge>
              <span className="text-xs text-slate-500">
                {formatearFechaHora(row.original.fechaDespacho ?? undefined)}
              </span>
            </div>
          ) : (
            <Badge tono="alerta">Pendiente</Badge>
          ),
      },
      {
        id: 'acciones',
        header: '',
        enableSorting: false,
        cell: ({ row }) => {
          const receta = row.original
          const cita = citaDeReceta(receta)
          return (
            <div className="flex justify-end gap-1">
              <button
                onClick={() => setRecetaAbierta(receta)}
                className={cn(
                  'rounded-lg px-2.5 py-1 text-sm font-medium',
                  puedeDespachar && receta.estado !== 'Despachada'
                    ? 'bg-brand-600 text-white hover:bg-brand-700'
                    : 'text-brand-700 hover:bg-brand-50',
                )}
              >
                {puedeDespachar && receta.estado !== 'Despachada' ? 'Despachar' : 'Ver detalle'}
              </button>
              {cita && (
                <button
                  onClick={() => navigate(`/app/historiales?cita=${cita.idCita}`)}
                  className="rounded-lg px-2.5 py-1 text-sm font-medium text-brand-700 hover:bg-brand-50"
                >
                  Ver consulta
                </button>
              )}
            </div>
          )
        },
      },
    ],
    // eslint-disable-next-line react-hooks/exhaustive-deps
    [porHistorial, porCita, porMascota, porProducto, lineasPorReceta, navigate, puedeDespachar],
  )

  const cargandoOpcional = (q: { isLoading: boolean; fetchStatus: string }) =>
    q.isLoading && q.fetchStatus !== 'idle'

  if (
    permisos.cargando ||
    recetas.isLoading ||
    detalles.isLoading ||
    cargandoOpcional(productos) ||
    cargandoOpcional(historiales) ||
    cargandoOpcional(citas) ||
    cargandoOpcional(mascotas)
  ) {
    return <Cargando />
  }

  const pendientes = (recetas.data ?? []).filter((r) => r.estado !== 'Despachada').length

  return (
    <>
      <CabeceraPagina
        titulo="Recetas"
        descripcion={
          puedeDespachar
            ? 'Entrega de medicamentos en farmacia. Al despachar se descuenta el stock automáticamente.'
            : 'Prescripciones emitidas desde las consultas clínicas'
        }
      />

      {puedeRecetar && (
        <div className="mb-4 flex flex-col gap-3 rounded-lg border border-acento-200 bg-acento-50 p-3 text-sm text-acento-800 sm:flex-row sm:items-center sm:justify-between">
          <p className="flex gap-2">
            <Info className="mt-0.5 h-4 w-4 shrink-0" />
            <span>
              Para <strong>emitir una receta</strong>: en la <strong>Agenda</strong>, pulse{' '}
              <strong>Atender</strong> en la cita, registre la consulta y use{' '}
              <strong>Emitir receta</strong>.
            </span>
          </p>
          <Boton variante="secundario" onClick={() => navigate('/app/citas')}>
            <CalendarDays className="h-4 w-4" />
            Ir a la agenda
          </Boton>
        </div>
      )}

      {recetas.isError && (
        <div className="mb-4">
          <MensajeError error={recetas.error} />
        </div>
      )}

      <div className="mb-4 flex gap-1 border-b border-slate-200">
        {FILTROS.map((f) => (
          <button
            key={f}
            onClick={() => setFiltro(f)}
            className={cn(
              '-mb-px border-b-2 px-3 py-2 text-sm font-medium transition-colors',
              filtro === f
                ? 'border-brand-600 text-brand-700'
                : 'border-transparent text-slate-500 hover:text-slate-800',
            )}
          >
            {f}
            {f === 'Pendientes' && pendientes > 0 && (
              <span className="ml-1.5 rounded-full bg-acento-100 px-1.5 text-xs text-acento-700">
                {pendientes}
              </span>
            )}
          </button>
        ))}
      </div>

      <TablaDatos datos={datos} columnas={columnas} buscarPlaceholder="Buscar receta…" />

      <ModalDespacho
        receta={recetaAbierta}
        lineas={recetaAbierta ? (lineasPorReceta.get(recetaAbierta.idReceta) ?? []) : []}
        porProducto={porProducto}
        puedeDespachar={puedeDespachar}
        onCerrar={() => setRecetaAbierta(null)}
      />
    </>
  )
}

/* ------------------------------------------------------------ despacho */

function ModalDespacho({
  receta,
  lineas,
  porProducto,
  puedeDespachar,
  onCerrar,
}: {
  receta: Receta | null
  lineas: NonNullable<ReturnType<typeof recetaDetallesApi.useLista>['data']>
  porProducto: Map<string, { nombre: string; stockActual: number }>
  puedeDespachar: boolean
  onCerrar: () => void
}) {
  const qc = useQueryClient()

  const despachar = useMutation({
    mutationFn: (idReceta: string) => api.post(`/api/recetas/${idReceta}/despachar`, {}),
    onSuccess: async () => {
      // El despacho cambia la receta, el stock y el inventario.
      await Promise.all([
        qc.invalidateQueries({ queryKey: recetasApi.claves.todos }),
        qc.invalidateQueries({ queryKey: productosApi.claves.todos }),
        qc.invalidateQueries({ queryKey: movimientosApi.claves.todos }),
      ])
      onCerrar()
    },
  })

  if (!receta) return null

  const pendiente = receta.estado !== 'Despachada'

  // Unidades por producto (un mismo medicamento puede estar en varias líneas).
  const totales = new Map<string, number>()
  for (const l of lineas) totales.set(l.idProducto, (totales.get(l.idProducto) ?? 0) + (l.cantidad ?? 1))
  const faltantes = [...totales.entries()].filter(
    ([id, cantidad]) => (porProducto.get(id)?.stockActual ?? 0) < cantidad,
  )

  return (
    <Modal
      abierto
      titulo={
        (pendiente && puedeDespachar ? 'Despachar receta' : 'Detalle de la receta') +
        (receta.mascota ? ` — ${receta.mascota}` : '')
      }
      onCerrar={() => {
        despachar.reset()
        onCerrar()
      }}
      ancho="max-w-2xl"
    >
      <div className="space-y-3">
        <div className="grid grid-cols-2 gap-x-4 gap-y-2 rounded-lg bg-slate-50 px-3.5 py-3 text-sm">
          <div>
            <p className="text-xs text-slate-500">Mascota</p>
            <p className="font-medium text-slate-900">{receta.mascota ?? '—'}</p>
          </div>
          <div>
            <p className="text-xs text-slate-500">Propietario</p>
            <p className="font-medium text-slate-900">{receta.propietario ?? '—'}</p>
          </div>
          <div>
            <p className="text-xs text-slate-500">Fecha de la consulta</p>
            <p className="font-medium text-slate-900">
              {formatearFechaHora(receta.fechaConsulta ?? undefined)}
            </p>
          </div>
          <div>
            <p className="text-xs text-slate-500">Recetado por</p>
            <p className="font-medium text-slate-900">{receta.veterinario ?? '—'}</p>
          </div>
        </div>

        {lineas.length === 0 && (
          <p className="text-sm text-slate-500">La receta no tiene medicamentos.</p>
        )}

        {lineas.map((l) => {
          const producto = porProducto.get(l.idProducto)
          return (
            <div
              key={l.idDetalleReceta}
              className="flex items-start justify-between gap-3 rounded-lg border border-slate-200 px-3.5 py-2.5"
            >
              <div className="min-w-0">
                <p className="text-sm font-medium text-slate-900">{producto?.nombre ?? 'Producto'}</p>
                <p className="text-xs text-slate-500">
                  {l.dosis} · {l.frecuencia} · {l.duracionDias} días
                </p>
              </div>
              <div className="shrink-0 text-right">
                <p className="text-sm font-semibold text-slate-900">{l.cantidad ?? 1} u.</p>
                {pendiente && producto && (
                  <p
                    className={cn(
                      'text-xs',
                      producto.stockActual >= (totales.get(l.idProducto) ?? 0)
                        ? 'text-slate-500'
                        : 'font-medium text-red-600',
                    )}
                  >
                    Stock: {producto.stockActual}
                  </p>
                )}
              </div>
            </div>
          )
        })}

        {receta.indicacionesGenerales && (
          <p className="rounded-lg bg-slate-50 px-3.5 py-2.5 text-sm text-slate-700">
            <span className="font-medium">Indicaciones: </span>
            {receta.indicacionesGenerales}
          </p>
        )}

        {!pendiente && (
          <p className="text-sm text-emerald-700">
            Entregada el {formatearFechaHora(receta.fechaDespacho ?? undefined)}.
          </p>
        )}

        {pendiente && puedeDespachar && faltantes.length > 0 && (
          <p className="rounded-lg border border-red-200 bg-red-50 px-3.5 py-2.5 text-sm text-red-700">
            No hay stock suficiente de{' '}
            {faltantes.map(([id]) => porProducto.get(id)?.nombre ?? 'un producto').join(', ')}.
            Registre un ingreso en Inventario antes de despachar.
          </p>
        )}

        {despachar.error && <MensajeError error={despachar.error} />}

        <div className="flex justify-end gap-2 pt-2">
          <Boton variante="secundario" onClick={onCerrar}>
            Cerrar
          </Boton>
          {pendiente && puedeDespachar && (
            <Boton
              cargando={despachar.isPending}
              disabled={lineas.length === 0 || faltantes.length > 0}
              onClick={() => despachar.mutate(receta.idReceta)}
            >
              <PackageCheck className="h-4 w-4" />
              Confirmar entrega
            </Boton>
          )}
        </div>
      </div>
    </Modal>
  )
}
