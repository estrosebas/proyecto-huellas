package com.example.comparadorhuella.dto;

public class ActualizarHuellaRequest {
    private Long userId;
    private String newFingerprint;
    
    public ActualizarHuellaRequest() {}
    
    public ActualizarHuellaRequest(Long userId, String newFingerprint) {
        this.userId = userId;
        this.newFingerprint = newFingerprint;
    }
    
    public Long getUserId() {
        return userId;
    }
    
    public void setUserId(Long userId) {
        this.userId = userId;
    }
    
    public String getNewFingerprint() {
        return newFingerprint;
    }
    
    public void setNewFingerprint(String newFingerprint) {
        this.newFingerprint = newFingerprint;
    }
}
