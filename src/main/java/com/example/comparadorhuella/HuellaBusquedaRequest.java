package com.example.comparadorhuella;

public class HuellaBusquedaRequest {
    private String huella_base64;

    // Constructor
    public HuellaBusquedaRequest() {}

    // Getters y setters
    public String getHuella_base64() { 
        return huella_base64; 
    }
    
    public void setHuella_base64(String huella_base64) { 
        this.huella_base64 = huella_base64; 
    }
}
