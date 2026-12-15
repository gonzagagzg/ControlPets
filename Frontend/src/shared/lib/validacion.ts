/**
 * Validaciones de formato reutilizables por todos los formularios.
 *
 * Adelantan al cliente el feedback que el backend ya aplica en servidor
 * (ver ClienteService, EmpresaService y UsuarioService) para que el usuario
 * no pueda escribir valores incongruentes: nombres con números, teléfonos con
 * letras o de más de 10 dígitos, correos mal formados, etc. El backend sigue
 * siendo la fuente de verdad; estos formatos son estrictamente iguales o más
 * restrictivos que sus validaciones.
 */

/* ------------------------------------------------------------- Patrones */

/** Letras (con acentos y ñ), espacios y separadores propios de un nombre. */
export const PATRON_NOMBRE = /^[A-Za-zÁÉÍÓÚÜÑáéíóúüñ'’.,\- ]+$/

/** Usuario de acceso: letras, números, punto, guion y guion bajo (sin espacios). */
export const PATRON_USUARIO = /^[A-Za-z0-9._-]+$/

/**
 * Razón social: letras (con acentos y ñ), números, espacios y los signos
 * habituales en nombres de empresas (& . , ' - ( )). Debe contener al menos
 * una letra: no se admiten razones sociales solo numéricas.
 */
export const PATRON_RAZON_SOCIAL = /^[A-Za-z0-9ÁÉÍÓÚÜÑáéíóúüñ&'’.,()\- ]+$/
export const MIN_LARGO_RAZON_SOCIAL = 3
export const MAX_LARGO_RAZON_SOCIAL = 150

/** Código interno (ej. VET-001): letras, números y guiones. */
export const PATRON_CODIGO = /^[A-Za-z0-9-]+$/

/** Solo dígitos. */
export const PATRON_DIGITOS = /^\d+$/

/** Correo electrónico (mismo patrón que `ClienteService.PATRON_CORREO`). */
export const PATRON_CORREO = /^[A-Za-z0-9+_.-]+@[A-Za-z0-9.-]+$/

/** Dominios admitidos al registrar veterinarias. */
export const PATRON_CORREO_VETERINARIA = /^[A-Za-z0-9+_.-]+@(gmail\.com|hotmail\.com|outlook\.com)$/

/** Ecuador: los teléfonos móviles tienen 10 dígitos; los fijos, 9. */
export const MAX_DIGITOS_TELEFONO = 10
export const MIN_DIGITOS_TELEFONO = 10

/** Ecuador: 10 dígitos empezando por 0 (igual que EmpresaValidator.telefono). */
export const PATRON_TELEFONO = /^0\d{9}$/

/** Mensaje de error del teléfono, o undefined si es válido (vacío = opcional). */
export function mensajeErrorTelefono(valor: string): string | undefined {
  if (!valor) return undefined
  return PATRON_TELEFONO.test(valor) ? undefined : 'El teléfono debe tener 10 dígitos y empezar por 0'
}

/* --------------------------------------------------------- Limpiadores */

/** Quita todo lo que no sea letra, espacio o separador de nombre. */
export function limpiarNombre(valor: string): string {
  return valor.replace(/[^A-Za-zÁÉÍÓÚÜÑáéíóúüñ'’.,\- ]/g, '')
}

/** Quita espacios y símbolos no válidos para un nombre de usuario. */
export function limpiarUsuario(valor: string): string {
  return valor.replace(/[^A-Za-z0-9._-]/g, '')
}

/** Quita los caracteres no válidos para una razón social y evita dobles espacios. */
export function limpiarRazonSocial(valor: string): string {
  return valor
    .replace(/[^A-Za-z0-9ÁÉÍÓÚÜÑáéíóúüñ&'’.,()\- ]/g, '')
    .replace(/^\s+/, '')
    .replace(/\s{2,}/g, ' ')
    .slice(0, MAX_LARGO_RAZON_SOCIAL)
}

/**
 * Devuelve el mensaje de error de una razón social, o `undefined` si es válida.
 * Mismas reglas que `EmpresaService.validarRazonSocial` en el backend.
 */
export function errorRazonSocial(valor: string): string | undefined {
  const limpio = valor.trim()
  if (!limpio) return 'La razón social es obligatoria'
  if (limpio.length < MIN_LARGO_RAZON_SOCIAL)
    return `La razón social debe tener al menos ${MIN_LARGO_RAZON_SOCIAL} caracteres`
  if (!PATRON_RAZON_SOCIAL.test(limpio))
    return 'Solo letras, números, espacios y los signos & . , \' - ( )'
  if (!/[A-Za-zÁÉÍÓÚÜÑáéíóúüñ]/.test(limpio))
    return 'La razón social debe contener letras, no solo números'
  return undefined
}

/**
 * Dirección: letras, números, espacios y # ° º / . , ' - ( ).
 * Debe incluir al menos 3 letras (nombre de calle o sector), no solo números.
 * Mismas reglas que `EmpresaValidator.direccion` en el backend.
 */
export const PATRON_DIRECCION = /^[A-Za-z0-9ÁÉÍÓÚÜÑáéíóúüñ#°º/'’.,()\- ]+$/
export const MIN_LARGO_DIRECCION = 5
export const MAX_LARGO_DIRECCION = 255

export function limpiarDireccion(valor: string): string {
  return valor
    .replace(/[^A-Za-z0-9ÁÉÍÓÚÜÑáéíóúüñ#°º/'’.,()\- ]/g, '')
    .replace(/^\s+/, '')
    .replace(/\s{2,}/g, ' ')
    .slice(0, MAX_LARGO_DIRECCION)
}

export function errorDireccion(valor: string): string | undefined {
  const limpio = valor.trim()
  if (!limpio) return 'La dirección es obligatoria'
  if (limpio.length < MIN_LARGO_DIRECCION)
    return `La dirección debe tener al menos ${MIN_LARGO_DIRECCION} caracteres`
  if (!PATRON_DIRECCION.test(limpio))
    return "Solo letras, números, espacios y los signos # ° / . , ' - ( )"
  const letras = limpio.match(/[A-Za-zÁÉÍÓÚÜÑáéíóúüñ]/g)?.length ?? 0
  if (letras < 3) return 'Incluye el nombre de la calle o sector, no solo números'
  return undefined
}

/** Usuario de acceso: 4 a 50 caracteres y al menos una letra. */
export const MIN_LARGO_USUARIO = 4

export function errorUsuario(valor: string): string | undefined {
  if (!valor) return undefined
  if (valor.length < MIN_LARGO_USUARIO)
    return `El usuario debe tener al menos ${MIN_LARGO_USUARIO} caracteres`
  if (!/[A-Za-z]/.test(valor)) return 'El usuario debe contener al menos una letra'
  return undefined
}

/** Quita todo lo que no sea letra, número o guion (códigos internos). */
export function limpiarCodigo(valor: string): string {
  return valor.replace(/[^A-Za-z0-9-]/g, '')
}

/** Deja únicamente dígitos. */
export function limpiarDigitos(valor: string): string {
  return valor.replace(/\D/g, '')
}

/** Deja solo dígitos y recorta a la longitud máxima de un teléfono. */
export function limpiarTelefono(valor: string): string {
  return limpiarDigitos(valor).slice(0, MAX_DIGITOS_TELEFONO)
}

/**
 * Normaliza un número decimal mientras se escribe: acepta coma o punto como
 * separador y deja como máximo 2 decimales (ej. "12,5" -> "12.5").
 */
export function limpiarDecimal(valor: string): string {
  const partes = valor
    .replace(/,/g, '.')
    .replace(/[^0-9.]/g, '')
    .split('.')
  const entero = partes[0] ?? ''
  if (partes.length === 1) return entero
  return `${entero || '0'}.${partes.slice(1).join('').slice(0, 2)}`
}

/* ----------------------------------------------------------- Formatos */

export type FormatoCampo =
  | 'nombre'
  | 'usuario'
  | 'codigo'
  | 'digitos'
  | 'telefono'
  | 'correo'
  | 'correoVeterinaria'
  | 'decimal'
  | 'cedula'
  | 'direccion'

export interface DefinicionFormato {
  /** Patrón que debe cumplir el valor al enviar. */
  patron: RegExp
  /** Mensaje mostrado cuando el valor no cumple el patrón. */
  mensaje: string
  /** `inputMode` sugerido para abrir el teclado adecuado en móvil. */
  inputMode?: 'text' | 'tel' | 'numeric' | 'decimal' | 'email'
  /** Longitud máxima de caracteres (se combina con `maxLength` del campo). */
  maxLength?: number
  /** Longitud mínima de caracteres. */
  minLength?: number
  /** Limpia el valor mientras se escribe (bloquea los caracteres prohibidos). */
  filtrar?: (valor: string) => string
}

export const FORMATOS: Record<FormatoCampo, DefinicionFormato> = {
  nombre: {
    patron: PATRON_NOMBRE,
    mensaje: 'Solo se permiten letras y espacios, sin números',
    filtrar: limpiarNombre,
  },
  usuario: {
    // Igual que el backend (EmpresaValidator.usuario): al menos una letra.
    patron: /^(?=.*[A-Za-z])[A-Za-z0-9._-]+$/,
    mensaje: 'Debe contener al menos una letra; solo letras, números, punto, guion o guion bajo',
    minLength: 4,
    maxLength: 50,
    filtrar: limpiarUsuario,
  },
  codigo: {
    patron: PATRON_CODIGO,
    mensaje: 'Solo se permiten letras, números y guiones',
    filtrar: limpiarCodigo,
  },
  digitos: {
    patron: PATRON_DIGITOS,
    mensaje: 'Solo se permiten números',
    inputMode: 'numeric',
    filtrar: limpiarDigitos,
  },
  telefono: {
    patron: PATRON_TELEFONO,
    mensaje: 'El teléfono debe tener 10 dígitos y empezar por 0',
    inputMode: 'tel',
    maxLength: MAX_DIGITOS_TELEFONO,
    minLength: MIN_DIGITOS_TELEFONO,
    filtrar: limpiarTelefono,
  },
  correo: {
    patron: PATRON_CORREO,
    mensaje: 'Ingresa un correo electrónico válido',
    inputMode: 'email',
  },
  correoVeterinaria: {
    patron: PATRON_CORREO_VETERINARIA,
    mensaje: 'Solo se permiten correos @gmail.com, @hotmail.com u @outlook.com',
    inputMode: 'email',
  },
  cedula: {
    patron: /^\d{10}$/,
    mensaje: 'La cédula debe tener 10 dígitos',
    inputMode: 'numeric',
    maxLength: 10,
    minLength: 10,
    filtrar: (valor: string) => limpiarDigitos(valor).slice(0, 10),
  },
  direccion: {
    patron: PATRON_DIRECCION,
    mensaje: "Solo letras, números, espacios y los signos # ° / . , ' - ( )",
    minLength: MIN_LARGO_DIRECCION,
    maxLength: MAX_LARGO_DIRECCION,
    filtrar: limpiarDireccion,
  },
  decimal: {
    patron: /^\d+(\.\d{0,2})?$/,
    mensaje: 'Ingresa un número válido (máximo 2 decimales)',
    inputMode: 'decimal',
    filtrar: limpiarDecimal,
  },
}
