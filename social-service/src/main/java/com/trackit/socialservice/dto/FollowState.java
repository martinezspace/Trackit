package com.trackit.socialservice.dto;

//Whether the user follows someone
public enum FollowState {
    NONE,
    //Waiting for them to accept
    REQUESTED,
    FOLLOWING
}
