package com.trackit.socialservice.repository;

import com.trackit.socialservice.model.Comment;
import org.springframework.data.domain.Limit;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.LocalDateTime;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

//Comments by someone blocked either way with the viewer are missing for them, as everything else of theirs is
public interface CommentRepository extends JpaRepository<Comment, UUID> {

    Optional<Comment> findByIdAndAuthorId(UUID id, UUID authorId);

    //The oldest first, as a conversation reads
    @Query("""
            select c from Comment c
            where c.postId = :postId and not exists (
                select b from Block b
                where (b.blockerId = :viewerId and b.blockedId = c.authorId)
                   or (b.blockerId = c.authorId and b.blockedId = :viewerId))
            order by c.writtenAt, c.id""")
    List<Comment> visibleOn(@Param("postId") UUID postId, @Param("viewerId") UUID viewerId);

    /**
     * Comments someone is told about, written between two moments, the newest first: others' on their posts, and
     * others' under a post they commented on earlier, as long as they still see it. None by anyone blocked either way.
     */
    @Query("""
            select c from Comment c join Post p on p.id = c.postId
            where c.authorId <> :userId and c.writtenAt > :after and c.writtenAt < :before
              and (p.authorId = :userId
                or (exists (select own from Comment own
                            where own.postId = c.postId and own.authorId = :userId and own.writtenAt < c.writtenAt)
                    and (exists (select f from Follow f
                                 where f.followerId = :userId and f.followeeId = p.authorId
                                   and f.status = com.trackit.socialservice.model.FollowStatus.ACCEPTED)
                      or exists (select s from HouseholdSharing s join Partnership h on h.id = s.partnershipId
                                 where s.userId = p.authorId and s.followerView = true and h.acceptedAt is not null
                                   and ((h.inviterId = :userId and h.inviteeId = p.authorId)
                                     or (h.inviterId = p.authorId and h.inviteeId = :userId))))))
              and not exists (
                select b from Block b
                where (b.blockerId = :userId and b.blockedId = c.authorId)
                   or (b.blockerId = c.authorId and b.blockedId = :userId))
            order by c.writtenAt desc, c.id""")
    List<Comment> toldTo(@Param("userId") UUID userId, @Param("after") LocalDateTime after,
                         @Param("before") LocalDateTime before, Limit limit);

    //Post id and how many comments the viewer sees on it, for posts with any
    @Query("""
            select c.postId, count(c) from Comment c
            where c.postId in :postIds and not exists (
                select b from Block b
                where (b.blockerId = :viewerId and b.blockedId = c.authorId)
                   or (b.blockerId = c.authorId and b.blockedId = :viewerId))
            group by c.postId""")
    List<Object[]> countsOn(@Param("postIds") Collection<UUID> postIds, @Param("viewerId") UUID viewerId);
}
