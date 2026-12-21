package com.trackit.bankaccountservice.mapper;

import com.trackit.bankaccountservice.dto.TransactionUpdateDTO;
import com.trackit.bankaccountservice.model.Transaction;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class TransactionMapperTest {

    private final TransactionMapper mapper = new TransactionMapper();

    @Test
    void applyUpdate_marksPersonal_andLetsItGoWithItsAccountAgain() {
        Transaction transaction = new Transaction();

        mapper.applyUpdate(transaction, personal(true), null);
        assertThat(transaction.isPersonal()).isTrue();

        //Changing something else leaves the mark
        mapper.applyUpdate(transaction, personal(null), null);
        assertThat(transaction.isPersonal()).isTrue();

        mapper.applyUpdate(transaction, personal(false), null);
        assertThat(transaction.getHousehold()).isNull();
    }

    private static TransactionUpdateDTO personal(Boolean personal) {
        TransactionUpdateDTO request = new TransactionUpdateDTO();
        request.setPersonal(personal);
        return request;
    }
}
