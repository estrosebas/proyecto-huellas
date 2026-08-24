package com.example.comparadorhuella.dto;

/**
 * DTO para validación únicamente por PIN de 4 dígitos
 * Este endpoint permite validar un usuario SOLO con el PIN, sin requerir DNI
 */
public class ValidacionSoloPinRequest {
    private String pin;
    
    public ValidacionSoloPinRequest() {}
    
    public ValidacionSoloPinRequest(String pin) {
        this.pin = pin;
    }
    
    public String getPin() {
        return pin;
    }
    
    public void setPin(String pin) {
        this.pin = pin;
    }
}
