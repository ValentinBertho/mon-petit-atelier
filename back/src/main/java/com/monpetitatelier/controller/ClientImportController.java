package com.monpetitatelier.controller;

import com.monpetitatelier.dto.response.ClientImportPreviewResponse;
import com.monpetitatelier.dto.response.ClientImportResponse;
import com.monpetitatelier.security.GarageAccessValidator;
import com.monpetitatelier.service.clientimport.ClientImportService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.util.List;
import java.util.UUID;

/**
 * Import d'un fichier de clients et véhicules, réservé au gérant. Le fichier est envoyé une première
 * fois pour relecture, puis une seconde pour l'import : il n'est jamais gardé sur le serveur.
 *
 * <p>{@code fields} donne le contenu de chaque colonne, séparé par des virgules et dans l'ordre du
 * fichier (« LAST_NAME,,PHONE » ignore la deuxième). Absent : les colonnes sont reconnues d'office.
 */
@RestController
@RequestMapping("/garages/{garageId}/client-imports")
@RequiredArgsConstructor
@PreAuthorize(GarageAccessValidator.OWNER_OF_GARAGE)
public class ClientImportController {

    private final ClientImportService clientImportService;

    @GetMapping
    public List<ClientImportResponse> list(@PathVariable UUID garageId) {
        return clientImportService.list(garageId);
    }

    @PostMapping("/preview")
    public ClientImportPreviewResponse preview(@PathVariable UUID garageId, @RequestParam MultipartFile file,
                                               @RequestParam(required = false) String fields) throws IOException {
        return clientImportService.preview(garageId, file.getBytes(), fields);
    }

    @PostMapping
    public ResponseEntity<ClientImportResponse> run(@PathVariable UUID garageId, @RequestParam MultipartFile file,
                                                    @RequestParam(required = false) String fields) throws IOException {
        return ResponseEntity.status(HttpStatus.CREATED).body(clientImportService.run(garageId, file.getBytes(), fields));
    }

    @PostMapping("/{id}/cancel")
    public ClientImportResponse.Cancellation cancel(@PathVariable UUID garageId, @PathVariable UUID id) {
        return clientImportService.cancel(garageId, id);
    }
}
