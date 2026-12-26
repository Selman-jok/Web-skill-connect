package com.skillconnect.repository;

import com.skillconnect.entity.Account;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;
import java.util.UUID;

public interface AccountRepository extends JpaRepository<Account, UUID> {
    Optional<Account> findByEmailAndActiveTrue(String email);
    Optional<Account> findByEmail(String email);
}
