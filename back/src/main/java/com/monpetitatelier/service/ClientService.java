package com.monpetitatelier.service;

import com.monpetitatelier.util.LogMask;
import com.monpetitatelier.entity.Client;
import com.monpetitatelier.entity.Garage;
import com.monpetitatelier.entity.User;
import com.monpetitatelier.entity.enums.MagicLinkType;
import com.monpetitatelier.entity.enums.UserRole;
import com.monpetitatelier.exception.ConflictException;
import com.monpetitatelier.exception.ResourceNotFoundException;
import com.monpetitatelier.repository.ClientRepository;
import com.monpetitatelier.repository.GarageRepository;
import com.monpetitatelier.repository.UserRepository;
import com.monpetitatelier.util.AuditAction;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Service
@RequiredArgsConstructor
@Slf4j
public class ClientService {

    private final ClientRepository clientRepository;
    private final GarageRepository garageRepository;
    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;
    private final AuthService authService;
    private final MagicLinkService magicLinkService;
    private final EmailService emailService;
    private final AuditLogService auditLogService;

    public record ClientCreationResult(Client client, boolean wasExisting) {}

    @Transactional
    public ClientCreationResult createClient(UUID garageId, Client client) {
        return createClient(garageId, client, true);
    }

    /**
     * @param sendWelcomeEmail faux pour la réservation en ligne : l'e-mail de réservation porte déjà
     *                         le lien d'accès à l'espace client, un « Bienvenue » en plus ferait doublon.
     */
    @Transactional
    public ClientCreationResult createClient(UUID garageId, Client client, boolean sendWelcomeEmail) {

        log.info("Client creation for {}", LogMask.email(client.getEmail()));

        Garage garage = garageRepository.findById(garageId)
                .orElseThrow(() -> new ResourceNotFoundException("Garage", "id", garageId));

        String email = client.getEmail();

        // Déjà connu de cet atelier (fiche active ou archivée) : on renvoie sa fiche.
        if (email != null && !email.isBlank()) {
            Optional<Client> inGarage = clientRepository
                    .findAllByGarageIdAndEmailIgnoreCase(garageId, email.trim()).stream().findFirst();
            if (inGarage.isPresent()) {
                return new ClientCreationResult(inGarage.get(), true);
            }
        }

        // Nouvelle fiche pour cet atelier, même si la personne est cliente d'un autre atelier : les
        // fiches ne se partagent pas (notes, coordonnées, archivage). Seul le compte portail est
        // commun, pour que la personne retrouve tous ses ateliers au même endroit.
        client.getGarages().add(garage);
        Client saved = clientRepository.save(client);
        boolean joinedExistingAccount = false;
        if (email != null && !email.isBlank()) {
            joinedExistingAccount = createUserAccountForClient(saved, sendWelcomeEmail);
        }
        auditLogService.logCurrentUser(garageId, AuditAction.CLIENT_CREATED, AuditAction.ENTITY_CLIENT,
                saved.getId().toString(),
                String.format("Client créé%s — garage=%s",
                        email == null || email.isBlank() ? " sans e-mail"
                                : joinedExistingAccount ? ", compte portail existant" : " avec compte portail",
                        garageId));
        return new ClientCreationResult(saved, false);
    }

    /** Relie la fiche au compte portail de cet e-mail, ou le crée. Renvoie vrai si le compte existait. */
    private boolean createUserAccountForClient(Client client, boolean sendWelcomeEmail) {
        Optional<User> existingUser = userRepository.findByEmail(client.getEmail());
        if (existingUser.isPresent()) {
            client.setUser(existingUser.get());
            clientRepository.save(client);
            return true;
        }
        User newUser = User.builder()
                .email(client.getEmail())
                .password(passwordEncoder.encode(UUID.randomUUID().toString()))
                .firstName(client.getFirstName())
                .lastName(client.getLastName())
                .phone(client.getPhone())
                .role(UserRole.CLIENT)
                .enabled(true)
                .build();
        User savedUser = userRepository.save(newUser);
        client.setUser(savedUser);
        clientRepository.save(client);

        log.info("[CLIENT] Client created {}", LogMask.email(client.getEmail()));
        if (!sendWelcomeEmail) return false;

        try {
            Garage garage = client.getGarages().stream().findFirst().orElse(null);
            String garageName = garage != null ? garage.getName() : "votre garage";
            String magicLinkUrl = magicLinkService.createMagicLink(
                    MagicLinkType.WELCOME, client.getId(), client, garage, 48);
            emailService.sendClientWelcomeEmail(client.getEmail(), client.getFirstName(), garageName, magicLinkUrl);
        } catch (Exception ex) {
            log.error("[CLIENT] Failed to send welcome email for {}", LogMask.email(client.getEmail()), ex);
        }
        return false;
    }

    public Client getClientById(UUID id, UUID garageId) {
        return clientRepository.findByIdAndGarageId(id, garageId)
                .orElseThrow(() -> new ResourceNotFoundException("Client", "id", id));
    }

    public Page<Client> getClients(UUID garageId, Pageable pageable) {
        return clientRepository.findByGarageId(garageId, pageable);
    }

    public List<Client> searchClients(UUID garageId, String query) {
        return clientRepository.searchByMultipleFields(garageId, query);
    }

    @Transactional
    public Client updateClient(UUID id, UUID garageId, Client updates) {
        Client client = getClientById(id, garageId);
        // On journalise les champs touchés, jamais leur contenu : audit_logs n'est pas chiffré au
        // repos et survit à l'anonymisation RGPD du client.
        List<String> changed = new java.util.ArrayList<>();

        if (updates.getFirstName() != null) {
            track(changed, "prénom", client.getFirstName(), updates.getFirstName());
            client.setFirstName(updates.getFirstName());
        }
        if (updates.getLastName() != null) {
            track(changed, "nom", client.getLastName(), updates.getLastName());
            client.setLastName(updates.getLastName());
        }
        if (updates.getEmail() != null) {
            String email = updates.getEmail();
            if (!email.isBlank()) {
                boolean takenInGarage = clientRepository.findAllByGarageIdAndEmailIgnoreCase(garageId, email.trim())
                        .stream().anyMatch(other -> !other.getId().equals(client.getId()));
                if (takenInGarage) {
                    throw new ConflictException("Un client avec cet email existe déjà dans ce garage.");
                }
            }
            track(changed, "e-mail", client.getEmail(), email);
            client.setEmail(email);
        }
        if (updates.getPhone() != null) {
            track(changed, "téléphone", client.getPhone(), updates.getPhone());
            client.setPhone(updates.getPhone());
        }
        if (updates.getAddressLine1() != null) {
            track(changed, "adresse", client.getAddressLine1(), updates.getAddressLine1());
            client.setAddressLine1(updates.getAddressLine1());
        }
        if (updates.getZipCode() != null) {
            track(changed, "code postal", client.getZipCode(), updates.getZipCode());
            client.setZipCode(updates.getZipCode());
        }
        if (updates.getCity() != null) {
            track(changed, "ville", client.getCity(), updates.getCity());
            client.setCity(updates.getCity());
        }
        if (updates.getCompanyName() != null) {
            String value = updates.getCompanyName().isBlank() ? null : updates.getCompanyName();
            track(changed, "raison sociale", client.getCompanyName(), value);
            client.setCompanyName(value);
        }
        if (updates.getSiren() != null) {
            String value = updates.getSiren().isBlank() ? null : updates.getSiren();
            track(changed, "SIREN", client.getSiren(), value);
            client.setSiren(value);
        }
        if (updates.getVatNumber() != null) {
            String value = updates.getVatNumber().isBlank() ? null : updates.getVatNumber();
            track(changed, "n° de TVA", client.getVatNumber(), value);
            client.setVatNumber(value);
        }
        if (updates.getNotes() != null) {
            track(changed, "notes", client.getNotes(), updates.getNotes());
            client.setNotes(updates.getNotes());
        }
        if (client.isEmailOptOut() != updates.isEmailOptOut()) {
            changed.add(updates.isEmailOptOut() ? "désinscription e-mail activée" : "désinscription e-mail levée");
        }
        client.setEmailOptOut(updates.isEmailOptOut());

        Client saved = clientRepository.save(client);
        if (!changed.isEmpty()) {
            auditLogService.logCurrentUser(garageId, AuditAction.CLIENT_UPDATED, AuditAction.ENTITY_CLIENT,
                    saved.getId().toString(),
                    String.format("Fiche client modifiée (%s) — garage=%s",
                            String.join(", ", changed), garageId));
        }
        return saved;
    }

    /** Note le nom du champ si la valeur change réellement. */
    private static void track(List<String> changed, String field, String before, String after) {
        if (!java.util.Objects.equals(before, after)) {
            changed.add(field);
        }
    }

    public java.util.Optional<Client> findByEmailAndGarageId(String email, UUID garageId) {
        return clientRepository.findByGarageId(garageId).stream()
                .filter(c -> email.equalsIgnoreCase(c.getEmail()))
                .findFirst();
    }

    @Transactional
    public Client archiveClient(UUID id, UUID garageId) {
        Client client = getClientById(id, garageId);
        Garage garage = garageRepository.findById(garageId)
                .orElseThrow(() -> new ResourceNotFoundException("Garage", "id", garageId));
        client.getArchivedByGarages().add(garage);
        Client saved = clientRepository.save(client);
        auditLogService.logCurrentUser(garageId, AuditAction.CLIENT_ARCHIVED, AuditAction.ENTITY_CLIENT,
                saved.getId().toString(), String.format("Client archivé — garage=%s", garageId));
        return saved;
    }

    @Transactional
    public Client restoreClient(UUID id, UUID garageId) {
        // Use findByIdAndGarageId since the client IS in this garage but archived
        Client client = clientRepository.findByIdAndGarageId(id, garageId)
                .orElseThrow(() -> new ResourceNotFoundException("Client", "id", id));
        Garage garage = garageRepository.findById(garageId)
                .orElseThrow(() -> new ResourceNotFoundException("Garage", "id", garageId));
        client.getArchivedByGarages().remove(garage);
        Client saved = clientRepository.save(client);
        auditLogService.logCurrentUser(garageId, AuditAction.CLIENT_RESTORED, AuditAction.ENTITY_CLIENT,
                saved.getId().toString(), String.format("Client désarchivé — garage=%s", garageId));
        return saved;
    }

    public List<Client> getArchivedClients(UUID garageId) {
        return clientRepository.findArchivedByGarageId(garageId);
    }

}
