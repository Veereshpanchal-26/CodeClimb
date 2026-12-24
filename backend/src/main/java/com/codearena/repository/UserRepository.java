package com.codearena.repository;

import com.codearena.entity.User;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

/**
 * UserRepository Interface
 * 
 * Provides automated CRUD database access for the User entity.
 * Spring Data JPA generates the SQL implementations at runtime based on method names.
 */
@Repository
public interface UserRepository extends JpaRepository<User, Long> {

    /**
     * Checks if a user already exists with the given email address, ignoring case sensitivity.
     * 
     * @param email Email address to look up
     * @return true if an account exists with this email, false otherwise
     */
    boolean existsByEmailIgnoreCase(String email);

    /**
     * Checks if another user (excluding the given ID) already uses the specified email address,
     * ignoring case sensitivity. Used to prevent duplicate emails during profile updates.
     */
    boolean existsByEmailIgnoreCaseAndIdNot(String email, Long id);

    /**
     * Checks if a user already exists with the given username, ignoring case sensitivity.
     * 
     * @param username Username to look up
     * @return true if an account exists with this username, false otherwise
     */
    boolean existsByUsernameIgnoreCase(String username);

    /**
     * Finds a user by their email address, ignoring case sensitivity.
     * 
     * @param email Email address to look up
     * @return An Optional containing the User if found, or empty Optional if not
     */
    Optional<User> findByEmailIgnoreCase(String email);

    /**
     * Finds a user by their username, ignoring case sensitivity.
     * 
     * @param username Username to look up
     * @return An Optional containing the User if found, or empty Optional if not
     */
    Optional<User> findByUsernameIgnoreCase(String username);

    /**
     * Checks if any user exists with the specified role, ignoring case sensitivity.
     * 
     * @param role The role string (e.g. "ADMIN")
     * @return true if at least one user with the given role exists
     */
    boolean existsByRoleIgnoreCase(String role);
}

