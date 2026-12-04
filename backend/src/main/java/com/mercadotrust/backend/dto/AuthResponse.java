package com.mercadotrust.backend.dto;

import java.time.OffsetDateTime;

public class AuthResponse {

    private String token;
    private String tipo = "Bearer";
    private Integer id;
    private String correo;
    private String nombresCompletos;
    private String rol;
    private String telefono;
    private String direccionEnvio;
    private Boolean aceptaPoliticaDatos;
    private String estado;
    private OffsetDateTime fechaRegistro;

    public AuthResponse() {}

    public AuthResponse(String token, Integer id, String correo, String nombresCompletos, String rol) {
        this.token = token;
        this.id = id;
        this.correo = correo;
        this.nombresCompletos = nombresCompletos;
        this.rol = rol;
    }

    public AuthResponse(
            String token,
            Integer id,
            String correo,
            String nombresCompletos,
            String rol,
            String telefono,
            String direccionEnvio,
            Boolean aceptaPoliticaDatos,
            String estado,
            OffsetDateTime fechaRegistro
    ) {
        this.token = token;
        this.id = id;
        this.correo = correo;
        this.nombresCompletos = nombresCompletos;
        this.rol = rol;
        this.telefono = telefono;
        this.direccionEnvio = direccionEnvio;
        this.aceptaPoliticaDatos = aceptaPoliticaDatos;
        this.estado = estado;
        this.fechaRegistro = fechaRegistro;
    }

    public String getToken() {
        return token;
    }

    public void setToken(String token) {
        this.token = token;
    }

    public String getTipo() {
        return tipo;
    }

    public void setTipo(String tipo) {
        this.tipo = tipo;
    }

    public Integer getId() {
        return id;
    }

    public void setId(Integer id) {
        this.id = id;
    }

    public String getCorreo() {
        return correo;
    }

    public void setCorreo(String correo) {
        this.correo = correo;
    }

    public String getNombresCompletos() {
        return nombresCompletos;
    }

    public void setNombresCompletos(String nombresCompletos) {
        this.nombresCompletos = nombresCompletos;
    }

    public String getRol() {
        return rol;
    }

    public void setRol(String rol) {
        this.rol = rol;
    }

    public String getTelefono() {
        return telefono;
    }

    public void setTelefono(String telefono) {
        this.telefono = telefono;
    }

    public String getDireccionEnvio() {
        return direccionEnvio;
    }

    public void setDireccionEnvio(String direccionEnvio) {
        this.direccionEnvio = direccionEnvio;
    }

    public Boolean getAceptaPoliticaDatos() {
        return aceptaPoliticaDatos;
    }

    public void setAceptaPoliticaDatos(Boolean aceptaPoliticaDatos) {
        this.aceptaPoliticaDatos = aceptaPoliticaDatos;
    }

    public String getEstado() {
        return estado;
    }

    public void setEstado(String estado) {
        this.estado = estado;
    }

    public OffsetDateTime getFechaRegistro() {
        return fechaRegistro;
    }

    public void setFechaRegistro(OffsetDateTime fechaRegistro) {
        this.fechaRegistro = fechaRegistro;
    }
}
