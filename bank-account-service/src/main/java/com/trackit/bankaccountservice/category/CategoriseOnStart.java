package com.trackit.bankaccountservice.category;

import com.trackit.bankaccountservice.repository.TransactionRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.stereotype.Component;

import java.util.UUID;

//Categorises everything again when the service starts, so that better starter guesses reach older transactions.
//The user's own choices stay.
@Slf4j
@Component
@RequiredArgsConstructor
class CategoriseOnStart implements ApplicationRunner {

    private final TransactionRepository transactionRepository;
    private final Categoriser categoriser;

    @Override
    public void run(ApplicationArguments args) {
        int changed = 0;
        for (UUID userId : transactionRepository.findUserIds()) changed += categoriser.categorise(userId);
        if (changed > 0) log.info("Categorised {} transactions again", changed);
    }
}
