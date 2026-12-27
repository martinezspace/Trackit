package com.trackit.socialservice.controller;

import com.trackit.socialservice.service.MyDataService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.http.CacheControl;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.util.UUID;

@RestController
@RequestMapping("/api/my-data")
@RequiredArgsConstructor
@Tag(name = "My data", description = "Everything TrackIt keeps about the user, from every service")
public class MyDataController {

    private final MyDataService service;

    @GetMapping(produces = "application/zip")
    @Operation(summary = "Everything as one ZIP file, in JSON and CSV",
            description = "502 when a service can't be reached, never a part of it.")
    public ResponseEntity<byte[]> export(@RequestHeader("X-User-Id") UUID userId) {
        return ResponseEntity.ok()
                .cacheControl(CacheControl.noStore())
                .header(HttpHeaders.CONTENT_DISPOSITION, ContentDisposition.attachment().filename("trackit.zip").build().toString())
                .body(service.export(userId));
    }

    @DeleteMapping
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @Operation(summary = "Delete the user's account, data and login for good",
            description = "400 while an import is running, before anything is deleted. 502 when a service can't be "
                    + "reached: what's left is deleted by trying again.")
    public void delete(@RequestHeader("X-User-Id") UUID userId) {
        service.delete(userId);
    }
}
