import { useMemo, useState } from 'react'
import type { ColumnDef } from '@tanstack/react-table'
import { PaginaCrud } from '@/shared/components/crud/PaginaCrud'
import { CabeceraPagina } from '@/shared/components/ui'
import { cn, indexarPor } from '@/shared/lib/utils'
import { especiesApi, razasApi, sriIvaApi, vacunasApi } from '@/shared/api/recursos'
import type { Especie, Raza, SriIva, Vacuna } from '@/shared/types/api'

/**
 * "Datos generales": tablas comunes a TODAS las veterinarias (especies,
 * razas, vacunas y tarifas de IVA). Solo el SuperUsuario las modifica; el
 * resto de roles las usa ya cargadas en sus formularios.
 *
 * Las categorías de producto son propias de cada veterinaria y están en
 * Comercial → Categorías de productos (PaginaCategorias).
 */

const PESTANIAS = ['Especies', 'Razas', 'Vacunas', 'IVA (SRI)'] as const
type Pestania = (typeof PESTANIAS)[number]

export function PaginaCatalogos() {
  const [activa, setActiva] = useState<Pestania>('Especies')

  return (
    <>
      <CabeceraPagina
        titulo="Datos generales"
        descripcion="Especies, razas, vacunas e IVA comunes a todas las veterinarias"
      />

      <div className="mb-4 flex flex-nowrap gap-1 overflow-x-auto pb-1 border-b border-slate-200 scrollbar-hide">
        {PESTANIAS.map((p) => (
          <button
            key={p}
            onClick={() => setActiva(p)}
            className={cn(
              '-mb-px border-b-2 shrink-0 px-3 py-2 text-xs sm:text-sm font-medium transition-colors whitespace-nowrap',
              activa === p
                ? 'border-brand-600 text-brand-700'
                : 'border-transparent text-slate-500 hover:text-slate-800',
            )}
          >
            {p}
          </button>
        ))}
      </div>

      {activa === 'Especies' && <TabEspecies />}
      {activa === 'Razas' && <TabRazas />}
      {activa === 'Vacunas' && <TabVacunas />}
      {activa === 'IVA (SRI)' && <TabIva />}
    </>
  )
}

function TabEspecies() {
  const columnas = useMemo<ColumnDef<Especie, unknown>[]>(
    () => [
      { accessorKey: 'idEspecie', header: 'ID', size: 60 },
      { accessorKey: 'nombre', header: 'Nombre' },
    ],
    [],
  )

  return (
    <PaginaCrud<Especie>
      titulo="Especies"
      singular="especie"
      genero="f"
      soloSuperUsuarioEdita
      api={especiesApi}
      campoId="idEspecie"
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
      ]}
    />
  )
}

function TabRazas() {
  const especies = especiesApi.useLista()
  const porEspecie = useMemo(() => indexarPor(especies.data, 'idEspecie'), [especies.data])

  const columnas = useMemo<ColumnDef<Raza, unknown>[]>(
    () => [
      { accessorKey: 'idRaza', header: 'ID', size: 60 },
      { accessorKey: 'nombre', header: 'Raza' },
      {
        id: 'especie',
        header: 'Especie',
        accessorFn: (r) => porEspecie.get(String(r.idEspecie))?.nombre ?? '—',
      },
    ],
    [porEspecie],
  )

  return (
    <PaginaCrud<Raza>
      titulo="Razas"
      singular="raza"
      soloSuperUsuarioEdita
      api={razasApi}
      campoId="idRaza"
      cargando={especies.isLoading}
      columnas={columnas}
      campos={[
        {
          nombre: 'idEspecie',
          etiqueta: 'Especie',
          tipo: 'select',
          requerido: true,
          opcionesNumericas: true,
          opciones: (especies.data ?? []).map((e) => ({
            valor: e.idEspecie,
            etiqueta: e.nombre,
          })),
        },
        {
          nombre: 'nombre',
          etiqueta: 'Nombre',
          tipo: 'texto',
          requerido: true,
          maxLength: 50,
          formato: 'nombre',
        },
      ]}
    />
  )
}

function TabVacunas() {
  const columnas = useMemo<ColumnDef<Vacuna, unknown>[]>(
    () => [
      { accessorKey: 'idVacuna', header: 'ID', size: 60 },
      { accessorKey: 'nombre', header: 'Nombre' },
      {
        id: 'intervalo',
        header: 'Refuerzo',
        accessorFn: (v) => (v.intervaloMeses ? `Cada ${v.intervaloMeses} meses` : 'Dosis única'),
      },
    ],
    [],
  )

  return (
    <PaginaCrud<Vacuna>
      titulo="Vacunas"
      singular="vacuna"
      soloSuperUsuarioEdita
      api={vacunasApi}
      campoId="idVacuna"
      columnas={columnas}
      campos={[
        { nombre: 'nombre', etiqueta: 'Nombre', tipo: 'texto', requerido: true, maxLength: 100 },
        {
          nombre: 'intervaloMeses',
          etiqueta: 'Refuerzo cada (meses)',
          tipo: 'numero',
          min: 1,
          max: 60,
          formato: 'digitos',
          ayuda: 'Con este dato el sistema calcula la próxima dosis. Vacío = dosis única.',
        },
      ]}
    />
  )
}

function TabIva() {
  const columnas = useMemo<ColumnDef<SriIva, unknown>[]>(
    () => [
      { accessorKey: 'idIva', header: 'ID', size: 60 },
      {
        id: 'porcentaje',
        header: 'Porcentaje',
        accessorFn: (r) => `${Number(r.porcentaje).toFixed(2)} %`,
      },
      { accessorKey: 'codigoSri', header: 'Código SRI' },
    ],
    [],
  )

  return (
    <PaginaCrud<SriIva>
      titulo="Tarifas de IVA"
      singular="tarifa"
      soloSuperUsuarioEdita
      descripcion="Códigos oficiales del SRI usados en la facturación"
      api={sriIvaApi}
      campoId="idIva"
      columnas={columnas}
      campos={[
        {
          nombre: 'porcentaje',
          etiqueta: 'Porcentaje',
          tipo: 'decimal',
          requerido: true,
          min: 0,
          max: 100,
          formato: 'decimal',
        },
        { nombre: 'codigoSri', etiqueta: 'Código SRI', tipo: 'texto', maxLength: 10, formato: 'digitos' },
      ]}
    />
  )
}
