package com.trackit.socialservice.model;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.hibernate.annotations.UpdateTimestamp;

import java.time.LocalDateTime;
import java.util.UUID;

//What followers see of the user. Percentages at the start, amounts only once allowed, because together with the
//percentages they would reveal what each holding is worth.
@NoArgsConstructor
@Getter
@Setter
@Entity
@Table(name = "settings")
public class Sharing {

    @Id
    @Column(name = "user_id", nullable = false, updatable = false)
    private UUID userId;

    @Column(name = "share_savings_rate", nullable = false)
    private boolean savingsRate = true;

    @Column(name = "share_performance", nullable = false)
    private boolean performance = true;

    @Column(name = "share_net_worth_growth", nullable = false)
    private boolean netWorthGrowth = true;

    //Each holding as a share of the portfolio
    @Column(name = "share_portfolio_split", nullable = false)
    private boolean portfolioSplit = true;

    //The portfolio before and after each trade written about
    @Column(name = "share_portfolio_in_posts", nullable = false)
    private boolean portfolioInPosts = false;

    @Column(name = "share_amount_saved", nullable = false)
    private boolean amountSaved = false;

    @Column(name = "share_net_worth", nullable = false)
    private boolean netWorth = false;

    @UpdateTimestamp
    @Column(name = "updated_at", nullable = false)
    private LocalDateTime updatedAt;

    public Sharing(UUID userId) {
        this.userId = userId;
    }
}
