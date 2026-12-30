package com.trackit.bankaccountservice.controller;

import com.trackit.bankaccountservice.dto.StatementImportResponseDTO;
import com.trackit.bankaccountservice.dto.StatementIssueResponseDTO;
import com.trackit.bankaccountservice.dto.StatementPreviewResponseDTO;
import com.trackit.bankaccountservice.dto.StatementUploadResponseDTO;
import com.trackit.bankaccountservice.statement.StatementImportService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.io.InputStream;
import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api/bank-imports")
@Tag(name = "Statement import", description = "Bank statement files")
@RequiredArgsConstructor
public class StatementImportController {

    private final StatementImportService statementImportService;

    @PostMapping(consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    @Operation(summary = "Import a statement file",
            description = "Read while the request waits. Which bank it's from is read from the file. Its accounts are found "
                    + "by number, or created. Transactions an account already has are skipped. When the file doesn't say "
                    + "which account it is and several fit, nothing is saved and the answer lists them: send it again "
                    + "with accountId, or with newAccount. When it's from a bank TrackIt doesn't know, nothing is saved "
                    + "either and unknownBank is true: its columns have to be matched.")
    public ResponseEntity<StatementUploadResponseDTO> importStatement(
            @RequestParam("file") MultipartFile file,
            @RequestParam(required = false) UUID accountId,
            @RequestParam(defaultValue = "false") boolean newAccount,
            @RequestHeader("X-User-Id") UUID userId
    ) throws IOException {
        if (file.isEmpty()) throw new IllegalArgumentException("The file is empty");
        try (InputStream content = file.getInputStream()) {
            String filename = file.getOriginalFilename() == null ? "statement" : file.getOriginalFilename();
            return ResponseEntity.ok(statementImportService.importStatement(userId, filename, content.readAllBytes(), accountId, newAccount));
        }
    }

    @PostMapping(value = "/preview", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    @Operation(summary = "See what an import of any bank's file would do",
            description = "For a file TrackIt doesn't know. What each column is gets guessed from its name, or is as the user "
                    + "matched a file like it before. Send the file again with match, which has the choices made so far, and "
                    + "the rest is guessed. Nothing is saved.")
    public ResponseEntity<StatementPreviewResponseDTO> preview(
            @RequestParam("file") MultipartFile file,
            @RequestParam(required = false) UUID accountId,
            @RequestParam(required = false) String match,
            @RequestHeader("X-User-Id") UUID userId
    ) throws IOException {
        return ResponseEntity.ok(statementImportService.preview(userId, file.getBytes(), accountId, match));
    }

    @PostMapping(value = "/matched", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    @Operation(summary = "Import a file whose columns the user matched",
            description = "Into one of the user's accounts, or into a new one with a name and a currency. The match is "
                    + "remembered for files with the same names of columns.")
    public ResponseEntity<StatementImportResponseDTO> importMatched(
            @RequestParam("file") MultipartFile file,
            @RequestParam String match,
            @RequestParam(required = false) UUID accountId,
            @RequestParam(required = false) String accountName,
            @RequestParam(required = false) String currency,
            @RequestHeader("X-User-Id") UUID userId
    ) throws IOException {
        String filename = file.getOriginalFilename() == null ? "statement" : file.getOriginalFilename();
        return ResponseEntity.ok(statementImportService.importMatched(userId, filename, file.getBytes(), match, accountId, accountName, currency));
    }

    @GetMapping
    @Operation(summary = "Past statement imports, newest first, of one account or all")
    public ResponseEntity<List<StatementImportResponseDTO>> getImports(
            @RequestParam(required = false) UUID accountId,
            @RequestHeader("X-User-Id") UUID userId
    ) {
        return ResponseEntity.ok(statementImportService.getImports(userId, accountId));
    }

    @GetMapping("/{id}/issues")
    @Operation(summary = "Rows of an import that couldn't be read or don't fit with the others")
    public ResponseEntity<List<StatementIssueResponseDTO>> getIssues(
            @PathVariable UUID id,
            @RequestHeader("X-User-Id") UUID userId
    ) {
        return ResponseEntity.ok(statementImportService.getIssues(userId, id));
    }
}
