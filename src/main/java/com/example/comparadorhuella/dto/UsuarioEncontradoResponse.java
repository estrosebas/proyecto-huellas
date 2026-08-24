package com.example.comparadorhuella.dto;

public class UsuarioEncontradoResponse {
    private Long id;
    private String name;
    private String surname;
    private String email;
    private String nroDocument;
    private String phoneNumber;
    private double matchScore; // Score de coincidencia
    private String roleName; // Nombre del rol desde la tabla roles
    private Long roleId; // ID del rol
    
    public UsuarioEncontradoResponse() {}
    
    public UsuarioEncontradoResponse(Long id, String name, String surname, String email, 
                                   String nroDocument, String phoneNumber, double matchScore) {
        this.id = id;
        this.name = name;
        this.surname = surname;
        this.email = email;
        this.nroDocument = nroDocument;
        this.phoneNumber = phoneNumber;
        this.matchScore = matchScore;
    }
    
    public UsuarioEncontradoResponse(Long id, String name, String surname, String email, 
                                   String nroDocument, String phoneNumber, double matchScore,
                                   String roleName, Long roleId) {
        this.id = id;
        this.name = name;
        this.surname = surname;
        this.email = email;
        this.nroDocument = nroDocument;
        this.phoneNumber = phoneNumber;
        this.matchScore = matchScore;
        this.roleName = roleName;
        this.roleId = roleId;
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
    
    public double getMatchScore() { return matchScore; }
    public void setMatchScore(double matchScore) { this.matchScore = matchScore; }
    
    public String getRoleName() { return roleName; }
    public void setRoleName(String roleName) { this.roleName = roleName; }
    
    public Long getRoleId() { return roleId; }
    public void setRoleId(Long roleId) { this.roleId = roleId; }
}
