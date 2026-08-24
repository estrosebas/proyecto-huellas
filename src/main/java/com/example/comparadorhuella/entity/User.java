package com.example.comparadorhuella.entity;

import java.time.LocalDateTime;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

@Entity
@Table(name = "family_and_friends")
public class User {
    
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;
    
    @Column(name = "name")
    private String name;
    
    @Column(name = "surname")
    private String surname;
    
    @Column(name = "email")
    private String email;
    
    @Column(name = "nro_document", length = 8)
    private String nroDocument;
    
    @Column(name = "phone_number", length = 9)
    private String phoneNumber;
    
    @Column(name = "password")
    private String password;
    
    @Column(name = "role")
    private String roleValue;
    
    @Column(name = "password_changed")
    private LocalDateTime passwordChanged;
    
    @Column(name = "password_reset_send_at")
    private LocalDateTime passwordResetSendAt;
    
    @Column(name = "generate_coupons")
    private Boolean generateCoupons;
    
    @Column(name = "allow_code_requests")
    private Boolean allowCodeRequests;
    
    @Column(name = "remember_token", length = 100)
    private String rememberToken;
    
    @Column(name = "created_at")
    private LocalDateTime createdAt;
    
    @Column(name = "updated_at")
    private LocalDateTime updatedAt;
    
    @Column(name = "deleted_at")
    private LocalDateTime deletedAt;
    
    @Column(name = "fingerprint", length = 50000)
    private String fingerprint;
    
    @Column(name = "validation_pin", length = 4)
    private String validationPin;
    
    // Enum para el role
    public enum Role {
        USER("1"),
        ADMIN("2");
        
        private final String value;
        
        Role(String value) {
            this.value = value;
        }
        
        public String getValue() {
            return value;
        }
        
        // Método para obtener el enum desde el valor de la BD
        public static Role fromValue(String value) {
            for (Role role : Role.values()) {
                if (role.getValue().equals(value)) {
                    return role;
                }
            }
            return USER; // Valor por defecto
        }
    }
    
    // Constructors
    public User() {}
    
    public User(String name, String surname, String email, String nroDocument, String fingerprint) {
        this.name = name;
        this.surname = surname;
        this.email = email;
        this.nroDocument = nroDocument;
        this.fingerprint = fingerprint;
        this.createdAt = LocalDateTime.now();
        this.updatedAt = LocalDateTime.now();
        // Generar PIN aleatorio de 4 dígitos
        this.validationPin = generateRandomPin();
    }
    
    // Getters y Setters
    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    
    public String getName() { return name; }
    public void setName(String name) { this.name = name; }
    
    public String getSurname() { return surname; }
    public void setSurname(String surname) { this.surname = surname; }
    
    public String getEmail() { return email; }
    public void setEmail(String email) { this.email = email; }
    
    public String getNroDocument() { return nroDocument; }
    public void setNroDocument(String nroDocument) { this.nroDocument = nroDocument; }
    
    public String getPhoneNumber() { return phoneNumber; }
    public void setPhoneNumber(String phoneNumber) { this.phoneNumber = phoneNumber; }
    
    public String getPassword() { return password; }
    public void setPassword(String password) { this.password = password; }
    
    public Role getRole() { 
        return roleValue != null ? Role.fromValue(roleValue) : null; 
    }
    
    public void setRole(Role role) { 
        this.roleValue = role != null ? role.getValue() : null; 
    }
    
    public LocalDateTime getPasswordChanged() { return passwordChanged; }
    public void setPasswordChanged(LocalDateTime passwordChanged) { this.passwordChanged = passwordChanged; }
    
    public LocalDateTime getPasswordResetSendAt() { return passwordResetSendAt; }
    public void setPasswordResetSendAt(LocalDateTime passwordResetSendAt) { this.passwordResetSendAt = passwordResetSendAt; }
    
    public Boolean getGenerateCoupons() { return generateCoupons; }
    public void setGenerateCoupons(Boolean generateCoupons) { this.generateCoupons = generateCoupons; }
    
    public Boolean getAllowCodeRequests() { return allowCodeRequests; }
    public void setAllowCodeRequests(Boolean allowCodeRequests) { this.allowCodeRequests = allowCodeRequests; }
    
    public String getRememberToken() { return rememberToken; }
    public void setRememberToken(String rememberToken) { this.rememberToken = rememberToken; }
    
    public LocalDateTime getCreatedAt() { return createdAt; }
    public void setCreatedAt(LocalDateTime createdAt) { this.createdAt = createdAt; }
    
    public LocalDateTime getUpdatedAt() { return updatedAt; }
    public void setUpdatedAt(LocalDateTime updatedAt) { this.updatedAt = updatedAt; }
    
    public LocalDateTime getDeletedAt() { return deletedAt; }
    public void setDeletedAt(LocalDateTime deletedAt) { this.deletedAt = deletedAt; }
    
    public String getFingerprint() { return fingerprint; }
    public void setFingerprint(String fingerprint) { this.fingerprint = fingerprint; }
    
    public String getValidationPin() { return validationPin; }
    public void setValidationPin(String validationPin) { this.validationPin = validationPin; }
    
    /**
     * Genera un PIN aleatorio de 4 dígitos
     * @return PIN de 4 dígitos como String
     */
    private String generateRandomPin() {
        java.util.Random random = new java.util.Random();
        int pin = 1000 + random.nextInt(9000); // Genera número entre 1000 y 9999
        return String.valueOf(pin);
    }
    
    /**
     * Genera un nuevo PIN aleatorio para el usuario
     * @return El nuevo PIN generado
     */
    public String regenerateValidationPin() {
        this.validationPin = generateRandomPin();
        this.updatedAt = LocalDateTime.now();
        return this.validationPin;
    }
}
