package com.trackit.socialservice.dto;

public enum NotificationType {
    //Someone asked to follow the user. The person says whether it still waits for an answer.
    FOLLOW_REQUEST,
    //Someone let the user follow them
    REQUEST_ACCEPTED,
    //Someone invited the user to share a household. The person says whether it still waits for an answer.
    PARTNER_INVITATION,
    //Someone the user invited accepted
    PARTNER_ACCEPTED,
    //Someone commented on the user's post, or after them on someone else's
    COMMENT
}
