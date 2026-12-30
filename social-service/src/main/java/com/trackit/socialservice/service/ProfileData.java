package com.trackit.socialservice.service;

import lombok.RequiredArgsConstructor;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * Everything this service keeps about one user. A new table has to be added here, and ProfileDataTest fails until it is.
 */
@Service
@RequiredArgsConstructor
public class ProfileData {

    private final JdbcClient jdbc;

    /** Lists of rows by name. Of other people only their handle and name, and never what they wrote. */
    @Transactional(readOnly = true)
    public Map<String, List<Map<String, Object>>> export(UUID userId) {
        Map<String, List<Map<String, Object>>> data = new LinkedHashMap<>();
        data.put("profile", rows(userId, """
                select user_id as "id", handle, display_name as "name", bio, created_at as "createdAt",
                       updated_at as "updatedAt", notifications_seen_at as "notificationsSeenAt"
                from profiles where user_id = :user"""));
        data.put("sharing", rows(userId, """
                select share_savings_rate as "savingsRate", share_performance as "performance",
                       share_net_worth_growth as "netWorthGrowth", share_portfolio_in_posts as "portfolioInPosts",
                       share_amount_saved as "amountSaved", share_net_worth as "netWorth", updated_at as "updatedAt"
                from settings where user_id = :user"""));
        data.put("sharedAccounts", rows(userId, """
                select account_id as "accountId", public_name as "publicName", shared_at as "sharedAt"
                from shared_accounts where user_id = :user order by shared_at, account_id"""));
        data.put("following", rows(userId, """
                select p.handle, p.display_name as "name", f.status, f.requested_at as "requestedAt",
                       f.accepted_at as "acceptedAt"
                from follows f join profiles p on p.user_id = f.followee_id
                where f.follower_id = :user order by f.requested_at, p.handle"""));
        data.put("followers", rows(userId, """
                select p.handle, p.display_name as "name", f.status, f.requested_at as "requestedAt",
                       f.accepted_at as "acceptedAt"
                from follows f join profiles p on p.user_id = f.follower_id
                where f.followee_id = :user order by f.requested_at, p.handle"""));
        data.put("blocked", rows(userId, """
                select p.handle, p.display_name as "name", b.blocked_at as "blockedAt"
                from blocks b join profiles p on p.user_id = b.blocked_id
                where b.blocker_id = :user order by b.blocked_at, p.handle"""));
        data.put("household", rows(userId, """
                select p.handle, p.display_name as "name", h.inviter_id = :user as "invitedByYou",
                       h.invited_at as "invitedAt", h.accepted_at as "acceptedAt",
                       s.follower_view as "showsWhatFollowersSee"
                from partnerships h
                join profiles p on p.user_id = case when h.inviter_id = :user then h.invitee_id else h.inviter_id end
                left join household_sharing s on s.partnership_id = h.id and s.user_id = :user
                where :user in (h.inviter_id, h.invitee_id) order by h.invited_at, p.handle"""));
        data.put("householdAccounts", rows(userId, """
                select account_id as "accountId", level from household_accounts
                where user_id = :user order by account_id"""));
        //Both people's, as the household is
        data.put("householdBudget", rows(userId, """
                select b.kind as "period", b.start_day as "startDay", b.currency
                from household_budgets b join partners p on p.partnership_id = b.partnership_id
                where p.user_id = :user"""));
        data.put("householdLimits", rows(userId, """
                select coalesce(l.name, l.category) as "category", l.amount
                from household_budget_limits l join partners p on p.partnership_id = l.partnership_id
                where p.user_id = :user order by l.category"""));
        data.put("posts", rows(userId, """
                select id, side, traded_on as "tradedOn", instrument_name as "instrument", ticker,
                       percent_before as "percentBefore", percent_after as "percentAfter", body,
                       account_name as "account", account_type as "accountType", broker, published_at as "publishedAt",
                       edited_at as "editedAt"
                from posts where author_id = :user order by published_at, id"""));
        data.put("postShares", rows(userId, """
                select s.post_id as "postId", s.name as "instrument", s.ticker, s.percent_before as "percentBefore",
                       s.percent_after as "percentAfter"
                from post_split s join posts p on p.id = s.post_id
                where p.author_id = :user order by p.published_at, s.post_id, s.position"""));
        data.put("comments", rows(userId, """
                select id, post_id as "postId", body, written_at as "writtenAt", edited_at as "editedAt"
                from comments where author_id = :user order by written_at, id"""));
        data.put("tradesNotPosted", rows(userId, """
                select trade_id as "tradeId", dismissed_at as "dismissedAt"
                from dismissed_trades where user_id = :user order by dismissed_at, trade_id"""));
        return data;
    }

    /** Everything else hangs on the profile and goes with it, also a partner's access and comments on the user's posts. */
    @Transactional
    public void delete(UUID userId) {
        jdbc.sql("delete from profiles where user_id = :user").param("user", userId).update();
    }

    //As the database writes them, so that no decimal is rounded
    private List<Map<String, Object>> rows(UUID userId, String sql) {
        return jdbc.sql(sql).param("user", userId).query((row, number) -> {
            Map<String, Object> values = new LinkedHashMap<>();
            for (int i = 1; i <= row.getMetaData().getColumnCount(); i++) {
                Object value = row.getObject(i);
                values.put(row.getMetaData().getColumnLabel(i),
                        value instanceof Boolean || value instanceof Integer ? value : row.getString(i));
            }
            return values;
        }).list();
    }
}
