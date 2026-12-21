package com.trackit.socialservice.repository;

import com.trackit.socialservice.model.Partnership;
import org.springframework.data.domain.Limit;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface PartnershipRepository extends JpaRepository<Partnership, UUID> {

    @Query("""
            select p from Partnership p
            where p.acceptedAt is not null and (p.inviterId = :userId or p.inviteeId = :userId)""")
    Optional<Partnership> activeOf(@Param("userId") UUID userId);

    //The partnership and every invitation someone sent or got, the newest invitation first
    @Query("""
            select p from Partnership p
            where p.inviterId = :userId or p.inviteeId = :userId
            order by p.invitedAt desc, p.id""")
    List<Partnership> involving(@Param("userId") UUID userId);

    //Accepted or not, whoever invited
    @Query("""
            select p from Partnership p
            where (p.inviterId = :a and p.inviteeId = :b) or (p.inviterId = :b and p.inviteeId = :a)""")
    Optional<Partnership> between(@Param("a") UUID a, @Param("b") UUID b);

    @Query("""
            select count(p) > 0 from Partnership p
            where p.acceptedAt is not null
              and ((p.inviterId = :a and p.inviteeId = :b) or (p.inviterId = :b and p.inviteeId = :a))""")
    boolean arePartners(@Param("a") UUID a, @Param("b") UUID b);

    boolean existsByInviterIdAndAcceptedAtIsNull(UUID inviterId);

    //Who invited someone between two moments, answered or not, the newest first
    @Query("""
            select p from Partnership p
            where p.inviteeId = :userId and p.invitedAt > :after and p.invitedAt < :before
            order by p.invitedAt desc, p.id""")
    List<Partnership> invitationsTo(@Param("userId") UUID userId, @Param("after") LocalDateTime after,
                                    @Param("before") LocalDateTime before, Limit limit);

    //Who accepted someone's invitation between two moments
    @Query("""
            select p from Partnership p
            where p.inviterId = :userId and p.acceptedAt > :after and p.acceptedAt < :before
            order by p.acceptedAt desc, p.id""")
    List<Partnership> acceptancesOf(@Param("userId") UUID userId, @Param("after") LocalDateTime after,
                                    @Param("before") LocalDateTime before, Limit limit);

    //These delete in one statement, so that both people doing it at once isn't an error. The partners table follows.

    @Modifying(flushAutomatically = true, clearAutomatically = true)
    @Query("""
            delete from Partnership p
            where p.acceptedAt is not null and (p.inviterId = :userId or p.inviteeId = :userId)""")
    void endOf(@Param("userId") UUID userId);

    //Withdrawn by one or declined by the other. An accepted one stays.
    @Modifying(flushAutomatically = true, clearAutomatically = true)
    @Query("""
            delete from Partnership p
            where p.acceptedAt is null
              and ((p.inviterId = :a and p.inviteeId = :b) or (p.inviterId = :b and p.inviteeId = :a))""")
    void deleteInvitationBetween(@Param("a") UUID a, @Param("b") UUID b);

    @Modifying(flushAutomatically = true, clearAutomatically = true)
    @Query("""
            delete from Partnership p
            where (p.inviterId = :a and p.inviteeId = :b) or (p.inviterId = :b and p.inviteeId = :a)""")
    void deleteBetween(@Param("a") UUID a, @Param("b") UUID b);

    @Modifying(flushAutomatically = true, clearAutomatically = true)
    @Query("delete from Partnership p where p.acceptedAt is null and p.inviterId = :inviterId")
    void withdrawInvitationOf(@Param("inviterId") UUID inviterId);
}
