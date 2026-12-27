package com.trackit.socialservice.client;

import com.trackit.socialservice.config.LoginsConfig;
import com.trackit.socialservice.exception.UnavailableException;
import org.junit.jupiter.api.Test;
import software.amazon.awssdk.core.exception.SdkClientException;
import software.amazon.awssdk.services.cognitoidentityprovider.CognitoIdentityProviderClient;
import software.amazon.awssdk.services.cognitoidentityprovider.model.AdminDeleteUserRequest;
import software.amazon.awssdk.services.cognitoidentityprovider.model.AdminDeleteUserResponse;
import software.amazon.awssdk.services.cognitoidentityprovider.model.UserNotFoundException;

import java.util.UUID;
import java.util.function.Function;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class CognitoLoginsTest {

    private final UUID me = UUID.randomUUID();
    private AdminDeleteUserRequest asked;

    @Test
    void delete_removesTheUserFromThePool() {
        logins(request -> AdminDeleteUserResponse.builder().build()).delete(me);

        assertThat(asked.userPoolId()).isEqualTo("eu-north-1_Abc");
        assertThat(asked.username()).isEqualTo(me.toString());
    }

    @Test
    void delete_isDone_whenTheLoginIsAlreadyGone() {
        assertThatCode(() -> logins(request -> {
            throw UserNotFoundException.builder().build();
        }).delete(me)).doesNotThrowAnyException();
    }

    @Test
    void delete_saysThatOnlyTheLoginIsLeft_whenCognitoFails() {
        assertThatThrownBy(() -> logins(request -> {
            throw SdkClientException.create("no network");
        }).delete(me)).isInstanceOf(UnavailableException.class).hasMessage(CognitoLogins.LOGIN_LEFT);
    }

    @Test
    void config_deletesLoginsOnlyWhereItsSwitchedOn_andNeedsAPool() {
        LoginsConfig config = new LoginsConfig();

        assertThat(config.logins(false, "https://cognito-idp.eu-north-1.amazonaws.com/eu-north-1_Abc")).isNotInstanceOf(CognitoLogins.class);
        assertThat(config.logins(true, "https://cognito-idp.eu-north-1.amazonaws.com/eu-north-1_Abc")).isInstanceOf(CognitoLogins.class);
        assertThatThrownBy(() -> config.logins(true, "")).isInstanceOf(IllegalArgumentException.class);
    }

    private CognitoLogins logins(Function<AdminDeleteUserRequest, AdminDeleteUserResponse> answer) {
        return new CognitoLogins(new CognitoIdentityProviderClient() {
            @Override
            public AdminDeleteUserResponse adminDeleteUser(AdminDeleteUserRequest request) {
                asked = request;
                return answer.apply(request);
            }

            @Override
            public String serviceName() {
                return "cognito";
            }

            @Override
            public void close() {
            }
        }, "eu-north-1_Abc");
    }
}
