package com.trackit.socialservice.dto;

//The whole profile. The handle may start with @, and letter case doesn't matter.
public record ProfileUpdateDTO(String handle, String displayName, String bio) {
}
