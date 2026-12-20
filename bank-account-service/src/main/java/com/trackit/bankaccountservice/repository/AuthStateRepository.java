package com.trackit.bankaccountservice.repository;

import com.trackit.bankaccountservice.model.AuthState;
import org.springframework.data.jpa.repository.JpaRepository;

public interface AuthStateRepository extends JpaRepository<AuthState, String> {
}
