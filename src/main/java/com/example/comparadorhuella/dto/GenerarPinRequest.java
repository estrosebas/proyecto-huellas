package com.example.comparadorhuella.dto;

/**
 * DTO para generar PIN para un usuario específico
 * Contiene el DNI del usuario para el cual se generará el PIN
 */
public class GenerarPinRequest {
    private String nroDocument;
    
    public GenerarPinRequest() {}
    
    public GenerarPinRequest(String nroDocument) {
        this.nroDocument = nroDocument;
    }
    
    public String getNroDocument() {
        return nroDocument;
    }
    
    public void setNroDocument(String nroDocument) {
        this.nroDocument = nroDocument;
    }
}
