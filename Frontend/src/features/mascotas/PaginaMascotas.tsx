import { useCallback, useMemo } from 'react'
import { Link, useSearchParams } from 'react-router-dom'
import type { ColumnDef } from '@tanstack/react-table'
import { PaginaCrud } from '@/shared/components/crud/PaginaCrud'
import { Badge } from '@/shared/components/ui'
import { calcularEdad, formatearFecha, formatearFechaHora, indexarPor } from '@/shared/lib/utils'
import {
  citasApi,
  especiesApi,
  mascotaVacunasApi,
  mascotasApi,
  razasApi,
  vacunasApi,
} from '@/shared/api/recursos'
import { useClientesTodos } from '@/features/clientes/api'
import { estadoProximaDosis } from '@/features/vacunacion/PaginaVacunacion'
import { usePermisos } from '@/shared/session/permisos'
import type { Mascota } from '@/shared/types/api'

/**
 * Pacientes de la clínica.
 *
 * Con ?cliente=<id> (enlace "N mascotas" de Clientes) muestra solo las
 * mascotas de ese propietario, y al crear una nueva lo deja preseleccionado.
 * Para cada mascota se ve también su próxima vacuna y su última consulta
 * (si el rol puede consultar Vacunación y Citas).
 */
export function PaginaMascotas() {
  const [parametros] = useSearchParams()
  const idClienteFiltro = parametros.get('cliente')
  const permisos = usePermisos()

  const clientes = useClientesTodos()
  const razas = razasApi.useLista()
  const especies = especiesApi.useLista()
  const vacunas = vacunasApi.useLista()
  const vacunaciones = mascotaVacunasApi.useLista({
    enabled: permisos.puede('VACUNACION', 'LISTAR'),
  })
  const citas = citasApi.useLista({ enabled: permisos.puede('CITAS', 'LISTAR') })

  const porCliente = useMemo(() => indexarPor(clientes.data, 'idCliente'), [clientes.data])
  const porRaza = useMemo(() => indexarPor(razas.data, 'idRaza'), [razas.data])
  const porEspecie = useMemo(() => indexarPor(especies.data, 'idEspecie'), [especies.data])
  const porVacuna = useMemo(() => indexarPor(vacunas.data, 'idVacuna'), [vacunas.data])

  /** Próxima dosis más cercana por mascota (la más urgente). */
  const proximaVacuna = useMemo(() => {
    const mapa = new Map<string, { fecha: string; vacuna: string }>()
    for (const v of vacunaciones.data ?? []) {
      if (!v.fechaProximaDosis) continue
      const actual = mapa.get(v.idMascota)
      if (!actual || v.fechaProximaDosis < actual.fecha) {
        mapa.set(v.idMascota, {
          fecha: v.fechaProximaDosis,
          vacuna: porVacuna.get(String(v.idVacuna))?.nombre ?? 'Vacuna',
        })
      }
    }
    return mapa
  }, [vacunaciones.data, porVacuna])

  /** Última cita atendida por mascota. */
  const ultimaConsulta = useMemo(() => {
    const mapa = new Map<string, string>()
    for (const c of citas.data ?? []) {
      if (c.estado !== 'Atendida') continue
      const actual = mapa.get(c.idMascota)
      if (!actual || c.fechaHora > actual) mapa.set(c.idMascota, c.fechaHora)
    }
    return mapa
  }, [citas.data])

  const verVacunas = permisos.puede('VACUNACION', 'LISTAR')
  const verCitas = permisos.puede('CITAS', 'LISTAR')

  const columnas = useMemo<ColumnDef<Mascota, unknown>[]>(
    () => [
      { accessorKey: 'nombre', header: 'Nombre' },
      {
        id: 'especie',
        header: 'Especie',
        accessorFn: (m) => {
          const raza = porRaza.get(String(m.idRaza))
          return raza ? (porEspecie.get(String(raza.idEspecie))?.nombre ?? '—') : '—'
        },
      },
      {
        id: 'raza',
        header: 'Raza',
        accessorFn: (m) => porRaza.get(String(m.idRaza))?.nombre ?? '—',
      },
      {
        id: 'cliente',
        header: 'Propietario',
        accessorFn: (m) => porCliente.get(m.idCliente)?.nombres ?? '—',
      },
      {
        id: 'nacimiento',
        header: 'Nacimiento',
        accessorFn: (m) => formatearFecha(m.fechaNacimiento),
      },
      {
        id: 'edad',
        header: 'Edad',
        accessorFn: (m) => calcularEdad(m.fechaNacimiento),
      },
      ...(verVacunas
        ? [
            {
              id: 'proximaVacuna',
              header: 'Próxima vacuna',
              accessorFn: (m: Mascota) => proximaVacuna.get(m.idMascota)?.fecha ?? '9999-12-31',
              cell: ({ row }: { row: { original: Mascota } }) => {
                const proxima = proximaVacuna.get(row.original.idMascota)
                if (!proxima) return <span className="text-slate-400">Sin registro</span>
                const estado = estadoProximaDosis(proxima.fecha)
                return (
                  <div className="flex flex-col gap-0.5">
                    <span>
                      {proxima.vacuna} · {formatearFecha(proxima.fecha)}
                    </span>
                    <Badge tono={estado.tono}>{estado.texto}</Badge>
                  </div>
                )
              },
            } as ColumnDef<Mascota, unknown>,
          ]
        : []),
      ...(verCitas
        ? [
            {
              id: 'ultimaConsulta',
              header: 'Última consulta',
              accessorFn: (m: Mascota) => {
                const fecha = ultimaConsulta.get(m.idMascota)
                return fecha ? formatearFechaHora(fecha) : '—'
              },
            } as ColumnDef<Mascota, unknown>,
          ]
        : []),
    ],
    [porCliente, porRaza, porEspecie, proximaVacuna, ultimaConsulta, verVacunas, verCitas],
  )

  // El backend ya filtra por empresa activa a partir del token.
  const clientesEmpresa = clientes.data ?? []
  const clienteFiltro = idClienteFiltro ? porCliente.get(idClienteFiltro) : undefined

  const filtro = useCallback(
    (m: Mascota) => !idClienteFiltro || m.idCliente === idClienteFiltro,
    [idClienteFiltro],
  )

  return (
    <>
      {idClienteFiltro && (
        <p className="mb-2 text-sm">
          <Link to="/app/mascotas" className="font-medium text-brand-700 hover:underline">
            ← Ver todas las mascotas
          </Link>
        </p>
      )}
      <PaginaCrud<Mascota>
        titulo={clienteFiltro ? `Mascotas de ${clienteFiltro.nombres}` : 'Mascotas'}
        singular="mascota"
        modulo="MASCOTAS"
        descripcion={
          clienteFiltro
            ? `${clienteFiltro.tipoDocumento === 'RUC' ? 'RUC' : 'Cédula'} ${clienteFiltro.identificacion}${
                clienteFiltro.telefono ? ` · Tel. ${clienteFiltro.telefono}` : ''
              }${clienteFiltro.correo ? ` · ${clienteFiltro.correo}` : ''}`
            : 'Pacientes de la clínica'
        }
        api={mascotasApi}
        campoId="idMascota"
        multiEmpresa
        filtro={filtro}
        valoresBase={idClienteFiltro ? { idCliente: idClienteFiltro } : undefined}
        cargando={clientes.isLoading || razas.isLoading || especies.isLoading}
        columnas={columnas}
        campos={[
          {
            nombre: 'nombre',
            etiqueta: 'Nombre',
            tipo: 'texto',
            requerido: true,
            maxLength: 50,
            formato: 'nombre',
          },
          {
            nombre: 'idCliente',
            buscable: true,
            etiqueta: 'Propietario',
            tipo: 'select',
            requerido: true,
            opciones: clientesEmpresa.map((c) => ({
              valor: c.idCliente,
              etiqueta: `${c.nombres} — ${c.identificacion}`,
            })),
          },
          {
            nombre: 'idRaza',
            buscable: true,
            etiqueta: 'Raza',
            tipo: 'select',
            requerido: true,
            opcionesNumericas: true,
            opciones: (razas.data ?? []).map((r) => ({
              valor: r.idRaza,
              etiqueta: `${porEspecie.get(String(r.idEspecie))?.nombre ?? '?'} · ${r.nombre}`,
            })),
          },
          { nombre: 'fechaNacimiento', etiqueta: 'Fecha de nacimiento', tipo: 'fecha', maxHoy: true },
        ]}
      />
    </>
  )
}
