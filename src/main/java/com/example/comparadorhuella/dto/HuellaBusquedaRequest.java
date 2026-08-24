package com.example.comparadorhuella.dto;

public class HuellaBusquedaRequest {
    private String fingerprint; // Base64 de la huella a buscar
    
    public HuellaBusquedaRequest() {}
    
    public HuellaBusquedaRequest(String fingerprint) {
        this.fingerprint = fingerprint;
    }
    
    public String getFingerprint() {
        return fingerprint;
    }
    
    public void setFingerprint(String fingerprint) {
        this.fingerprint = fingerprint;
    }
}
