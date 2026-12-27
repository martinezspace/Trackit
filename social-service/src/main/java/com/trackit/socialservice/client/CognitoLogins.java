package com.trackit.socialservice.client;

import com.trackit.socialservice.exception.UnavailableException;
import com.trackit.socialservice.service.Logins;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import software.amazon.awssdk.core.exception.SdkException;
import software.amazon.awssdk.services.cognitoidentityprovider.CognitoIdentityProviderClient;
import software.amazon.awssdk.services.cognitoidentityprovider.model.UserNotFoundException;

import java.util.UUID;

/** People log in with their email, so in the pool their name is the same id that their tokens carry. */
public class CognitoLogins implements Logins {

    public static final String LOGIN_LEFT = "Your data is deleted, but your login isn't yet. Try again in a moment.";

    private static final Logger log = LoggerFactory.getLogger(CognitoLogins.class);

    private final CognitoIdentityProviderClient cognito;
    private final String poolId;

    public CognitoLogins(CognitoIdentityProviderClient cognito, String poolId) {
        this.cognito = cognito;
        this.poolId = poolId;
    }

    @Override
    public void delete(UUID userId) {
        try {
            cognito.adminDeleteUser(request -> request.userPoolId(poolId).username(userId.toString()));
        } catch (UserNotFoundException e) {
            //Deleted by an earlier try
        } catch (SdkException e) {
            log.error("A login could not be deleted - user: {}", userId, e);
            throw new UnavailableException(LOGIN_LEFT);
        }
    }
}
