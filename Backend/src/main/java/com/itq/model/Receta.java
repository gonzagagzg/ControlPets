package com.itq.model;

import java.time.OffsetDateTime;
import java.util.UUID;

public class Receta {
    private UUID idReceta;
    private UUID idEmpresa;
    private UUID idHistorial;
    private String indicacionesGenerales;
    /** Pendiente | Despachada (la cambia solo el despacho en farmacia). */
    private String estado;
    private OffsetDateTime fechaDespacho;
    private UUID idUsuarioDespacho;
    /* Datos de solo lectura (JOIN) para mostrar en Farmacia. */
    private String mascota;
    private String propietario;
    private OffsetDateTime fechaConsulta;
    private String veterinario;

    public Receta() {}

    public UUID getIdReceta() { return idReceta; }
    public void setIdReceta(UUID idReceta) { this.idReceta = idReceta; }
    public UUID getIdEmpresa() { return idEmpresa; }
    public void setIdEmpresa(UUID idEmpresa) { this.idEmpresa = idEmpresa; }
    public UUID getIdHistorial() { return idHistorial; }
    public void setIdHistorial(UUID idHistorial) { this.idHistorial = idHistorial; }
    public String getEstado() { return estado; }
    public void setEstado(String estado) { this.estado = estado; }
    public OffsetDateTime getFechaDespacho() { return fechaDespacho; }
    public void setFechaDespacho(OffsetDateTime fechaDespacho) { this.fechaDespacho = fechaDespacho; }
    public UUID getIdUsuarioDespacho() { return idUsuarioDespacho; }
    public void setIdUsuarioDespacho(UUID idUsuarioDespacho) { this.idUsuarioDespacho = idUsuarioDespacho; }
    public String getMascota() { return mascota; }
    public void setMascota(String mascota) { this.mascota = mascota; }
    public String getPropietario() { return propietario; }
    public void setPropietario(String propietario) { this.propietario = propietario; }
    public OffsetDateTime getFechaConsulta() { return fechaConsulta; }
    public void setFechaConsulta(OffsetDateTime fechaConsulta) { this.fechaConsulta = fechaConsulta; }
    public String getVeterinario() { return veterinario; }
    public void setVeterinario(String veterinario) { this.veterinario = veterinario; }
    public String getIndicacionesGenerales() { return indicacionesGenerales; }
    public void setIndicacionesGenerales(String indicacionesGenerales) { this.indicacionesGenerales = indicacionesGenerales; }
}
