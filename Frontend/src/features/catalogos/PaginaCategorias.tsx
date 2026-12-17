import { useMemo } from 'react'
import type { ColumnDef } from '@tanstack/react-table'
import { PaginaCrud } from '@/shared/components/crud/PaginaCrud'
import { categoriasApi } from '@/shared/api/recursos'
import type { Categoria } from '@/shared/types/api'

/**
 * Categorías de productos: propias de cada veterinaria.
 * Las gestionan el Administrador Local y el Farmacéutico; el Veterinario
 * solo las usa para filtrar medicamentos al recetar.
 */
export function PaginaCategorias() {
  const columnas = useMemo<ColumnDef<Categoria, unknown>[]>(
    () => [
      { accessorKey: 'idCategoria', header: 'ID', size: 60 },
      { accessorKey: 'nombre', header: 'Nombre' },
    ],
    [],
  )

  return (
    <PaginaCrud<Categoria>
      titulo="Categorías de productos"
      descripcion="Agrupan los medicamentos e insumos de esta veterinaria (Analgésicos, Antibióticos…)"
      singular="categoría"
      api={categoriasApi}
      campoId="idCategoria"
      multiEmpresa
      modulo="CATEGORIAS"
      columnas={columnas}
      campos={[
        {
          nombre: 'nombre',
          etiqueta: 'Nombre',
          tipo: 'texto',
          requerido: true,
          maxLength: 100,
          formato: 'nombre',
        },
      ]}
    />
  )
}
