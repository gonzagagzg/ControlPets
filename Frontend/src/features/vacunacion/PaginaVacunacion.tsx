import { useMemo } from 'react'
import type { ColumnDef } from '@tanstack/react-table'
import { differenceInCalendarDays, parseISO } from 'date-fns'
import { PaginaCrud } from '@/shared/components/crud/PaginaCrud'
import { Badge } from '@/shared/components/ui'
import { formatearFecha, indexarPor } from '@/shared/lib/utils'
import {
  mascotaVacunasApi,
  mascotasApi,
  vacunasApi,
  veterinariosApi,
} from '@/shared/api/recursos'
import { useClientesTodos } from '@/features/clientes/api'
import { useSesion } from '@/shared/session/sesion'
import type { MascotaVacuna } from '@/shared/types/api'

/** Días de anticipación para avisar que una vacuna está por vencer. */
const DIAS_AVISO = 30

type EstadoDosis = { texto: string; tono: 'exito' | 'alerta' | 'peligro' | 'neutro' }

/** Estado de la próxima dosis respecto de hoy. */
export function estadoProximaDosis(fecha: string | null, hoy = new Date()): EstadoDosis {
  if (!fecha) return { texto: 'Dosis única', tono: 'neutro' }
  const dias = differenceInCalendarDays(parseISO(fecha), hoy)
  if (dias < 0) return { texto: `Vencida hace ${-dias} d`, tono: 'peligro' }
  if (dias <= DIAS_AVISO) return { texto: dias === 0 ? 'Vence hoy' : `En ${dias} días`, tono: 'alerta' }
  return { texto: 'Al día', tono: 'exito' }
}

export function PaginaVacunacion() {
  const mascotas = mascotasApi.useLista()
  const clientes = useClientesTodos()
  const vacunas = vacunasApi.useLista()
  const veterinarios = veterinariosApi.useLista()
  const esVeterinario = useSesion((s) => s.rol) === 'Veterinario'

  const porMascota = useMemo(() => indexarPor(mascotas.data, 'idMascota'), [mascotas.data])
  const porCliente = useMemo(() => indexarPor(clientes.data, 'idCliente'), [clientes.data])
  const porVacuna = useMemo(() => indexarPor(vacunas.data, 'idVacuna'), [vacunas.data])
  const porVeterinario = useMemo(
    () => indexarPor(veterinarios.data, 'idVeterinario'),
    [veterinarios.data],
  )

  const columnas = useMemo<ColumnDef<MascotaVacuna, unknown>[]>(
    () => [
      {
        id: 'mascota',
        header: 'Mascota',
        accessorFn: (v) => porMascota.get(v.idMascota)?.nombre ?? '—',
      },
      {
        id: 'propietario',
        header: 'Propietario',
        accessorFn: (v) => {
          const mascota = porMascota.get(v.idMascota)
          return mascota ? (porCliente.get(mascota.idCliente)?.nombres ?? '—') : '—'
        },
      },
      {
        id: 'vacuna',
        header: 'Vacuna',
        accessorFn: (v) => porVacuna.get(String(v.idVacuna))?.nombre ?? '—',
      },
      {
        id: 'aplicacion',
        header: 'Aplicada',
        accessorFn: (v) => formatearFecha(v.fechaAplicacion),
      },
      {
        id: 'lote',
        header: 'Lote',
        accessorFn: (v) => v.lote ?? '—',
      },
      {
        id: 'veterinario',
        header: 'Aplicó',
        accessorFn: (v) =>
          v.idVeterinario ? (porVeterinario.get(v.idVeterinario)?.nombres ?? '—') : '—',
      },
      {
        id: 'proxima',
        header: 'Próxima dosis',
        // Ordena por fecha real (las vencidas primero al ordenar ascendente).
        accessorFn: (v) => v.fechaProximaDosis ?? '9999-12-31',
        cell: ({ row }) => {
          const v = row.original
          const estado = estadoProximaDosis(v.fechaProximaDosis)
          return (
            <div className="flex flex-col gap-1">
              <span>{v.fechaProximaDosis ? formatearFecha(v.fechaProximaDosis) : '—'}</span>
              <Badge tono={estado.tono}>{estado.texto}</Badge>
            </div>
          )
        },
      },
    ],
    [porMascota, porCliente, porVacuna, porVeterinario],
  )

  // El backend ya filtra por empresa activa a partir del token, así que no
  // hace falta re-filtrar aquí.
  const mascotasEmpresa = mascotas.data ?? []
  const veterinariosEmpresa = veterinarios.data ?? []

  return (
    <PaginaCrud<MascotaVacuna>
      titulo="Vacunación"
      singular="registro de vacunación"
      modulo="VACUNACION"
      descripcion="Vacunas aplicadas por mascota. La próxima dosis la calcula el sistema según la vacuna."
      api={mascotaVacunasApi}
      campoId="idMascotaVacuna"
      multiEmpresa
      cargando={
        mascotas.isLoading || clientes.isLoading || vacunas.isLoading || veterinarios.isLoading
      }
      columnas={columnas}
      campos={[
        {
          nombre: 'idMascota',
          buscable: true,
          etiqueta: 'Mascota',
          tipo: 'select',
          requerido: true,
          opciones: mascotasEmpresa.map((m) => ({
            valor: m.idMascota,
            etiqueta: `${m.nombre} — ${porCliente.get(m.idCliente)?.nombres ?? '?'}`,
          })),
        },
        {
          nombre: 'idVacuna',
          etiqueta: 'Vacuna',
          tipo: 'select',
          requerido: true,
          opcionesNumericas: true,
          opciones: (vacunas.data ?? []).map((v) => ({
            valor: v.idVacuna,
            etiqueta: v.intervaloMeses
              ? `${v.nombre} (refuerzo cada ${v.intervaloMeses} meses)`
              : `${v.nombre} (dosis única)`,
          })),
        },
        {
          nombre: 'fechaAplicacion',
          etiqueta: 'Fecha de aplicación',
          tipo: 'fecha',
          requerido: true,
          maxHoy: true,
          ayuda: 'Día en que se aplicó la vacuna (hoy o una fecha anterior)',
        },
        {
          nombre: 'lote',
          etiqueta: 'Lote',
          tipo: 'texto',
          maxLength: 50,
          ayuda: 'Número de lote del frasco (opcional)',
        },
        // El Veterinario queda registrado automáticamente; los demás roles lo eligen.
        ...(esVeterinario
          ? []
          : [
              {
                nombre: 'idVeterinario' as const,
                etiqueta: 'Aplicada por',
                tipo: 'select' as const,
                opciones: veterinariosEmpresa.map((v) => ({
                  valor: v.idVeterinario,
                  etiqueta: v.nombres ?? v.codigoVeterinario ?? v.idVeterinario,
                })),
              },
            ]),
        {
          nombre: 'observaciones',
          etiqueta: 'Observaciones',
          tipo: 'textarea',
          maxLength: 255,
          anchoCompleto: true,
        },
      ]}
    />
  )
}
