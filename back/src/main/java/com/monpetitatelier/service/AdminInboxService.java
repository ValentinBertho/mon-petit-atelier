package com.monpetitatelier.service;

import com.monpetitatelier.config.AdminInboxProperties;
import com.monpetitatelier.config.AppProperties;
import com.monpetitatelier.config.MailProperties;
import com.monpetitatelier.entity.AdminConversation;
import com.monpetitatelier.entity.AdminMessage;
import com.monpetitatelier.entity.Garage;
import com.monpetitatelier.entity.User;
import com.monpetitatelier.entity.WorkshopCreationRequest;
import com.monpetitatelier.entity.enums.AdminContactType;
import com.monpetitatelier.entity.enums.AdminMessageDirection;
import com.monpetitatelier.entity.enums.AdminMessageStatus;
import com.monpetitatelier.entity.enums.UserRole;
import com.monpetitatelier.exception.BadRequestException;
import com.monpetitatelier.exception.EmailSendException;
import com.monpetitatelier.exception.ResourceNotFoundException;
import com.monpetitatelier.repository.AdminConversationRepository;
import com.monpetitatelier.repository.AdminMessageRepository;
import com.monpetitatelier.repository.GarageRepository;
import com.monpetitatelier.repository.UserRepository;
import com.monpetitatelier.repository.WorkshopCreationRequestRepository;
import com.monpetitatelier.util.LogMask;
import jakarta.persistence.EntityManager;
import lombok.Builder;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.security.SecureRandom;
import java.time.LocalDateTime;
import java.util.*;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Messagerie de l'équipe Mon Petit Atelier : écrire par e-mail, depuis l'adresse de la
 * plateforme, à une demande d'atelier, un atelier inscrit ou un client, et ranger les réponses.
 *
 * <p>Chaque conversation a sa propre adresse de réponse ({@code r-<jeton>@<domaine de réponse>}) :
 * une réponse reçue par Resend est rangée dans la bonne conversation sans deviner. Une réponse
 * envoyée ailleurs (ou un e-mail spontané) est rattachée à la dernière conversation avec cet
 * expéditeur, sinon une nouvelle conversation est ouverte.</p>
 */
@Service
@RequiredArgsConstructor
@Slf4j
public class AdminInboxService {

    static final String REPLY_PREFIX = "r-";
    private static final int PREVIEW_LENGTH = 140;
    private static final int MAX_BODY_LENGTH = 50_000;
    private static final Pattern EMAIL_IN_BRACKETS = Pattern.compile("<([^<>\\s]+@[^<>\\s]+)>");
    private static final SecureRandom RANDOM = new SecureRandom();
    private static final char[] TOKEN_ALPHABET = "abcdefghijkmnpqrstuvwxyz23456789".toCharArray();

    private final AdminConversationRepository conversationRepository;
    private final AdminMessageRepository messageRepository;
    private final WorkshopCreationRequestRepository workshopRequestRepository;
    private final GarageRepository garageRepository;
    private final UserRepository userRepository;
    private final EntityManager entityManager;
    private final EmailService emailService;
    private final AdminInboxProperties inboxProperties;
    private final MailProperties mailProperties;
    private final AppProperties appProperties;

    @Value("${app.admin.notification-email:}")
    private String adminNotificationEmail;

    // ── Lecture ────────────────────────────────────────────────────────────────

    @Transactional(readOnly = true)
    public List<AdminConversation> list(String filter, String query) {
        String q = query == null ? "" : query.trim().toLowerCase(Locale.ROOT);
        return conversationRepository.findAllByRecent().stream()
                .filter(c -> switch (filter == null ? "inbox" : filter) {
                    case "unread" -> !c.isArchived() && c.getUnreadCount() > 0;
                    case "archived" -> c.isArchived();
                    case "all" -> true;
                    default -> !c.isArchived();
                })
                .filter(c -> q.isEmpty()
                        || contains(c.getSubject(), q) || contains(c.getContactEmail(), q)
                        || contains(c.getContactName(), q) || contains(c.getLastMessagePreview(), q))
                .toList();
    }

    @Transactional(readOnly = true)
    public List<AdminConversation> findForContact(String email, UUID workshopRequestId, UUID garageId) {
        if (workshopRequestId != null) {
            return conversationRepository.findByWorkshopRequestIdOrderByLastMessageAtDesc(workshopRequestId);
        }
        if (garageId != null) {
            return conversationRepository.findByGarageIdOrderByLastMessageAtDesc(garageId);
        }
        if (email != null && !email.isBlank()) {
            return conversationRepository.findByContactEmailIgnoreCaseOrderByLastMessageAtDesc(email.trim());
        }
        return List.of();
    }

    @Transactional
    public AdminConversation open(UUID id) {
        AdminConversation conversation = get(id);
        if (conversation.getUnreadCount() > 0) {
            conversation.setUnreadCount(0);
            conversationRepository.save(conversation);
        }
        return conversation;
    }

    @Transactional(readOnly = true)
    public List<AdminMessage> messages(UUID conversationId) {
        return messageRepository.findByConversationIdOrderByCreatedAtAsc(conversationId);
    }

    @Transactional(readOnly = true)
    public long unreadCount() {
        return conversationRepository.countUnread();
    }

    /** Vrai si les réponses arrivent dans la messagerie (domaine de réponse et webhook réglés). */
    public boolean receivingEnabled() {
        return !isBlank(inboxProperties.getReplyDomain()) && !isBlank(inboxProperties.getWebhookSecret());
    }

    public String fromAddress() {
        return !isBlank(inboxProperties.getFrom()) ? inboxProperties.getFrom().trim()
                : (mailProperties.getFrom() != null ? mailProperties.getFrom().trim() : "");
    }

    public String replyAddress(AdminConversation conversation) {
        if (isBlank(inboxProperties.getReplyDomain())) {
            return fromAddress();
        }
        return REPLY_PREFIX + conversation.getReplyToken() + "@" + inboxProperties.getReplyDomain().trim().toLowerCase(Locale.ROOT);
    }

    // ── Écriture ───────────────────────────────────────────────────────────────

    /** Les champs d'une nouvelle conversation, tels que le formulaire les envoie. */
    @Builder
    public record NewConversation(AdminContactType contactType, String email, String name,
                                  UUID workshopRequestId, UUID garageId, UUID userId,
                                  String subject, String body) {
    }

    /**
     * Ouvre une conversation et envoie le premier message. Le destinataire est relu depuis la
     * fiche liée (demande, atelier, compte) quand il y en a une, jamais pris tel quel du formulaire.
     */
    @Transactional(noRollbackFor = EmailSendException.class)
    public AdminConversation start(NewConversation request, User author) {
        if (isBlank(request.subject()) || isBlank(request.body())) {
            throw new BadRequestException("Objet et message sont obligatoires.");
        }
        AdminConversation conversation = AdminConversation.builder()
                .subject(truncate(request.subject().trim(), 200))
                .replyToken(newToken())
                .build();
        resolveContact(conversation, request);
        conversation = conversationRepository.save(conversation);
        sendMessage(conversation, request.body(), author, true);
        return conversation;
    }

    /** Répond dans une conversation existante. Un message en échec reste visible, marqué « non envoyé ». */
    @Transactional(noRollbackFor = EmailSendException.class)
    public AdminMessage reply(UUID conversationId, String body, User author) {
        if (isBlank(body)) {
            throw new BadRequestException("Le message est vide.");
        }
        return sendMessage(get(conversationId), body, author, false);
    }

    @Transactional
    public AdminConversation setArchived(UUID id, boolean archived) {
        AdminConversation conversation = get(id);
        conversation.setArchived(archived);
        if (archived) {
            conversation.setUnreadCount(0);
        }
        return conversationRepository.save(conversation);
    }

    @Transactional
    public AdminConversation markUnread(UUID id) {
        AdminConversation conversation = get(id);
        conversation.setUnreadCount(Math.max(1, conversation.getUnreadCount()));
        return conversationRepository.save(conversation);
    }

    /** Suppression définitive (demande d'effacement d'une personne, par exemple). */
    @Transactional
    public void delete(UUID id) {
        AdminConversation conversation = get(id);
        messageRepository.deleteAll(messageRepository.findByConversationIdOrderByCreatedAtAsc(id));
        conversationRepository.delete(conversation);
    }

    private AdminMessage sendMessage(AdminConversation conversation, String rawBody, User author, boolean first) {
        String body = truncate(rawBody.strip(), MAX_BODY_LENGTH);
        String authorName = author != null && !isBlank(author.getFirstName()) ? author.getFirstName().trim() : null;
        String subject = first ? conversation.getSubject() : "Re: " + conversation.getSubject();

        AdminMessage message = AdminMessage.builder()
                .conversation(conversation)
                .direction(AdminMessageDirection.OUTBOUND)
                .status(AdminMessageStatus.SENT)
                .fromEmail(fromAddress())
                .fromName(inboxProperties.getFromName())
                .toEmail(conversation.getContactEmail())
                .subject(subject)
                .body(body)
                .sentByName(authorName)
                .build();
        try {
            String providerId = emailService.sendDirect(fromAddress(), inboxProperties.getFromName(),
                    replyAddress(conversation), conversation.getContactEmail(), subject,
                    renderOutgoing(conversation, body, authorName), null);
            message.setProviderMessageId(providerId);
        } catch (EmailSendException e) {
            message.setStatus(AdminMessageStatus.FAILED);
            message.setErrorMessage(truncate(e.getMessage(), 500));
            log.warn("[INBOX] Message non envoyé à {} : {}", LogMask.email(conversation.getContactEmail()), e.getMessage());
        }
        message = messageRepository.save(message);
        touch(conversation, message);
        conversationRepository.save(conversation);
        return message;
    }

    String renderOutgoing(AdminConversation conversation, String body, String authorName) {
        String text = EmailService.esc(body).replace("\r\n", "\n");
        StringBuilder html = new StringBuilder();
        for (String paragraph : text.split("\n\\s*\n")) {
            html.append("<p style=\"margin:0 0 14px;\">").append(paragraph.strip().replace("\n", "<br>")).append("</p>");
        }
        String signature = (authorName != null ? EmailService.esc(authorName) + "<br>" : "")
                + "L'équipe Mon Petit Atelier<br>"
                + "<a href=\"" + appProperties.getUrl() + "\" style=\"color:#E8531A;\">"
                + appProperties.getUrl().replaceFirst("^https?://", "") + "</a>";
        String content = html
                + "<p style=\"margin:20px 0 0;color:#6B7280;\">" + signature + "</p>"
                + "<p style=\"margin-top:24px;font-size:12px;color:#9CA3AF;\">Répondez simplement à cet e-mail : votre réponse nous parvient directement.</p>";
        return emailService.renderLayout(conversation.getSubject(), firstLine(body), content);
    }

    private void resolveContact(AdminConversation conversation, NewConversation request) {
        if (request.workshopRequestId() != null) {
            WorkshopCreationRequest wr = workshopRequestRepository.findById(request.workshopRequestId())
                    .orElseThrow(() -> new ResourceNotFoundException("WorkshopCreationRequest", "id", request.workshopRequestId()));
            conversation.setContactType(AdminContactType.WORKSHOP_REQUEST);
            conversation.setWorkshopRequestId(wr.getId());
            conversation.setContactEmail(wr.getEmail().trim());
            conversation.setContactName(truncate(join(wr.getContactFirstName(), wr.getContactLastName())
                    + " · " + wr.getWorkshopName(), 200));
            return;
        }
        if (request.garageId() != null) {
            Garage garage = garageRepository.findById(request.garageId())
                    .orElseThrow(() -> new ResourceNotFoundException("Garage", "id", request.garageId()));
            Optional<User> owner = userRepository.findByGarageIdAndRole(garage.getId(), UserRole.GARAGE_OWNER)
                    .stream().findFirst();
            String email = !isBlank(request.email()) ? request.email().trim()
                    : owner.map(User::getEmail).orElse(garage.getEmail());
            if (isBlank(email)) {
                throw new BadRequestException("Cet atelier n'a pas d'adresse e-mail.");
            }
            conversation.setContactType(AdminContactType.GARAGE);
            conversation.setGarageId(garage.getId());
            conversation.setUserId(owner.filter(u -> u.getEmail().equalsIgnoreCase(email)).map(User::getId).orElse(null));
            conversation.setContactEmail(email);
            conversation.setContactName(truncate(owner.map(u -> join(u.getFirstName(), u.getLastName()) + " · ").orElse("")
                    + garage.getName(), 200));
            return;
        }
        if (request.userId() != null) {
            User user = userRepository.findById(request.userId())
                    .orElseThrow(() -> new ResourceNotFoundException("User", "id", request.userId()));
            conversation.setContactType(user.getRole() == UserRole.CLIENT ? AdminContactType.CLIENT : AdminContactType.GARAGE);
            conversation.setUserId(user.getId());
            conversation.setGarageId(user.getGarage() != null ? user.getGarage().getId() : null);
            conversation.setContactEmail(user.getEmail());
            conversation.setContactName(truncate(join(user.getFirstName(), user.getLastName()), 200));
            return;
        }
        String email = request.email() == null ? "" : request.email().trim();
        if (!email.matches("^[^@\\s]+@[^@\\s]+\\.[^@\\s]+$") || email.length() > 180) {
            throw new BadRequestException("Adresse e-mail invalide.");
        }
        conversation.setContactType(request.contactType() != null ? request.contactType() : AdminContactType.OTHER);
        conversation.setContactEmail(email);
        conversation.setContactName(isBlank(request.name()) ? null : truncate(request.name().trim(), 200));
    }

    // ── Recherche de destinataires ─────────────────────────────────────────────

    /** Une personne ou un atelier à qui écrire, proposé dans « Nouveau message ». */
    public record ContactSuggestion(AdminContactType type, String label, String detail, String email,
                                    UUID workshopRequestId, UUID garageId, UUID userId) {
    }

    @Transactional(readOnly = true)
    public List<ContactSuggestion> searchContacts(String query) {
        String q = query == null ? "" : query.trim().toLowerCase(Locale.ROOT);
        if (q.length() < 2) {
            return List.of();
        }
        String like = "%" + q.replace("%", "").replace("_", "") + "%";
        List<ContactSuggestion> out = new ArrayList<>();

        entityManager.createQuery("SELECT w FROM WorkshopCreationRequest w WHERE LOWER(w.workshopName) LIKE :q "
                        + "OR LOWER(w.email) LIKE :q OR LOWER(w.contactLastName) LIKE :q OR LOWER(w.contactFirstName) LIKE :q "
                        + "ORDER BY w.createdAt DESC", WorkshopCreationRequest.class)
                .setParameter("q", like).setMaxResults(8).getResultList()
                .forEach(w -> out.add(new ContactSuggestion(AdminContactType.WORKSHOP_REQUEST,
                        w.getWorkshopName(), join(w.getContactFirstName(), w.getContactLastName())
                        + " · demande " + statusLabel(w), w.getEmail(), w.getId(), null, null)));

        entityManager.createQuery("SELECT g FROM Garage g WHERE g.demo = false AND (LOWER(g.name) LIKE :q "
                        + "OR LOWER(g.email) LIKE :q OR LOWER(g.city) LIKE :q) ORDER BY g.name", Garage.class)
                .setParameter("q", like).setMaxResults(8).getResultList()
                .forEach(g -> {
                    String email = userRepository.findByGarageIdAndRole(g.getId(), UserRole.GARAGE_OWNER).stream()
                            .findFirst().map(User::getEmail).orElse(g.getEmail());
                    if (!isBlank(email)) {
                        out.add(new ContactSuggestion(AdminContactType.GARAGE, g.getName(),
                                "Atelier" + (isBlank(g.getCity()) ? "" : " · " + g.getCity()), email, null, g.getId(), null));
                    }
                });

        entityManager.createQuery("SELECT u FROM User u WHERE u.role IN :roles AND (LOWER(u.email) LIKE :q "
                        + "OR LOWER(u.lastName) LIKE :q OR LOWER(u.firstName) LIKE :q) ORDER BY u.lastName", User.class)
                .setParameter("q", like)
                .setParameter("roles", List.of(UserRole.CLIENT, UserRole.GARAGE_OWNER, UserRole.MECHANIC))
                .setMaxResults(10).getResultList().stream()
                .filter(u -> !u.getEmail().endsWith(".invalid"))
                .forEach(u -> out.add(new ContactSuggestion(
                        u.getRole() == UserRole.CLIENT ? AdminContactType.CLIENT : AdminContactType.GARAGE,
                        join(u.getFirstName(), u.getLastName()),
                        roleLabel(u.getRole()) + (u.getGarage() != null ? " · " + u.getGarage().getName() : ""),
                        u.getEmail(), null, null, u.getId())));
        return out;
    }

    private static String statusLabel(WorkshopCreationRequest w) {
        if (w.getStatus() == null) return "";
        return switch (w.getStatus()) {
            case PENDING -> "en attente";
            case APPROVED -> "validée";
            case REJECTED -> "refusée";
            default -> w.getStatus().name().toLowerCase(Locale.ROOT);
        };
    }

    private static String roleLabel(UserRole role) {
        return switch (role) {
            case CLIENT -> "Client";
            case GARAGE_OWNER -> "Gérant";
            case MECHANIC -> "Mécanicien";
            default -> role.name();
        };
    }

    // ── Réception ──────────────────────────────────────────────────────────────

    /** Un e-mail reçu, tel que Resend le décrit. */
    @Builder
    public record InboundEmail(String providerId, String from, List<String> recipients, String subject,
                               String text, String html, List<String> attachmentNames) {
    }

    /**
     * Range un e-mail reçu. Renvoie la conversation, ou vide si l'e-mail est ignoré (déjà reçu,
     * ou envoyé par la plateforme elle-même : une boucle d'e-mails est impossible).
     */
    @Transactional
    public Optional<AdminConversation> receive(InboundEmail email) {
        if (email.providerId() != null && messageRepository.existsByProviderMessageId(email.providerId())) {
            return Optional.empty();
        }
        String fromEmail = extractAddress(email.from());
        if (isBlank(fromEmail)) {
            log.warn("[INBOX] E-mail reçu sans expéditeur lisible, ignoré");
            return Optional.empty();
        }
        if (isOwnAddress(fromEmail)) {
            log.info("[INBOX] E-mail venant de la plateforme elle-même, ignoré");
            return Optional.empty();
        }

        AdminConversation conversation = findByRecipients(email.recipients())
                .or(() -> conversationRepository.findByContactEmailIgnoreCaseOrderByLastMessageAtDesc(fromEmail)
                        .stream().findFirst())
                .orElseGet(() -> newInboundConversation(fromEmail, extractName(email.from()), email.subject()));

        String body = cleanBody(!isBlank(email.text()) ? email.text() : htmlToText(email.html()));
        if (isBlank(body)) {
            body = "(message vide)";
        }
        AdminMessage message = messageRepository.save(AdminMessage.builder()
                .conversation(conversation)
                .direction(AdminMessageDirection.INBOUND)
                .status(AdminMessageStatus.RECEIVED)
                .fromEmail(fromEmail)
                .fromName(truncate(extractName(email.from()), 200))
                .toEmail(email.recipients() == null || email.recipients().isEmpty() ? null : truncate(email.recipients().get(0), 180))
                .subject(truncate(email.subject(), 200))
                .body(truncate(body, MAX_BODY_LENGTH))
                .attachmentNames(email.attachmentNames() == null || email.attachmentNames().isEmpty() ? null
                        : truncate(String.join(", ", email.attachmentNames()), 1000))
                .providerMessageId(email.providerId())
                .build());

        if (isBlank(conversation.getContactName()) && !isBlank(message.getFromName())) {
            conversation.setContactName(message.getFromName());
        }
        touch(conversation, message);
        conversation.setUnreadCount(conversation.getUnreadCount() + 1);
        conversation.setArchived(false);
        conversationRepository.save(conversation);
        notifyTeam(conversation, message);
        return Optional.of(conversation);
    }

    private Optional<AdminConversation> findByRecipients(List<String> recipients) {
        if (recipients == null || isBlank(inboxProperties.getReplyDomain())) {
            return Optional.empty();
        }
        String domain = "@" + inboxProperties.getReplyDomain().trim().toLowerCase(Locale.ROOT);
        for (String recipient : recipients) {
            String address = extractAddress(recipient);
            if (address != null && address.endsWith(domain) && address.startsWith(REPLY_PREFIX)) {
                String token = address.substring(REPLY_PREFIX.length(), address.length() - domain.length());
                Optional<AdminConversation> found = conversationRepository.findByReplyToken(token);
                if (found.isPresent()) {
                    return found;
                }
            }
        }
        return Optional.empty();
    }

    private AdminConversation newInboundConversation(String fromEmail, String fromName, String subject) {
        AdminConversation conversation = AdminConversation.builder()
                .subject(truncate(isBlank(subject) ? "(sans objet)" : subject.replaceFirst("(?i)^(re|tr|fwd?)\\s*:\\s*", "").trim(), 200))
                .contactEmail(truncate(fromEmail, 180))
                .contactName(truncate(fromName, 200))
                .contactType(AdminContactType.OTHER)
                .replyToken(newToken())
                .build();
        // Rattache à la fiche connue de cette adresse, pour que l'écran l'ouvre en un clic.
        workshopRequestRepository.findAll().stream()
                .filter(w -> fromEmail.equalsIgnoreCase(w.getEmail() == null ? "" : w.getEmail().trim()))
                .max(Comparator.comparing(WorkshopCreationRequest::getCreatedAt))
                .ifPresentOrElse(w -> {
                    conversation.setContactType(AdminContactType.WORKSHOP_REQUEST);
                    conversation.setWorkshopRequestId(w.getId());
                }, () -> userRepository.findByEmailIgnoreCase(fromEmail).ifPresent(u -> {
                    conversation.setContactType(u.getRole() == UserRole.CLIENT ? AdminContactType.CLIENT
                            : u.getRole() == UserRole.ADMIN ? AdminContactType.OTHER : AdminContactType.GARAGE);
                    conversation.setUserId(u.getId());
                    conversation.setGarageId(u.getGarage() != null ? u.getGarage().getId() : null);
                    if (isBlank(conversation.getContactName())) {
                        conversation.setContactName(truncate(join(u.getFirstName(), u.getLastName()), 200));
                    }
                }));
        return conversationRepository.save(conversation);
    }

    /** Prévient l'équipe par e-mail qu'une réponse attend, sans jamais écrire au domaine de réponse. */
    private void notifyTeam(AdminConversation conversation, AdminMessage message) {
        String to = adminNotificationEmail == null ? "" : adminNotificationEmail.trim();
        if (to.isEmpty() || isOwnAddress(to)) {
            return;
        }
        try {
            String who = !isBlank(conversation.getContactName()) ? conversation.getContactName() : conversation.getContactEmail();
            String link = appProperties.getUrl() + "/admin/messagerie/" + conversation.getId();
            String content = "<p>Nouveau message de <strong>" + EmailService.esc(who) + "</strong> ("
                    + EmailService.esc(conversation.getContactEmail()) + ").</p>"
                    + "<p><strong>Objet :</strong> " + EmailService.esc(conversation.getSubject()) + "</p>"
                    + "<p style=\"color:#6B7280;font-style:italic;\">« " + EmailService.esc(preview(message.getBody())) + " »</p>"
                    + "<div class=\"btn-wrapper\"><a href=\"" + link + "\" class=\"btn\" target=\"_blank\">Lire et répondre</a></div>";
            emailService.sendEmail(to, "Nouveau message : " + who,
                    emailService.renderLayout("Nouveau message", "Un contact vous a répondu", content));
        } catch (Exception e) {
            log.warn("[INBOX] Alerte de nouveau message non envoyée : {}", e.getMessage());
        }
    }

    private boolean isOwnAddress(String address) {
        String a = address.toLowerCase(Locale.ROOT);
        if (a.equalsIgnoreCase(fromAddress())
                || (mailProperties.getFrom() != null && a.equalsIgnoreCase(mailProperties.getFrom().trim()))) {
            return true;
        }
        return !isBlank(inboxProperties.getReplyDomain())
                && a.endsWith("@" + inboxProperties.getReplyDomain().trim().toLowerCase(Locale.ROOT));
    }

    // ── Outils texte ──────────────────────────────────────────────────────────

    private static final Pattern QUOTE_HEADER = Pattern.compile(
            "(?m)^\\s*(Le |On ).{0,200}?(a\\s+écrit|wrote)\\s*:\\s*$", Pattern.DOTALL);
    private static final Pattern ORIGINAL_MESSAGE = Pattern.compile(
            "(?m)^\\s*(-{2,}\\s*(Original Message|Message d'origine|Message original)\\s*-{2,}|_{10,}\\s*$|De\\s*:\\s.+@.+$|From\\s*:\\s.+@.+$)");

    /** Retire la citation du message précédent qu'ajoutent les messageries. */
    static String cleanBody(String text) {
        if (text == null) {
            return "";
        }
        String t = text.replace("\r\n", "\n").replace('\u00A0', ' ');
        int cut = t.length();
        Matcher m = QUOTE_HEADER.matcher(t);
        if (m.find()) {
            cut = Math.min(cut, m.start());
        }
        Matcher o = ORIGINAL_MESSAGE.matcher(t);
        if (o.find()) {
            cut = Math.min(cut, o.start());
        }
        String kept = cut > 0 ? t.substring(0, cut) : t;
        // Lignes citées restantes (« > … ») en fin de message.
        String[] lines = kept.split("\n", -1);
        int end = lines.length;
        while (end > 0 && (lines[end - 1].isBlank() || lines[end - 1].startsWith(">"))) {
            end--;
        }
        String result = String.join("\n", Arrays.copyOf(lines, end)).strip();
        return result.isEmpty() ? t.strip() : result.replaceAll("\n{3,}", "\n\n");
    }

    static String htmlToText(String html) {
        if (html == null) {
            return "";
        }
        String t = html
                .replaceAll("(?is)<(script|style|head)[^>]*>.*?</\\1>", "")
                .replaceAll("(?i)<br\\s*/?>", "\n")
                .replaceAll("(?i)</(p|div|li|tr|h[1-6]|blockquote)>", "\n")
                .replaceAll("(?is)<blockquote.*", "") // la citation est toujours en fin de message
                .replaceAll("<[^>]+>", "");
        return t.replace("&nbsp;", " ").replace("&lt;", "<").replace("&gt;", ">")
                .replace("&quot;", "\"").replace("&#39;", "'").replace("&apos;", "'").replace("&amp;", "&")
                .replaceAll("[ \\t]+\n", "\n").replaceAll("\n{3,}", "\n\n").strip();
    }

    static String extractAddress(String from) {
        if (from == null) {
            return null;
        }
        Matcher m = EMAIL_IN_BRACKETS.matcher(from);
        String address = m.find() ? m.group(1) : from.trim();
        return address.contains("@") ? address.toLowerCase(Locale.ROOT) : null;
    }

    static String extractName(String from) {
        if (from == null || !from.contains("<")) {
            return null;
        }
        String name = from.substring(0, from.indexOf('<')).trim().replaceAll("^\"|\"$", "").trim();
        return name.isEmpty() ? null : name;
    }

    private void touch(AdminConversation conversation, AdminMessage message) {
        conversation.setLastMessageAt(LocalDateTime.now());
        conversation.setLastMessagePreview(preview(message.getBody()));
        conversation.setLastMessageDirection(message.getDirection());
    }

    private static String preview(String body) {
        String flat = body == null ? "" : body.replaceAll("\\s+", " ").trim();
        return flat.length() > PREVIEW_LENGTH ? flat.substring(0, PREVIEW_LENGTH - 1) + "…" : flat;
    }

    private static String firstLine(String body) {
        return preview(body.lines().filter(l -> !l.isBlank()).findFirst().orElse(""));
    }

    private AdminConversation get(UUID id) {
        return conversationRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Conversation", "id", id));
    }

    private static String newToken() {
        char[] out = new char[16];
        for (int i = 0; i < out.length; i++) {
            out[i] = TOKEN_ALPHABET[RANDOM.nextInt(TOKEN_ALPHABET.length)];
        }
        return new String(out);
    }

    private static boolean contains(String value, String q) {
        return value != null && value.toLowerCase(Locale.ROOT).contains(q);
    }

    private static String join(String first, String last) {
        return ((first == null ? "" : first.trim()) + " " + (last == null ? "" : last.trim())).trim();
    }

    private static String truncate(String value, int max) {
        if (value == null) return null;
        return value.length() > max ? value.substring(0, max) : value;
    }

    private static boolean isBlank(String value) {
        return value == null || value.isBlank();
    }
}
