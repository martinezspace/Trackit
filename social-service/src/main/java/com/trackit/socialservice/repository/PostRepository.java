package com.trackit.socialservice.repository;

import com.trackit.socialservice.model.Post;
import org.springframework.data.domain.Limit;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.LocalDateTime;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface PostRepository extends JpaRepository<Post, UUID> {

    Optional<Post> findByIdAndAuthorId(UUID id, UUID authorId);

    boolean existsByAuthorIdAndTradeId(UUID authorId, UUID tradeId);

    boolean existsByAuthorId(UUID authorId);

    @Query("select p.tradeId from Post p where p.authorId = :authorId and p.tradeId in :tradeIds")
    List<UUID> postedOf(@Param("authorId") UUID authorId, @Param("tradeIds") Collection<UUID> tradeIds);

    //The newest first, older than the given moment
    @Query("""
            select p from Post p
            where p.authorId in :authorIds and p.publishedAt < :before
            order by p.publishedAt desc, p.id""")
    List<Post> byAuthors(@Param("authorIds") Collection<UUID> authorIds, @Param("before") LocalDateTime before,
                         Limit limit);
}
