package com.trackit.socialservice.repository;

import com.trackit.socialservice.model.SharedAccount;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.UUID;

public interface SharedAccountRepository extends JpaRepository<SharedAccount, SharedAccount.Key> {

    //In the order they were shared
    List<SharedAccount> findByUserIdOrderBySharedAt(UUID userId);
}
