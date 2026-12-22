package com.monpetitatelier.controller;

import com.monpetitatelier.dto.response.CashJournalResponse;
import com.monpetitatelier.security.GarageAccessValidator;
import com.monpetitatelier.service.cash.CashArchive;
import com.monpetitatelier.service.cash.CashJournalService;
import lombok.RequiredArgsConstructor;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.time.LocalDate;
import java.util.UUID;

/** Journal des encaissements, réservé au gérant. Accessible même sans le module COMMERCIAL : il reste dû. */
@RestController
@RequestMapping("/garages/{garageId}/cash-journal")
@RequiredArgsConstructor
@PreAuthorize(GarageAccessValidator.OWNER_OF_GARAGE)
public class CashJournalController {

    private final CashJournalService cashJournalService;

    @GetMapping
    public CashJournalResponse overview(@PathVariable UUID garageId,
                                        @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
                                        @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to) {
        return cashJournalService.overview(garageId, from, to);
    }

    @PostMapping("/archives")
    public ResponseEntity<byte[]> archive(@PathVariable UUID garageId,
                                          @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
                                          @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to) {
        CashArchive archive = cashJournalService.archive(garageId, from, to);
        return ResponseEntity.ok()
                .header(HttpHeaders.CONTENT_DISPOSITION,
                        ContentDisposition.attachment().filename(archive.fileName()).build().toString())
                .contentType(MediaType.parseMediaType("application/zip"))
                .body(archive.content());
    }
}
