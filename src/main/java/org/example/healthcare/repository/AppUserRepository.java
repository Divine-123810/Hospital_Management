package org.example.healthcare.repository;

import org.example.healthcare.entity.AppUser;
import org.example.healthcare.entity.AppUser.Role;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;

import java.util.Optional;

public interface AppUserRepository extends JpaRepository<AppUser, Long>, JpaSpecificationExecutor<AppUser> {

    @EntityGraph(attributePaths = "department")
    Optional<AppUser> findByEmail(String email);

    Optional<AppUser> findByProviderId(String providerId);

    boolean existsByEmail(String email);

    boolean existsByRole(Role role);

    long countByRoleAndEnabledTrue(Role role);

    @Override
    @EntityGraph(attributePaths = "department")
    Page<AppUser> findAll(Specification<AppUser> spec, Pageable pageable);
}
