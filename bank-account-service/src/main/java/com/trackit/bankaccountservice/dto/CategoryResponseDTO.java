package com.trackit.bankaccountservice.dto;

import jakarta.annotation.Nullable;
import lombok.Getter;
import lombok.Setter;

import java.util.List;

@Getter
@Setter
public class CategoryResponseDTO {

    private String id;
    @Nullable private String userId;      // null for system categories
    private String name;
    //For the categories every user has, which the web app names in the user's language
    @Nullable private String code;
    @Nullable private String icon;
    @Nullable private String color;
    private String type;
    @Nullable private String parentId;   // null for top-level categories
    private boolean system;
    private int sortOrder;
    private String createdAt;
    private List<CategoryResponseDTO> children; // nested subcategories, empty list if none
}