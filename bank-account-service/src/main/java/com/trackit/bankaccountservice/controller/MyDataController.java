package com.trackit.bankaccountservice.controller;

import com.trackit.bankaccountservice.service.MyDataService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.Map;
import java.util.UUID;

@RestController
@RequestMapping("/api/my-data")
@RequiredArgsConstructor
@Tag(name = "My data", description = "Everything kept here about one user. social-service asks for it, for all services at once.")
public class MyDataController {

    private final MyDataService service;

    @GetMapping
    @Operation(summary = "Everything about the user, as lists of rows")
    public Map<String, List<Map<String, Object>>> export(@RequestHeader("X-User-Id") UUID userId) {
        return service.export(userId);
    }

    @DeleteMapping
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @Operation(summary = "Delete everything about the user for good",
            description = "Ends the access to connected banks first. Only this service's part: the whole is DELETE /api/my-data of social-service.")
    public void delete(@RequestHeader("X-User-Id") UUID userId) {
        service.deleteAll(userId);
    }
}
