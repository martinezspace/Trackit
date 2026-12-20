package com.trackit.socialservice.repository;

import com.trackit.socialservice.model.Block;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.UUID;

public interface BlockRepository extends JpaRepository<Block, Block.Key> {

    List<Block> findByBlockerIdOrderByBlockedAtDesc(UUID blockerId);

    //Either one blocked the other
    @Query("""
            select count(b) > 0 from Block b
            where (b.blockerId = :a and b.blockedId = :b) or (b.blockerId = :b and b.blockedId = :a)""")
    boolean existsBetween(@Param("a") UUID a, @Param("b") UUID b);
}
