package com.example.comparadorhuella.dto;

public class ValidacionPinRequest {
    private String nroDocument; // DNI del usuario
    private String pin; // PIN de 4 dígitos
    
    public ValidacionPinRequest() {}
    
    public ValidacionPinRequest(String nroDocument, String pin) {
        this.nroDocument = nroDocument;
        this.pin = pin;
    }
    
    public String getNroDocument() {
        return nroDocument;
    }
    
    public void setNroDocument(String nroDocument) {
        this.nroDocument = nroDocument;
    }
    
    public String getPin() {
        return pin;
    }
    
    public void setPin(String pin) {
        this.pin = pin;
    }
}
