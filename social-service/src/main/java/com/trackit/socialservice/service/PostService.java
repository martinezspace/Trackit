package com.trackit.socialservice.service;

import com.trackit.socialservice.client.OwnerDataClient;
import com.trackit.socialservice.dto.AuthorResponseDTO;
import com.trackit.socialservice.dto.FeedResponseDTO;
import com.trackit.socialservice.dto.OfferedTradeResponseDTO;
import com.trackit.socialservice.dto.PostLabel;
import com.trackit.socialservice.dto.PostResponseDTO;
import com.trackit.socialservice.dto.PostShareResponseDTO;
import com.trackit.socialservice.dto.client.TradeDTO;
import com.trackit.socialservice.exception.ResourceNotFoundException;
import com.trackit.socialservice.model.DismissedTrade;
import com.trackit.socialservice.model.Follow;
import com.trackit.socialservice.model.Post;
import com.trackit.socialservice.model.Profile;
import com.trackit.socialservice.repository.CommentRepository;
import com.trackit.socialservice.repository.DismissedTradeRepository;
import com.trackit.socialservice.repository.FollowRepository;
import com.trackit.socialservice.repository.PostRepository;
import com.trackit.socialservice.repository.ProfileRepository;
import com.trackit.socialservice.repository.SharingRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Limit;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.client.RestClientException;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;
import java.util.stream.Stream;

/**
 * Posts about trades. A trade in a shared account is offered for 14 days, until it has a post or the user dismisses it.
 * A post keeps what the trade did to its account, in percent, and the account's name, as they were when posted. It's
 * seen by the author and the followers they accepted, and only the author can change or delete it.
 */
@Slf4j
@Service
@RequiredArgsConstructor
@Transactional
public class PostService {

    static final int DAYS_OFFERED = 14;
    static final int LONGEST_POST = 5000;
    static final int PAGE = 20;
    static final String NOT_FOUND = "That post can't be found";
    static final String FOLLOWERS_ONLY = "Only their followers see their posts";
    //Later than any post, and still a date Postgres can store
    private static final LocalDateTime NEWEST = LocalDateTime.of(9999, 1, 1, 0, 0);

    private final PostRepository postRepository;
    private final DismissedTradeRepository dismissedRepository;
    private final ProfileRepository profileRepository;
    private final FollowRepository followRepository;
    private final SharingRepository sharingRepository;
    private final CommentRepository commentRepository;
    private final AccountSharing accountSharing;
    private final OwnerDataClient owners;
    private final Clock clock;

    //Nothing is offered without a profile, since nobody would read it
    @Transactional(readOnly = true)
    public List<OfferedTradeResponseDTO> offered(UUID userId) {
        if (!profileRepository.existsById(userId)) return List.of();
        Map<UUID, AccountSharing.Shared> shared = sharedOf(userId);
        if (shared.isEmpty()) return List.of();
        return unwritten(userId).stream().filter(trade -> shared.containsKey(trade.accountId())).map(trade -> {
            AccountSharing.Shared account = shared.get(trade.accountId());
            return new OfferedTradeResponseDTO(trade.id().toString(), trade.date().toString(), trade.type(),
                    trade.instrumentId().toString(), trade.instrumentName(), account.accountType(), account.broker(),
                    account.publicName(), trade.ticker(), plain(trade.quantity()), plain(trade.percentBefore()),
                    plain(trade.percentAfter()));
        }).toList();
    }

    public void dismiss(UUID userId, List<String> tradeIds) {
        requireProfile(userId);
        for (String tradeId : tradeIds == null ? List.<String>of() : tradeIds) {
            UUID id = uuid(tradeId);
            DismissedTrade.Key key = new DismissedTrade.Key(userId, id);
            if (!dismissedRepository.existsById(key)) dismissedRepository.save(new DismissedTrade(userId, id, now()));
        }
    }

    public PostResponseDTO publish(UUID userId, String tradeId, String text) {
        Profile author = requireProfile(userId);
        String body = bodyOf(text);
        UUID id = uuid(tradeId);
        if (postRepository.existsByAuthorIdAndTradeId(userId, id)) {
            throw new IllegalArgumentException("That trade already has a post");
        }
        //What the trade did comes from investment-service, never from what the browser sent
        TradeDTO trade = trades(userId).stream().filter(each -> each.id().equals(id)).findFirst()
                .orElseThrow(() -> new IllegalArgumentException("That trade can't be posted about anymore"));
        AccountSharing.Shared account = sharedOf(userId).get(trade.accountId());
        if (account == null) {
            throw new IllegalArgumentException("Only trades in accounts you share can be posted about");
        }

        Post post = new Post();
        post.setId(UUID.randomUUID());
        post.setAuthorId(userId);
        post.setTradeId(id);
        post.setSide(trade.type());
        post.setTradedOn(trade.date());
        post.setInstrumentId(trade.instrumentId());
        post.setInstrumentName(trade.instrumentName());
        post.setTicker(trade.ticker());
        post.setAccountType(account.accountType());
        post.setBroker(account.broker());
        post.setAccountName(account.publicName());
        post.setPercentBefore(trade.percentBefore());
        post.setPercentAfter(trade.percentAfter());
        post.setBody(body);
        post.setPublishedAt(now());
        boolean sharesPortfolio = sharingRepository.findById(userId).map(sharing -> sharing.isPortfolioInPosts())
                .orElse(false);
        if (sharesPortfolio) post.setSplit(splitOf(trade));
        return toResponse(postRepository.save(post), author, userId, 0);
    }

    public PostResponseDTO edit(UUID userId, UUID postId, String text) {
        Post post = postRepository.findByIdAndAuthorId(postId, userId)
                .orElseThrow(() -> new ResourceNotFoundException(NOT_FOUND));
        String body = bodyOf(text);
        if (!body.equals(post.getBody())) {
            post.setBody(body);
            post.setEditedAt(now());
        }
        return toResponse(post, profileRepository.findById(userId).orElseThrow(), userId,
                commentCounts(List.of(postId), userId).getOrDefault(postId, 0L));
    }

    public void delete(UUID userId, UUID postId) {
        postRepository.findByIdAndAuthorId(postId, userId).ifPresent(postRepository::delete);
    }

    //The user's own posts and those of everyone they follow
    @Transactional(readOnly = true)
    public FeedResponseDTO feed(UUID userId, String before) {
        Set<UUID> authors = followRepository.findByFollowerId(userId).stream().filter(Follow::isAccepted)
                .map(Follow::getFolloweeId).collect(Collectors.toCollection(HashSet::new));
        authors.add(userId);
        return page(userId, authors, before);
    }

    @Transactional(readOnly = true)
    public FeedResponseDTO postsOf(UUID viewerId, String handle, String before) {
        Profile author = profileRepository.findByHandle(handle.toLowerCase(Locale.ROOT))
                .orElseThrow(() -> new ResourceNotFoundException(PeopleService.NOT_FOUND));
        if (!canSee(viewerId, author.getUserId())) throw new ResourceNotFoundException(FOLLOWERS_ONLY);
        return page(viewerId, Set.of(author.getUserId()), before);
    }

    @Transactional(readOnly = true)
    public PostResponseDTO post(UUID viewerId, UUID postId) {
        Post post = postRepository.findById(postId).filter(found -> canSee(viewerId, found.getAuthorId()))
                .orElseThrow(() -> new ResourceNotFoundException(NOT_FOUND));
        return toResponse(post, profileRepository.findById(post.getAuthorId()).orElseThrow(), viewerId,
                commentCounts(List.of(postId), viewerId).getOrDefault(postId, 0L));
    }

    //Blocking ends follows, so a follow is enough
    boolean canSee(UUID viewerId, UUID authorId) {
        return viewerId.equals(authorId) || followRepository.findById(new Follow.Key(viewerId, authorId))
                .map(Follow::isAccepted).orElse(false);
    }

    private FeedResponseDTO page(UUID viewerId, Set<UUID> authors, String before) {
        LocalDateTime older = before == null || before.isBlank() ? NEWEST : fromInstant(before);
        List<Post> posts = postRepository.byAuthors(authors, older, Limit.of(PAGE + 1));
        List<Post> shown = posts.stream().limit(PAGE).toList();
        Map<UUID, Profile> profiles = profileRepository.findAllById(shown.stream().map(Post::getAuthorId)
                .collect(Collectors.toSet())).stream().collect(Collectors.toMap(Profile::getUserId, Function.identity()));
        Map<UUID, Long> comments = commentCounts(shown.stream().map(Post::getId).toList(), viewerId);
        return new FeedResponseDTO(shown.stream().map(post -> toResponse(post, profiles.get(post.getAuthorId()),
                        viewerId, comments.getOrDefault(post.getId(), 0L))).toList(),
                posts.size() > PAGE ? instant(shown.getLast().getPublishedAt()) : null);
    }

    private Map<UUID, AccountSharing.Shared> sharedOf(UUID userId) {
        return accountSharing.openOf(userId).stream()
                .collect(Collectors.toMap(AccountSharing.Shared::accountId, Function.identity()));
    }

    //Trades of the last two weeks, without those written about or dismissed
    private List<TradeDTO> unwritten(UUID userId) {
        List<TradeDTO> trades = trades(userId);
        if (trades.isEmpty()) return List.of();
        List<UUID> ids = trades.stream().map(TradeDTO::id).toList();
        Set<UUID> done = new HashSet<>(postRepository.postedOf(userId, ids));
        done.addAll(dismissedRepository.dismissedOf(userId, ids));
        return trades.stream().filter(trade -> !done.contains(trade.id())).toList();
    }

    private List<TradeDTO> trades(UUID userId) {
        try {
            List<TradeDTO> trades = owners.trades(userId, LocalDate.now(clock).minusDays(DAYS_OFFERED));
            return trades == null ? List.of() : trades;
        } catch (RestClientException e) {
            log.warn("Recent trades couldn't be read: {}", e.getClass().getSimpleName());
            return List.of();
        }
    }

    //Each holding once, with its share before and after, the biggest after first. Cash last.
    static List<Post.Share> splitOf(TradeDTO trade) {
        Map<UUID, TradeDTO.Share> before = byInstrument(trade.before());
        Map<UUID, TradeDTO.Share> after = byInstrument(trade.after());
        List<Post.Share> split = new ArrayList<>();
        Stream.concat(after.keySet().stream(), before.keySet().stream()).distinct()
                .sorted(Comparator.comparing((UUID id) -> percentOf(after.get(id))).reversed()
                        .thenComparing(id -> percentOf(before.get(id)), Comparator.reverseOrder()))
                .forEach(id -> {
                    TradeDTO.Share any = Objects.requireNonNullElse(after.get(id), before.get(id));
                    split.add(new Post.Share(id, any.name(), any.ticker(), percent(before.get(id)),
                            percent(after.get(id))));
                });
        if (trade.cashBefore() != null || trade.cashAfter() != null) {
            split.add(new Post.Share(null, "", null, trade.cashBefore(), trade.cashAfter()));
        }
        return split;
    }

    private static Map<UUID, TradeDTO.Share> byInstrument(List<TradeDTO.Share> shares) {
        Map<UUID, TradeDTO.Share> map = new LinkedHashMap<>();
        if (shares != null) shares.forEach(share -> map.put(share.instrumentId(), share));
        return map;
    }

    private static BigDecimal percentOf(TradeDTO.Share share) {
        return share == null || share.percent() == null ? BigDecimal.ZERO : share.percent();
    }

    private static BigDecimal percent(TradeDTO.Share share) {
        return share == null ? null : share.percent();
    }

    static PostLabel labelOf(String side, BigDecimal before, BigDecimal after) {
        if ("SELL".equals(side)) return after != null && after.signum() == 0 ? PostLabel.SOLD : PostLabel.REDUCED;
        return before != null && before.signum() == 0 ? PostLabel.NEW : PostLabel.INCREASED;
    }

    //How many comments each post has for the viewer. A post without any isn't in it.
    private Map<UUID, Long> commentCounts(List<UUID> postIds, UUID viewerId) {
        if (postIds.isEmpty()) return Map.of();
        return commentRepository.countsOn(postIds, viewerId).stream()
                .collect(Collectors.toMap(row -> (UUID) row[0], row -> (Long) row[1]));
    }

    private PostResponseDTO toResponse(Post post, Profile author, UUID viewerId, long comments) {
        return new PostResponseDTO(post.getId().toString(),
                new AuthorResponseDTO(author.getUserId().toString(), author.getHandle(), author.getDisplayName()),
                post.getAuthorId().equals(viewerId), post.getSide(),
                labelOf(post.getSide(), post.getPercentBefore(), post.getPercentAfter()).name(),
                post.getTradedOn().toString(), post.getInstrumentId().toString(), post.getInstrumentName(),
                post.getTicker(), post.getAccountType(), post.getBroker(), post.getAccountName(),
                plain(post.getPercentBefore()), plain(post.getPercentAfter()), post.getBody(),
                instant(post.getPublishedAt()), post.getEditedAt() == null ? null : instant(post.getEditedAt()),
                comments,
                post.getSplit().stream().map(share -> new PostShareResponseDTO(
                        share.getInstrumentId() == null ? null : share.getInstrumentId().toString(), share.getName(),
                        share.getTicker(), plain(share.getPercentBefore()), plain(share.getPercentAfter())))
                        .toList());
    }

    private static String bodyOf(String text) {
        String body = text == null ? "" : text.strip();
        if (body.isEmpty()) throw new IllegalArgumentException("A post needs a few words");
        if (body.length() > LONGEST_POST) throw new IllegalArgumentException("A post can be at most 5,000 characters");
        return body;
    }

    private Profile requireProfile(UUID userId) {
        return profileRepository.findById(userId).orElseThrow(() -> new IllegalStateException(FollowService.NO_PROFILE));
    }

    private static UUID uuid(String text) {
        try {
            return UUID.fromString(text);
        } catch (IllegalArgumentException | NullPointerException e) {
            throw new IllegalArgumentException("That trade can't be posted about anymore");
        }
    }

    private static String plain(BigDecimal value) {
        return value == null ? null : value.toPlainString();
    }

    private LocalDateTime now() {
        return LocalDateTime.now(clock);
    }

    private String instant(LocalDateTime time) {
        return time.atZone(clock.getZone()).toInstant().toString();
    }

    private LocalDateTime fromInstant(String text) {
        try {
            return LocalDateTime.ofInstant(Instant.parse(text), clock.getZone());
        } catch (RuntimeException e) {
            throw new IllegalArgumentException("The request can't be read");
        }
    }
}
