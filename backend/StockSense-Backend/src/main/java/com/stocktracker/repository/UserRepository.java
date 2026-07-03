package com.stocktracker.repository;

import com.stocktracker.model.entity.User;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

/**
 * Database access for {@link User}.
 * <p>
 * Spring Data JPA generates the implementation automatically from method names.
 */
public interface UserRepository extends JpaRepository<User, Long> {

    Optional<User> findByEmail(String email);

    boolean existsByEmail(String email);
}

