package com.itq.dto;

import com.itq.model.FacturaDetalle;

import java.util.List;
import java.util.UUID;

public class FacturaEmitirRequest {

    private UUID idCliente;
    private List<FacturaDetalle> detalles;

    /**
     * Opcional: receta ya despachada en farmacia que se está cobrando.
     * Sus medicamentos (hasta la cantidad entregada) NO vuelven a
     * descontar stock, porque ya salieron con el despacho.
     */
    private UUID idReceta;

    public UUID getIdReceta() {
        return idReceta;
    }

    public void setIdReceta(UUID idReceta) {
        this.idReceta = idReceta;
    }

    public FacturaEmitirRequest() {
    }

    public UUID getIdCliente() {
        return idCliente;
    }

    public void setIdCliente(UUID idCliente) {
        this.idCliente = idCliente;
    }

    public List<FacturaDetalle> getDetalles() {
        return detalles;
    }

    public void setDetalles(List<FacturaDetalle> detalles) {
        this.detalles = detalles;
    }
}