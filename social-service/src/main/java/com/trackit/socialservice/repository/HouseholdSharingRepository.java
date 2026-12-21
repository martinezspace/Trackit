package com.trackit.socialservice.repository;

import com.trackit.socialservice.model.HouseholdSharing;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.UUID;

public interface HouseholdSharingRepository extends JpaRepository<HouseholdSharing, HouseholdSharing.Key> {

    //Whether someone lets their partner see what their followers do. Nobody but the partner, and only once accepted.
    @Query("""
            select count(s) > 0 from HouseholdSharing s join Partnership p on p.id = s.partnershipId
            where s.userId = :ownerId and s.followerView = true and p.acceptedAt is not null
              and ((p.inviterId = :ownerId and p.inviteeId = :viewerId)
                or (p.inviterId = :viewerId and p.inviteeId = :ownerId))""")
    boolean showsFollowerView(@Param("ownerId") UUID ownerId, @Param("viewerId") UUID viewerId);
}
