package com.trackit.socialservice.model;

import jakarta.persistence.CollectionTable;
import jakarta.persistence.Column;
import jakarta.persistence.ElementCollection;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.Table;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;
import java.util.HashSet;
import java.util.Set;
import java.util.UUID;

//Two people sharing a household, or an invitation to. Ending or declining deletes it.
@Entity
@Table(name = "partnerships")
@Getter
@NoArgsConstructor
public class Partnership {

    @Id
    private UUID id;

    private UUID inviterId;

    private UUID inviteeId;

    private LocalDateTime invitedAt;

    //None while the invitation waits
    private LocalDateTime acceptedAt;

    //Both people once accepted. The table's key is the person, so the database refuses a second partner.
    @ElementCollection
    @CollectionTable(name = "partners", joinColumns = @JoinColumn(name = "partnership_id"))
    @Column(name = "user_id", nullable = false)
    @Getter(AccessLevel.NONE)
    private Set<UUID> partners = new HashSet<>();

    public static Partnership invitation(UUID inviterId, UUID inviteeId, LocalDateTime at) {
        Partnership invitation = new Partnership();
        invitation.id = UUID.randomUUID();
        invitation.inviterId = inviterId;
        invitation.inviteeId = inviteeId;
        invitation.invitedAt = at;
        return invitation;
    }

    public void accept(LocalDateTime at) {
        acceptedAt = at;
        partners.add(inviterId);
        partners.add(inviteeId);
    }

    public boolean isAccepted() {
        return acceptedAt != null;
    }

    public UUID otherThan(UUID userId) {
        return inviterId.equals(userId) ? inviteeId : inviterId;
    }
}
