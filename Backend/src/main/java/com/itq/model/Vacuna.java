package com.itq.model;

public class Vacuna {
    private Integer idVacuna;
    private String nombre;
    /** Cada cuántos meses se repite (refuerzo). null = dosis única / sin refuerzo. */
    private Integer intervaloMeses;

    public Vacuna() {}

    public Integer getIdVacuna() { return idVacuna; }
    public void setIdVacuna(Integer idVacuna) { this.idVacuna = idVacuna; }
    public String getNombre() { return nombre; }
    public void setNombre(String nombre) { this.nombre = nombre; }
    public Integer getIntervaloMeses() { return intervaloMeses; }
    public void setIntervaloMeses(Integer intervaloMeses) { this.intervaloMeses = intervaloMeses; }
}
