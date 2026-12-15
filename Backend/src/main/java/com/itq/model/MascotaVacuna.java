package com.itq.model;

import java.time.LocalDate;
import java.util.UUID;

public class MascotaVacuna {
    private UUID idMascotaVacuna;
    private UUID idEmpresa;
    private UUID idMascota;
    private Integer idVacuna;
    private LocalDate fechaAplicacion;
    /** Número de lote del frasco aplicado (opcional). */
    private String lote;
    /** La calcula el sistema: fecha de aplicación + intervalo de la vacuna. */
    private LocalDate fechaProximaDosis;
    /** Veterinario que aplicó la vacuna (opcional). */
    private UUID idVeterinario;
    private String observaciones;

    public MascotaVacuna() {}

    public UUID getIdMascotaVacuna() { return idMascotaVacuna; }
    public void setIdMascotaVacuna(UUID idMascotaVacuna) { this.idMascotaVacuna = idMascotaVacuna; }
    public UUID getIdEmpresa() { return idEmpresa; }
    public void setIdEmpresa(UUID idEmpresa) { this.idEmpresa = idEmpresa; }
    public UUID getIdMascota() { return idMascota; }
    public void setIdMascota(UUID idMascota) { this.idMascota = idMascota; }
    public Integer getIdVacuna() { return idVacuna; }
    public void setIdVacuna(Integer idVacuna) { this.idVacuna = idVacuna; }
    public LocalDate getFechaAplicacion() { return fechaAplicacion; }
    public void setFechaAplicacion(LocalDate fechaAplicacion) { this.fechaAplicacion = fechaAplicacion; }
    public String getLote() { return lote; }
    public void setLote(String lote) { this.lote = lote; }
    public LocalDate getFechaProximaDosis() { return fechaProximaDosis; }
    public void setFechaProximaDosis(LocalDate fechaProximaDosis) { this.fechaProximaDosis = fechaProximaDosis; }
    public UUID getIdVeterinario() { return idVeterinario; }
    public void setIdVeterinario(UUID idVeterinario) { this.idVeterinario = idVeterinario; }
    public String getObservaciones() { return observaciones; }
    public void setObservaciones(String observaciones) { this.observaciones = observaciones; }
}
