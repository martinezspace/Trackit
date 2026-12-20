package com.trackit.socialservice.repository;

import com.trackit.socialservice.model.Profile;
import org.springframework.data.domain.Limit;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface ProfileRepository extends JpaRepository<Profile, UUID> {

    Optional<Profile> findByHandle(String handle);

    /**
     * People whose handle starts with the text or whose name contains it, apart from the one searching and anyone
     * either of them blocked. The text must already be lowercase, with % and _ escaped by a backslash.
     */
    @Query("""
            select p from Profile p
            where p.userId <> :userId
              and (p.handle like concat(:text, '%') escape '\\' or lower(p.displayName) like concat('%', :text, '%') escape '\\')
              and not exists (select b from Block b
                              where (b.blockerId = :userId and b.blockedId = p.userId)
                                 or (b.blockerId = p.userId and b.blockedId = :userId))
            order by p.handle""")
    List<Profile> search(@Param("userId") UUID userId, @Param("text") String text, Limit limit);
}
