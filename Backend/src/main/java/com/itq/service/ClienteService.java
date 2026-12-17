package com.itq.service;


import com.itq.validation.CampoValidator;
import com.itq.dao.ClienteDAO;
import com.itq.dto.PaginaResponse;
import com.itq.model.Cliente;
import com.itq.validation.EcuadorValidator;

import java.sql.SQLException;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import java.util.regex.Pattern;

public class ClienteService {

    private final ClienteDAO dao =
            new ClienteDAO();

    private static final Pattern PATRON_CORREO =
            Pattern.compile(
                    "^[A-Za-z0-9+_.-]+@[A-Za-z0-9.-]+$"
            );

    // =========================================================
    // LISTADO COMPLETO
    // =========================================================

    public List<Cliente> listar(
            UUID idEmpresa,
            boolean superUsuario
    ) throws SQLException {

        if (superUsuario) {

            return dao.listar();
        }

        validarEmpresaSesion(
                idEmpresa
        );

        return dao.listarPorEmpresa(
                idEmpresa
        );
    }

    // =========================================================
    // LISTADO PAGINADO
    // =========================================================

    /**
     * Búsqueda por nombre, cédula/RUC, correo o teléfono (sin distinguir
     * mayúsculas). Si el texto está vacío se comporta como el listado normal.
     */
    public PaginaResponse<Cliente> listarPaginado(
            UUID idEmpresa,
            boolean superUsuario,
            int pagina,
            int tamanio,
            String buscar
    ) throws SQLException {

        if (buscar == null || buscar.isBlank()) {
            return listarPaginado(idEmpresa, superUsuario, pagina, tamanio);
        }

        validarPaginacion(pagina, tamanio);

        String texto = buscar.trim();

        if (texto.length() > 100) {
            throw new IllegalArgumentException("El texto de búsqueda es demasiado largo");
        }

        UUID empresa = null;

        if (!superUsuario) {
            validarEmpresaSesion(idEmpresa);
            empresa = idEmpresa;
        }

        return new PaginaResponse<>(
                dao.buscarPaginado(empresa, texto, tamanio, pagina * tamanio),
                dao.contarBusqueda(empresa, texto),
                pagina,
                tamanio
        );
    }

    public PaginaResponse<Cliente> listarPaginado(
            UUID idEmpresa,
            boolean superUsuario,
            int pagina,
            int tamanio
    ) throws SQLException {

        validarPaginacion(
                pagina,
                tamanio
        );

        int offset =
                pagina * tamanio;

        List<Cliente> contenido;

        long totalRegistros;

        if (superUsuario) {

            contenido =
                    dao.listarPaginado(
                            tamanio,
                            offset
                    );

            totalRegistros =
                    dao.contar();

        } else {

            validarEmpresaSesion(
                    idEmpresa
            );

            contenido =
                    dao.listarPorEmpresaPaginado(
                            idEmpresa,
                            tamanio,
                            offset
                    );

            totalRegistros =
                    dao.contarPorEmpresa(
                            idEmpresa
                    );
        }

        return new PaginaResponse<>(
                contenido,
                totalRegistros,
                pagina,
                tamanio
        );
    }

    // =========================================================
    // BUSCAR POR ID
    // =========================================================

    public Optional<Cliente> buscarPorId(
            UUID idCliente,
            UUID idEmpresa,
            boolean superUsuario
    ) throws SQLException {

        if (idCliente == null) {

            throw new IllegalArgumentException(
                    "El cliente es obligatorio"
            );
        }

        if (superUsuario) {

            return dao.buscarPorId(
                    idCliente
            );
        }

        validarEmpresaSesion(
                idEmpresa
        );

        return dao.buscarPorIdYEmpresa(
                idCliente,
                idEmpresa
        );
    }

    // =========================================================
    // CREAR
    // =========================================================

    public Cliente crear(
            Cliente obj,
            UUID idEmpresa,
            boolean superUsuario
    ) throws SQLException {

        if (obj == null) {

            throw new IllegalArgumentException(
                    "Los datos del cliente son obligatorios"
            );
        }

        if (!superUsuario) {

            validarEmpresaSesion(
                    idEmpresa
            );

            obj.setIdEmpresa(
                    idEmpresa
            );
        }

        validar(obj);

        verificarRucEnSri(obj, null);

        return dao.insertar(
                obj
        );
    }

    // =========================================================
    // ACTUALIZAR
    // =========================================================

    public boolean actualizar(
            Cliente obj,
            UUID idEmpresa,
            boolean superUsuario
    ) throws SQLException {

        if (obj == null) {

            throw new IllegalArgumentException(
                    "Los datos del cliente son obligatorios"
            );
        }

        if (obj.getIdCliente() == null) {

            throw new IllegalArgumentException(
                    "El cliente es obligatorio"
            );
        }

        if (superUsuario) {

            validar(obj);

            return dao.actualizar(
                    obj
            );
        }

        validarEmpresaSesion(
                idEmpresa
        );

        obj.setIdEmpresa(
                idEmpresa
        );

        validar(obj);

        verificarRucEnSri(
                obj,
                dao.buscarPorId(obj.getIdCliente())
                        .map(Cliente::getIdentificacion)
                        .orElse(null)
        );

        return dao.actualizarPorEmpresa(
                obj,
                idEmpresa
        );
    }

    // =========================================================
    // ELIMINAR
    // =========================================================

    public boolean eliminar(
            UUID idCliente,
            UUID idEmpresa,
            boolean superUsuario
    ) throws SQLException {

        if (idCliente == null) {

            throw new IllegalArgumentException(
                    "El cliente es obligatorio"
            );
        }

        if (superUsuario) {

            return dao.eliminar(
                    idCliente
            );
        }

        validarEmpresaSesion(
                idEmpresa
        );

        return dao.eliminarPorEmpresa(
                idCliente,
                idEmpresa
        );
    }

    // =========================================================
    // VALIDACIÓN CLIENTE
    // =========================================================

    private void validar(
            Cliente obj
    ) {

        if (obj == null) {

            throw new IllegalArgumentException(
                    "Los datos del cliente son obligatorios"
            );
        }

        if (obj.getIdEmpresa() == null) {

            throw new IllegalArgumentException(
                    "La empresa es obligatoria"
            );
        }

        // -----------------------------------------------------
        // TIPO DOCUMENTO
        // -----------------------------------------------------

        if (vacio(
                obj.getTipoDocumento()
        )) {

            throw new IllegalArgumentException(
                    "El tipo de documento es obligatorio"
            );
        }

        String tipoDocumento =
                obj.getTipoDocumento()
                        .trim()
                        .toUpperCase();

        if (!tipoDocumento.equals("CEDULA") &&
                !tipoDocumento.equals("RUC")) {

            throw new IllegalArgumentException(
                    "El tipo de documento debe ser CEDULA o RUC"
            );
        }

        obj.setTipoDocumento(
                tipoDocumento
        );

        // -----------------------------------------------------
        // IDENTIFICACIÓN
        // -----------------------------------------------------

        if (vacio(
                obj.getIdentificacion()
        )) {

            throw new IllegalArgumentException(
                    "La identificación es obligatoria"
            );
        }

        // Se rechazan letras o símbolos (antes se borraban en silencio).
        String identificacion =
                CampoValidator.soloDigitos(
                        obj.getIdentificacion(),
                        "La identificación"
                );

        if (identificacion == null) {

            throw new IllegalArgumentException(
                    "La identificación es inválida"
            );
        }

        if (tipoDocumento.equals("CEDULA")) {

            if (identificacion.length() != 10) {

                throw new IllegalArgumentException(
                        "La cédula debe contener 10 dígitos"
                );
            }

            if (!EcuadorValidator.cedulaValida(
                    identificacion
            )) {

                throw new IllegalArgumentException(
                        "La cédula ecuatoriana no es válida"
                );
            }
        }

        if (tipoDocumento.equals("RUC")) {

            if (identificacion.length() != 13) {

                throw new IllegalArgumentException(
                        "El RUC debe contener 13 dígitos"
                );
            }

            if (!EcuadorValidator.rucValido(
                    identificacion
            )) {

                throw new IllegalArgumentException(
                        "El RUC ecuatoriano no es válido"
                );
            }
        }

        obj.setIdentificacion(
                identificacion
        );

        // -----------------------------------------------------
        // NOMBRES / RAZÓN SOCIAL
        // -----------------------------------------------------

        if (vacio(
                obj.getNombres()
        )) {

            throw new IllegalArgumentException(
                    "Los nombres o razón social son obligatorios"
            );
        }

        // Con cédula: nombres de persona (solo letras).
        // Con RUC: razón social (letras y números, al menos una letra).
        obj.setNombres(
                tipoDocumento.equals("RUC")
                        ? CampoValidator.razonSocial(obj.getNombres())
                        : CampoValidator.nombresPersona(obj.getNombres())
        );

        // -----------------------------------------------------
        // DIRECCIÓN
        // -----------------------------------------------------

        // Opcional, pero si se ingresa no puede ser solo números.
        obj.setDireccion(
                CampoValidator.direccionOpcional(
                        obj.getDireccion()
                )
        );

        // -----------------------------------------------------
        // CORREO
        // -----------------------------------------------------

        // Opcional: solo @gmail.com, @hotmail.com u @outlook.com.
        obj.setCorreo(
                CampoValidator.correoOpcional(
                        obj.getCorreo()
                )
        );

        // -----------------------------------------------------
        // TELÉFONO
        // -----------------------------------------------------

        // Opcional: 10 dígitos empezando por 0, sin letras ni símbolos.
        obj.setTelefono(
                CampoValidator.telefonoOpcional(
                        obj.getTelefono()
                )
        );
    }

    // =========================================================
    // PAGINACIÓN
    // =========================================================

    private void validarPaginacion(
            int pagina,
            int tamanio
    ) {

        if (pagina < 0) {

            throw new IllegalArgumentException(
                    "La página no puede ser negativa"
            );
        }

        if (tamanio <= 0) {

            throw new IllegalArgumentException(
                    "El tamaño de página debe ser mayor que cero"
            );
        }

        if (tamanio > 100) {

            throw new IllegalArgumentException(
                    "El tamaño máximo de página es 100"
            );
        }
    }

    // =========================================================
    // EMPRESA JWT
    // =========================================================

    private void validarEmpresaSesion(
            UUID idEmpresa
    ) {

        if (idEmpresa == null) {

            throw new SecurityException(
                    "El usuario no tiene una empresa asignada"
            );
        }
    }

    // =========================================================
    // UTILIDAD
    // =========================================================

    private boolean vacio(
            String valor
    ) {

        return valor == null ||
                valor.trim().isEmpty();
    }

    // =========================================================
    // RUC: EXISTENCIA EN EL SRI
    // =========================================================

    private final RucSriService rucSriService =
            new RucSriService();

    /**
     * Si el cliente se identifica con RUC, se comprueba en el SRI que exista
     * (igual que al registrar una veterinaria). Solo al crear o cuando el
     * RUC cambia, para no consultar al SRI en cada edición.
     */
    private void verificarRucEnSri(
            Cliente obj,
            String identificacionAnterior
    ) {

        if (obj.getTipoDocumento() == null
                || !"RUC".equalsIgnoreCase(obj.getTipoDocumento().trim())) {
            return;
        }

        if (obj.getIdentificacion().equals(identificacionAnterior)) {
            return;
        }

        boolean existe;

        try {
            existe = rucSriService.existeEnSri(obj.getIdentificacion());
        } catch (IllegalStateException e) {
            throw new IllegalArgumentException(
                    "No fue posible verificar el RUC en el SRI en este momento. Intente nuevamente"
            );
        }

        if (!existe) {
            throw new IllegalArgumentException(
                    "El RUC no consta registrado en el SRI"
            );
        }
    }
}