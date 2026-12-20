package com.trackit.socialservice.repository;

import com.trackit.socialservice.model.Sharing;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.UUID;

public interface SharingRepository extends JpaRepository<Sharing, UUID> {
}
