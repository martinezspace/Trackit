package com.trackit.socialservice.service;

import com.trackit.socialservice.client.MyDataClient;
import com.trackit.socialservice.exception.UnavailableException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.Mock;
import org.mockito.MockitoAnnotations;

import java.time.Clock;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

class MyDataServiceTest {

    @Mock private MyDataClient others;
    @Mock private ProfileData profile;
    @Mock private Logins logins;

    private final UUID me = UUID.randomUUID();
    private MyDataService service;

    @BeforeEach
    void setUp() {
        MockitoAnnotations.openMocks(this);
        service = new MyDataService(others, profile, logins, Clock.systemUTC());
    }

    @Test
    void delete_removesTheLoginLast() {
        service.delete(me);

        var order = inOrder(others, profile, logins);
        order.verify(others).deleteInvestments(me);
        order.verify(others).deleteBanking(me);
        order.verify(profile).delete(me);
        order.verify(logins).delete(me);
    }

    //So that the user can still log in and try again
    @Test
    void delete_keepsTheProfileAndLogin_whenAServiceFails() {
        doThrow(new UnavailableException(MyDataClient.NOT_DELETED)).when(others).deleteBanking(me);

        assertThatThrownBy(() -> service.delete(me)).isInstanceOf(UnavailableException.class);

        verifyNoInteractions(profile, logins);
    }

    @Test
    void export_fails_whenAPartIsMissing() {
        when(others.banking(me)).thenThrow(new UnavailableException(MyDataClient.NOT_COLLECTED));

        assertThatThrownBy(() -> service.export(me)).isInstanceOf(UnavailableException.class);
    }
}
