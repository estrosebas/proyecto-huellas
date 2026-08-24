package com.example.comparadorhuella.dto;

/**
 * DTO para la request de búsqueda de usuario por DNI
 * Mantiene consistencia con HuellaBusquedaRequest
 */
public class DniBusquedaRequest {
    
    private String dni;
    
    public DniBusquedaRequest() {}
    
    public DniBusquedaRequest(String dni) {
        this.dni = dni;
    }
    
    public String getDni() {
        return dni;
    }
    
    public void setDni(String dni) {
        this.dni = dni;
    }
}
