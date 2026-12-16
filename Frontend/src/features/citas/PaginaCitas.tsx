import { useEffect, useMemo, useState } from 'react'
import { useNavigate } from 'react-router-dom'
import { addDays, format, isSameDay, parseISO, startOfDay, startOfWeek } from 'date-fns'
import { es } from 'date-fns/locale'
import { CalendarDays, ChevronLeft, ChevronRight, Plus, Stethoscope } from 'lucide-react'
import {
  citasApi,
  historialesApi,
  mascotasApi,
  usuariosApi,
  veterinariosApi,
} from '@/shared/api/recursos'
import { useClientesTodos } from '@/features/clientes/api'
import {
  Badge,
  Boton,
  CabeceraPagina,

  Cargando,
  MensajeError,
  Modal,
  Select,
  SinDatos,
} from '@/shared/components/ui'
import { FormularioCrud } from '@/shared/components/crud/FormularioCrud'
import { cn, indexarPor } from '@/shared/lib/utils'
import { filtrarPorEmpresa, useSesion } from '@/shared/session/sesion'
import { ESTADOS_CITA, type Cita, type EstadoCita } from '@/shared/types/api'

const TONO_ESTADO: Record<string, 'alerta' | 'exito' | 'peligro' | 'neutro'> = {
  Pendiente: 'alerta',
  Atendida: 'exito',
  Cancelada: 'peligro',
}

/**
 * Normaliza una fecha/hora ISO a 'YYYY-MM-DDTHH:mm' en hora local.
 * Sirve para comparar si dos citas coinciden en el mismo día y la misma hora
 * sin depender de offsets de zona horaria.
 */
/** Minutos que ocupa cada cita (igual que CitaDAO.DURACION_CITA_MINUTOS). */
const DURACION_CITA_MINUTOS = 30

/** ¿Dos citas del mismo veterinario se solapan? Compara el instante real. */
function chocan(a: string | null | undefined, b: string | null | undefined): boolean {
  if (!a || !b) return false
  const ta = new Date(a).getTime()
  const tb = new Date(b).getTime()
  if (Number.isNaN(ta) || Number.isNaN(tb)) return false
  return Math.abs(ta - tb) < DURACION_CITA_MINUTOS * 60_000
}

function claveDiaHora(iso: string | null | undefined): string | null {
  if (!iso) return null
  const d = new Date(iso)
  if (Number.isNaN(d.getTime())) return null
  const pad = (n: number) => String(n).padStart(2, '0')
  return `${d.getFullYear()}-${pad(d.getMonth() + 1)}-${pad(d.getDate())}T${pad(d.getHours())}:${pad(d.getMinutes())}`
}

/**
 * Agenda semanal.
 *
 * Es la pantalla que más se aparta del CRUD genérico porque el valor está en
 * ver la carga del día, no en una tabla: agrupa por día, permite cambiar el
 * estado en un clic y enlaza a la consulta clínica de cada cita.
 */
export function PaginaCitas() {
  const navigate = useNavigate()
  const idEmpresa = useSesion((s) => s.idEmpresa)
  const idUsuarioSesion = useSesion((s) => s.idUsuario)
  const esVeterinario = useSesion((s) => s.rol) === 'Veterinario'

  const [inicioSemana, setInicioSemana] = useState(() =>
    startOfWeek(new Date(), { weekStartsOn: 1 }),
  )
  const [modalAbierto, setModalAbierto] = useState(false)
  const [citaEditada, setCitaEditada] = useState<Cita | null>(null)
  const [errorDuplicado, setErrorDuplicado] = useState<string | null>(null)
  const [filtroVeterinario, setFiltroVeterinario] = useState('')

  const citas = citasApi.useLista()
  const mascotas = mascotasApi.useLista()
  const clientes = useClientesTodos()
  const veterinarios = veterinariosApi.useLista()
  const usuarios = usuariosApi.useLista()
  const historiales = historialesApi.useLista()

  const crear = citasApi.useCrear()
  const actualizar = citasApi.useActualizar()

  const porMascota = useMemo(() => indexarPor(mascotas.data, 'idMascota'), [mascotas.data])
  const porCliente = useMemo(() => indexarPor(clientes.data, 'idCliente'), [clientes.data])
  const porUsuario = useMemo(() => indexarPor(usuarios.data, 'idUsuario'), [usuarios.data])
  const historialPorCita = useMemo(
    () => indexarPor(historiales.data, 'idCita'),
    [historiales.data],
  )

  const veterinariosEmpresa = useMemo(
    () => filtrarPorEmpresa(veterinarios.data, idEmpresa),
    [veterinarios.data, idEmpresa],
  )

  // Un Veterinario solo agenda a su propio nombre (el backend lo impone igual).
  const veterinarioPropio = useMemo(
    () => veterinariosEmpresa.find((v) => v.idUsuario === idUsuarioSesion),
    [veterinariosEmpresa, idUsuarioSesion],
  )
  const veterinariosParaAgendar =
    esVeterinario && veterinarioPropio ? [veterinarioPropio] : veterinariosEmpresa

  /**
   * Nombre visible de un veterinario. El backend ya lo envía con cada
   * veterinario (el rol Veterinario no puede consultar Usuarios), así que
   * nunca se muestra el identificador interno.
   */
  const etiquetaVeterinario = (v: (typeof veterinariosEmpresa)[number]) => {
    const nombre = v.nombres ?? porUsuario.get(v.idUsuario)?.nombres ?? v.codigoVeterinario ?? 'Veterinario'
    return v.especialidad ? `${nombre} · ${v.especialidad}` : nombre
  }

  // El Veterinario ve por defecto su propia agenda (puede cambiar el filtro).
  useEffect(() => {
    if (esVeterinario && veterinarioPropio && filtroVeterinario === '') {
      setFiltroVeterinario(veterinarioPropio.idVeterinario)
    }
    // Solo al cargar sus datos por primera vez.
    // eslint-disable-next-line react-hooks/exhaustive-deps
  }, [esVeterinario, veterinarioPropio?.idVeterinario])

  const nombreVeterinario = (idVeterinario: string) => {
    const vet = veterinariosEmpresa.find((v) => v.idVeterinario === idVeterinario)
    if (!vet) return '—'
    return etiquetaVeterinario(vet)
  }

  const dias = useMemo(
    () => Array.from({ length: 7 }, (_, i) => addDays(inicioSemana, i)),
    [inicioSemana],
  )

  const citasSemana = useMemo(() => {
    const propias = filtrarPorEmpresa(citas.data, idEmpresa)
    const filtradas = filtroVeterinario
      ? propias.filter((c) => c.idVeterinario === filtroVeterinario)
      : propias

    return dias.map((dia) => ({
      dia,
      citas: filtradas
        .filter((c) => {
          try {
            return isSameDay(parseISO(c.fechaHora), dia)
          } catch {
            return false
          }
        })
        .sort((a, b) => a.fechaHora.localeCompare(b.fechaHora)),
    }))
  }, [citas.data, idEmpresa, dias, filtroVeterinario])

  function cambiarEstado(cita: Cita, estado: EstadoCita) {
    actualizar.mutate({ id: cita.idCita, datos: { ...cita, estado } })
  }

  if (
    citas.isLoading ||
    mascotas.isLoading ||
    clientes.isLoading ||
    veterinarios.isLoading ||
    usuarios.isLoading ||
    historiales.isLoading
  ) {
    return <Cargando />
  }

  const mascotasEmpresa = filtrarPorEmpresa(mascotas.data, idEmpresa)

  return (
    <>
      <CabeceraPagina
        titulo="Agenda de citas"
        descripcion="Programación semanal por veterinario"
        acciones={
          <Boton
            onClick={() => {
              setCitaEditada(null)
              crear.reset()
              setErrorDuplicado(null)
              setModalAbierto(true)
            }}
          >
            <Plus className="h-4 w-4" />
            Nueva cita
          </Boton>
        }
      />

      {citas.isError && (
        <div className="mb-4">
          <MensajeError error={citas.error} />
        </div>
      )}

      <div className="mb-4 flex flex-wrap items-center gap-3 rounded-xl border border-slate-200 bg-white px-4 py-3">
        <div className="flex items-center gap-1">
          <button
            onClick={() => setInicioSemana(addDays(inicioSemana, -7))}
            className="rounded-lg p-1.5 text-slate-500 hover:bg-slate-100"
            aria-label="Semana anterior"
          >
            <ChevronLeft className="h-4 w-4" />
          </button>
          <button
            onClick={() => setInicioSemana(startOfWeek(new Date(), { weekStartsOn: 1 }))}
            className="rounded-lg px-2.5 py-1.5 text-sm font-medium text-slate-700 hover:bg-slate-100"
          >
            Hoy
          </button>
          <button
            onClick={() => setInicioSemana(addDays(inicioSemana, 7))}
            className="rounded-lg p-1.5 text-slate-500 hover:bg-slate-100"
            aria-label="Semana siguiente"
          >
            <ChevronRight className="h-4 w-4" />
          </button>
        </div>

        <span className="flex items-center gap-2 text-sm font-medium text-slate-700">
          <CalendarDays className="h-4 w-4 text-slate-400" />
          {format(inicioSemana, "d 'de' MMMM", { locale: es })} –{' '}
          {format(addDays(inicioSemana, 6), "d 'de' MMMM yyyy", { locale: es })}
        </span>

        <div className="ml-auto w-56">
          <Select
            value={filtroVeterinario}
            onChange={(e) => setFiltroVeterinario(e.target.value)}
            aria-label="Filtrar por veterinario"
          >
            <option value="">Todos los veterinarios</option>
            {veterinariosEmpresa.map((v) => (
              <option key={v.idVeterinario} value={v.idVeterinario}>
                {etiquetaVeterinario(v)}
              </option>
            ))}
          </Select>
        </div>
      </div>

      <div className="grid grid-cols-1 gap-3 md:grid-cols-2 xl:grid-cols-4">
        {citasSemana.map(({ dia, citas: delDia }) => {
          const esHoy = isSameDay(dia, startOfDay(new Date()))
          return (
            <div
              key={dia.toISOString()}
              className={cn(
                'rounded-xl border bg-white',
                esHoy ? 'border-brand-400 ring-1 ring-brand-200' : 'border-slate-200',
              )}
            >
              <div
                className={cn(
                  'flex items-baseline justify-between rounded-t-xl border-b px-3.5 py-2',
                  esHoy ? 'border-brand-200 bg-brand-50' : 'border-slate-200 bg-slate-50',
                )}
              >
                <span
                  className={cn(
                    'text-sm font-semibold capitalize',
                    esHoy ? 'text-brand-800' : 'text-slate-700',
                  )}
                >
                  {format(dia, 'EEEE d', { locale: es })}
                </span>
                <span className="text-xs text-slate-500">{delDia.length}</span>
              </div>

              <div className="space-y-2 p-2.5">
                {delDia.length === 0 && (
                  <p className="py-4 text-center text-xs text-slate-400">Sin citas</p>
                )}

                {delDia.map((cita) => {
                  const mascota = porMascota.get(cita.idMascota)
                  const cliente = mascota ? porCliente.get(mascota.idCliente) : undefined
                  const tieneHistorial = historialPorCita.has(cita.idCita)

                  return (
                    <article
                      key={cita.idCita}
                      className="rounded-lg border border-slate-200 p-2.5 transition-colors hover:border-brand-300"
                    >
                      <div className="flex items-center justify-between gap-2">
                        <span className="text-sm font-semibold text-slate-900">
                          {format(parseISO(cita.fechaHora), 'HH:mm')}
                        </span>
                        <Badge tono={TONO_ESTADO[cita.estado] ?? 'neutro'}>{cita.estado}</Badge>
                      </div>

                      <p className="mt-1 truncate text-sm text-slate-800">
                        {mascota?.nombre ?? 'Mascota desconocida'}
                      </p>
                      <p className="truncate text-xs text-slate-500">{cliente?.nombres ?? '—'}</p>
                      <p className="truncate text-xs text-slate-400">
                        {nombreVeterinario(cita.idVeterinario)}
                      </p>

                      <div className="mt-2 flex flex-wrap gap-1.5">
                        <button
                          onClick={() => navigate(`/app/historiales?cita=${cita.idCita}`)}
                          className="inline-flex items-center gap-1 rounded-md bg-brand-50 px-2 py-1 text-xs font-medium text-brand-700 hover:bg-brand-100"
                        >
                          <Stethoscope className="h-3 w-3" />
                          {tieneHistorial ? 'Ver consulta' : 'Atender'}
                        </button>

                        {cita.estado === 'Pendiente' && (
                          <>
                            <button
                              onClick={() => cambiarEstado(cita, 'Atendida')}
                              className="rounded-md px-2 py-1 text-xs text-emerald-700 hover:bg-emerald-50"
                            >
                              Marcar atendida
                            </button>
                            <button
                              onClick={() => cambiarEstado(cita, 'Cancelada')}
                              className="rounded-md px-2 py-1 text-xs text-red-600 hover:bg-red-50"
                            >
                              Cancelar
                            </button>
                          </>
                        )}

                        <button
                          onClick={() => {
                            setCitaEditada(cita)
                            actualizar.reset()
                            setModalAbierto(true)
                          }}
                          className="rounded-md px-2 py-1 text-xs text-slate-600 hover:bg-slate-100"
                        >
                          Editar
                        </button>
                      </div>
                    </article>
                  )
                })}
              </div>
            </div>
          )
        })}
      </div>

      {citasSemana.every((d) => d.citas.length === 0) && (
        <div className="mt-4 rounded-xl border border-slate-200 bg-white">
          <SinDatos mensaje="No hay citas programadas en esta semana" />
        </div>
      )}

      <Modal
        abierto={modalAbierto}
        titulo={citaEditada ? 'Editar cita' : 'Nueva cita'}
        onCerrar={() => setModalAbierto(false)}
        ancho="max-w-2xl"
      >
        {errorDuplicado && <MensajeError error={new Error(errorDuplicado)} />}
        <FormularioCrud<Cita>
          edicion={Boolean(citaEditada)}
          valoresIniciales={
            citaEditada ?? {
              estado: 'Pendiente',
              idVeterinario: esVeterinario ? veterinarioPropio?.idVeterinario : undefined,
            }
          }
          enviando={crear.isPending || actualizar.isPending}
          error={crear.error ?? actualizar.error}
          onCancelar={() => setModalAbierto(false)}
          onEnviar={(datos) => {
            const idVeterinario = datos.idVeterinario
            const fechaHora = datos.fechaHora as string | undefined
            const claveNueva = claveDiaHora(fechaHora)

            // No hay cita duplicada si faltan datos obligatorios (el formulario
            // ya los valida) o no se puede normalizar la fecha/hora.
            if (!idVeterinario || !claveNueva) return

            const citasEmpresa = (citas.data ?? []).filter(
              (c) => c.idEmpresa === idEmpresa,
            )

            const duplicada = citasEmpresa.find((c) => {
              // Al editar se ignora la propia cita que se está modificando.
              if (citaEditada && c.idCita === citaEditada.idCita) return false
              if (c.idVeterinario !== idVeterinario) return false
              if (c.estado === 'Cancelada') return false
              return chocan(c.fechaHora, fechaHora)
            })

            if (duplicada) {
              setErrorDuplicado(
                `El veterinario ya tiene una cita en ese horario (cada cita ocupa ${DURACION_CITA_MINUTOS} minutos). Elija otra hora.`,
              )
              return
            }
            setErrorDuplicado(null)

            if (citaEditada) {
              actualizar.mutate(
                { id: citaEditada.idCita, datos: { ...citaEditada, ...datos } },
                { onSuccess: () => setModalAbierto(false) },
              )
            } else {
              crear.mutate(
                // Toda cita nueva nace "Pendiente"; el estado se cambia al editarla.
                { ...datos, estado: 'Pendiente', idEmpresa: idEmpresa ?? undefined } as Partial<Cita>,
                { onSuccess: () => setModalAbierto(false) },
              )
            }
          }}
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
              nombre: 'idVeterinario',
              etiqueta: 'Veterinario',
              tipo: 'select',
              requerido: true,
              opciones: veterinariosParaAgendar.map((v) => ({
                valor: v.idVeterinario,
                etiqueta: etiquetaVeterinario(v),
              })),
            },
            {
              nombre: 'fechaHora',
              etiqueta: 'Fecha y hora',
              tipo: 'fechaHora',
              requerido: true,
              minFecha: 'hoy',
            },
            // El estado solo se elige al editar: al crear siempre es "Pendiente".
            ...(citaEditada
              ? [
                  {
                    nombre: 'estado' as const,
                    etiqueta: 'Estado',
                    tipo: 'select' as const,
                    requerido: true,
                    opciones: ESTADOS_CITA.map((e) => ({ valor: e, etiqueta: e })),
                  },
                ]
              : []),
          ]}
        />
      </Modal>
    </>
  )
}
