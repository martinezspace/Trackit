package com.trackit.socialservice.dto;

import jakarta.annotation.Nullable;

//Sharing an account, or renaming one that's shared. Without a name, followers see its kind and broker.
public record SharedAccountUpdateDTO(@Nullable String publicName) {
}
