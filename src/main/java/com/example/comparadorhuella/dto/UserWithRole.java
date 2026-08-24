package com.example.comparadorhuella.dto;

import com.example.comparadorhuella.entity.User;

/**
 * Clase para almacenar información del usuario junto con su rol
 * Utilizada en el caché optimizado
 */
public class UserWithRole {
    private final User user;
    private final String roleName;
    private final Long roleId;
    
    public UserWithRole(User user, String roleName, Long roleId) {
        this.user = user;
        this.roleName = roleName;
        this.roleId = roleId;
    }
    
    public User getUser() {
        return user;
    }
    
    public String getRoleName() {
        return roleName;
    }
    
    public Long getRoleId() {
        return roleId;
    }
    
    // Métodos de conveniencia para acceder a propiedades del usuario
    public Long getId() {
        return user.getId();
    }
    
    public String getName() {
        return user.getName();
    }
    
    public String getSurname() {
        return user.getSurname();
    }
    
    public String getEmail() {
        return user.getEmail();
    }
    
    public String getNroDocument() {
        return user.getNroDocument();
    }
    
    public String getPhoneNumber() {
        return user.getPhoneNumber();
    }
    
    public String getFingerprint() {
        return user.getFingerprint();
    }
}
