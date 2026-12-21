package com.trackit.socialservice.dev;

import com.trackit.socialservice.client.OwnerDataClient;
import com.trackit.socialservice.dto.OfferedTradeResponseDTO;
import com.trackit.socialservice.dto.PostResponseDTO;
import com.trackit.socialservice.dto.client.AccountDTO;
import com.trackit.socialservice.repository.CommentRepository;
import com.trackit.socialservice.repository.PostRepository;
import com.trackit.socialservice.repository.SharedAccountRepository;
import com.trackit.socialservice.service.CommentService;
import com.trackit.socialservice.service.PostService;
import com.trackit.socialservice.service.ProfileService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.context.annotation.Profile;
import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClientException;

import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * Posts of the made-up people in db/dev, about the trades investment-service's MadeUpPortfolios gives them, published
 * the way the app does it so that what they say about their accounts is real. Each shares all their accounts first.
 * Only under the local profile, only for someone without posts, and only when investment-service answers: otherwise
 * on the next start.
 */
@Slf4j
@Component
@Profile("local")
@RequiredArgsConstructor
public class MadeUpPosts {

    private static final List<UUID> PEOPLE = List.of(
            UUID.fromString("00000000-0000-0000-0000-000000000002"),
            UUID.fromString("00000000-0000-0000-0000-000000000003"),
            UUID.fromString("00000000-0000-0000-0000-000000000004"));

    //What each says, by side and ticker
    private static final Map<String, String> TEXTS = Map.of(
            "BUY ASML.NL", """
                    Orders are growing again and the price hasn't caught up yet, so I **added a little**. \
                    I'm keeping it under 10% because one company can always surprise you.""",
            "SELL MC.FR", """
                    Sold all of LVMH. Luxury is slowing down and I'd rather have the money in the index.

                    - bought in April
                    - out with a small loss, _lesson learned_""",
            "BUY NVDA.US", """
                    More Nvidia. The data centre numbers keep beating everyone's guesses. \
                    _Not advice_, just my bet for the next two years.""",
            "SELL NFLX.US", "Out of Netflix completely. Good run, but I want the cash for something with more growth.",
            "SELL DHL.DE", "Trimmed Deutsche Post after the dividend. Still my biggest payer, but it got **too big**.",
            "BUY SAN1.ES", """
                    Added Santander: a dividend above 4%, and banks are doing fine with these rates. \
                    Why I like it is in [their annual report](https://www.santander.com/en/shareholders-and-investors).""",
            "BUY NBIS.US", "A small growth bet next to the dividends: Nebius. If it doesn't work out, it's a small part.");

    private static final UUID OLA = PEOPLE.get(0);
    private static final UUID ADAM = PEOPLE.get(1);
    private static final UUID KASIA = PEOPLE.get(2);

    //Who says what under whose post, found by the post's side and ticker, in order
    private record Said(UUID postAuthor, String trade, UUID by, String text) {}

    private static final List<Said> COMMENTS = List.of(
            new Said(OLA, "BUY ASML.NL", ADAM, "Good call. I keep thinking about ASML, but it never looks cheap."),
            new Said(OLA, "BUY ASML.NL", OLA, "It never does, that's why I only add **a little** at a time."),
            new Said(ADAM, "SELL NFLX.US", OLA, "What's the next one?"),
            new Said(KASIA, "BUY SAN1.ES", ADAM,
                    "Bank dividends look great until a recession. How much in banks is your limit?"),
            new Said(KASIA, "BUY SAN1.ES", KASIA, "A quarter of this account now, so that was the last one for a while."),
            new Said(KASIA, "SELL DHL.DE", ADAM, "Makes sense, it was almost 17% of that account."));

    private final ProfileService profileService;
    private final SharedAccountRepository sharedAccountRepository;
    private final OwnerDataClient owners;
    private final PostService postService;
    private final PostRepository postRepository;
    private final CommentService commentService;
    private final CommentRepository commentRepository;

    @EventListener(ApplicationReadyEvent.class)
    public void addThem() {
        //Everyone shares every account, and Kasia names her dividend one, so that both kinds of name can be seen
        for (UUID person : PEOPLE) {
            if (!sharedAccountRepository.findByUserIdOrderBySharedAt(person).isEmpty()) continue;
            List<AccountDTO> accounts;
            try {
                accounts = owners.accounts(person);
            } catch (RestClientException e) {
                log.info("Made-up posts: investment-service isn't answering, so they're added on the next start");
                return;
            }
            for (AccountDTO account : accounts) {
                if (!account.active()) continue;
                profileService.shareAccount(person, account.id(),
                        "Trading 212".equals(account.brokerName()) ? "Dividends" : null);
            }
        }
        for (UUID person : PEOPLE) {
            if (postRepository.existsByAuthorId(person)) continue;
            for (OfferedTradeResponseDTO trade : postService.offered(person)) {
                String text = TEXTS.get(trade.side() + " " + trade.ticker());
                if (text == null) continue;
                PostResponseDTO post = postService.publish(person, trade.tradeId(), text);
                //Posted in the evening of the trade's day, so the feed reads like a few days of posting
                postRepository.findById(UUID.fromString(post.id())).ifPresent(saved -> {
                    saved.setPublishedAt(LocalDate.parse(trade.date()).atTime(19, 30));
                    postRepository.save(saved);
                });
            }
            log.info("Made-up posts: added for {}", person);
        }
        boolean talked = commentRepository.findAll().stream().anyMatch(comment -> PEOPLE.contains(comment.getAuthorId()));
        if (talked) return;
        for (Said said : COMMENTS) {
            postRepository.findAll().stream()
                    .filter(post -> post.getAuthorId().equals(said.postAuthor()))
                    .filter(post -> said.trade().equals(post.getSide() + " " + post.getTicker()))
                    .findFirst()
                    .ifPresent(post -> commentService.write(said.by(), post.getId(), said.text()));
        }
    }
}
