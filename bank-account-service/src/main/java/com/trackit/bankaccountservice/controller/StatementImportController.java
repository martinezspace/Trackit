package com.trackit.bankaccountservice.controller;

import com.trackit.bankaccountservice.dto.StatementImportResponseDTO;
import com.trackit.bankaccountservice.dto.StatementIssueResponseDTO;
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
                    + "with accountId, or with newAccount.")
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
