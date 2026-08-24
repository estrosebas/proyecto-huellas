package com.example.comparadorhuella.repository;

import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import com.example.comparadorhuella.entity.User;

@Repository
public interface UserRepository extends JpaRepository<User, Long> {
    
    /**
     * Obtiene todos los usuarios que tienen huella dactilar registrada
     * y que no están eliminados (soft delete)
     */
    @Query("SELECT u FROM User u WHERE u.fingerprint IS NOT NULL AND u.fingerprint != '' AND u.deletedAt IS NULL")
    List<User> findUsersWithFingerprint();
    
    /**
     * Obtiene todos los usuarios con huella dactilar y su información de rol
     */
    @Query(value = "SELECT ff.id, ff.name, ff.surname, ff.email, ff.nro_document, ff.phone_number, " +
                   "ff.fingerprint, r.name as role_name, r.id as role_id " +
                   "FROM family_and_friends ff " +
                   "LEFT JOIN roles r ON ff.role = r.id " +
                   "WHERE ff.fingerprint IS NOT NULL AND ff.fingerprint != '' AND ff.deleted_at IS NULL", 
           nativeQuery = true)
    List<Object[]> findUsersWithFingerprintAndRole();
    
    /**
     * Busca un usuario por número de documento
     */
    User findByNroDocument(String nroDocument);
    
    /**
     * Busca un usuario por email
     */
    User findByEmail(String email);
    
    /**
     * Busca un usuario por número de documento y PIN de validación
     */
    User findByNroDocumentAndValidationPin(String nroDocument, String validationPin);
    
    /**
     * Busca un usuario SOLO por PIN de validación (sin requerir DNI)
     */
    User findByValidationPin(String validationPin);
    
    /**
     * Obtiene un usuario con información de su rol usando el ID
     */
    @Query(value = "SELECT ff.id, ff.name, ff.surname, ff.email, ff.nro_document, ff.phone_number, " +
                   "ff.fingerprint, r.name as role_name, r.id as role_id " +
                   "FROM family_and_friends ff " +
                   "LEFT JOIN roles r ON ff.role = r.id " +
                   "WHERE ff.id = :userId AND ff.deleted_at IS NULL", 
           nativeQuery = true)
    Optional<Object[]> findUserWithRoleById(@Param("userId") Long userId);
}
