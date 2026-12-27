package com.trackit.socialservice.service;

import java.util.UUID;

/** Where people's logins are kept. */
public interface Logins {

    /** One that's already gone is fine. */
    void delete(UUID userId);
}
