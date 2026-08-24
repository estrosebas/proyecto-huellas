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

    @Query("SELECT u FROM User u "
        + "WHERE u.fingerprint IS NOT NULL AND u.fingerprint != '' AND u.deletedAt IS NULL")
    List<User> findUsersWithFingerprint();

    @Query(value = "SELECT ff.id, ff.name, ff.surname, ff.email, ff.nro_document, ff.phone_number, "
        + "ff.fingerprint, r.name AS role_name, r.id AS role_id "
        + "FROM family_and_friends ff "
        + "LEFT JOIN roles r ON ff.role = r.id "
        + "WHERE ff.id = :userId AND ff.deleted_at IS NULL", nativeQuery = true)
    Optional<Object[]> findUserWithRoleById(@Param("userId") Long userId);
}
