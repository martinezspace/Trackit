package com.trackit.socialservice.repository;

import com.trackit.socialservice.model.Comment;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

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
