package com.monpetitatelier.service.admin;

import com.monpetitatelier.config.AppProperties;
import com.monpetitatelier.entity.*;
import com.monpetitatelier.entity.enums.UserRole;
import com.monpetitatelier.exception.BadRequestException;
import com.monpetitatelier.exception.ResourceNotFoundException;
import com.monpetitatelier.repository.*;
import com.monpetitatelier.service.AdminInboxService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.*;

/**
 * Suivi d'un atelier par l'équipe : notes, étiquettes, rappels, et e-mails types envoyés par la
 * messagerie. Le destinataire d'un e-mail type est toujours relu depuis la fiche de l'atelier
 * (son gérant), jamais pris du formulaire.
 */
@Service
@RequiredArgsConstructor
public class AccountFollowUpService {

    static final int MAX_NOTE_LENGTH = 5000;
    static final Set<String> TAG_COLORS = Set.of("grey", "orange", "green", "blue", "red", "purple");

    private final GarageRepository garageRepository;
    private final UserRepository userRepository;
    private final AdminGarageNoteRepository noteRepository;
    private final AdminTagRepository tagRepository;
    private final AdminGarageReminderRepository reminderRepository;
    private final AdminEmailTemplateRepository templateRepository;
    private final AdminInboxService inboxService;
    private final AppProperties appProperties;

    // ── Notes ──────────────────────────────────────────────────────────────────

    @Transactional(readOnly = true)
    public List<AdminGarageNote> notes(UUID garageId) {
        requireGarage(garageId);
        return noteRepository.findByGarageIdOrderByCreatedAtDesc(garageId);
    }

    @Transactional
    public AdminGarageNote addNote(UUID garageId, String body, User author) {
        requireGarage(garageId);
        String text = body == null ? "" : body.strip();
        if (text.isEmpty()) throw new BadRequestException("La note est vide.");
        if (text.length() > MAX_NOTE_LENGTH) throw new BadRequestException("Note trop longue (5 000 caractères au plus).");
        return noteRepository.save(AdminGarageNote.builder()
                .garageId(garageId).body(text).authorName(displayName(author)).build());
    }

    @Transactional
    public void deleteNote(UUID garageId, UUID noteId) {
        noteRepository.delete(noteRepository.findByIdAndGarageId(noteId, garageId)
                .orElseThrow(() -> new ResourceNotFoundException("AdminGarageNote", "id", noteId)));
    }

    // ── Étiquettes ─────────────────────────────────────────────────────────────

    @Transactional(readOnly = true)
    public List<AdminTag> tags() {
        return tagRepository.findAllByOrderByNameAsc();
    }

    /** Étiquettes de chaque atelier (pour la liste des garages). */
    @Transactional(readOnly = true)
    public Map<UUID, List<AdminTag>> tagsByGarage() {
        Map<UUID, List<AdminTag>> out = new HashMap<>();
        for (AdminTag tag : tagRepository.findAllByOrderByNameAsc()) {
            tag.getGarageIds().forEach(g -> out.computeIfAbsent(g, k -> new ArrayList<>()).add(tag));
        }
        return out;
    }

    @Transactional(readOnly = true)
    public List<AdminTag> tagsOf(UUID garageId) {
        return tagRepository.findAllByOrderByNameAsc().stream()
                .filter(t -> t.getGarageIds().contains(garageId)).toList();
    }

    @Transactional
    public AdminTag createTag(String name, String color) {
        String clean = cleanTagName(name);
        if (tagRepository.findByNameIgnoreCase(clean).isPresent()) {
            throw new BadRequestException("Cette étiquette existe déjà.");
        }
        return tagRepository.save(AdminTag.builder().name(clean).color(cleanColor(color)).build());
    }

    @Transactional
    public AdminTag updateTag(UUID tagId, String name, String color) {
        AdminTag tag = tag(tagId);
        if (name != null) {
            String clean = cleanTagName(name);
            tagRepository.findByNameIgnoreCase(clean).filter(t -> !t.getId().equals(tagId)).ifPresent(t -> {
                throw new BadRequestException("Cette étiquette existe déjà.");
            });
            tag.setName(clean);
        }
        if (color != null) tag.setColor(cleanColor(color));
        return tagRepository.save(tag);
    }

    @Transactional
    public void deleteTag(UUID tagId) {
        tagRepository.delete(tag(tagId));
    }

    /** Pose une étiquette sur un atelier ; la crée si le nom est nouveau. */
    @Transactional
    public List<AdminTag> addTag(UUID garageId, UUID tagId, String name) {
        requireGarage(garageId);
        AdminTag tag = tagId != null ? tag(tagId)
                : tagRepository.findByNameIgnoreCase(cleanTagName(name))
                        .orElseGet(() -> tagRepository.save(AdminTag.builder().name(cleanTagName(name)).color("grey").build()));
        tag.getGarageIds().add(garageId);
        tagRepository.save(tag);
        return tagsOf(garageId);
    }

    @Transactional
    public List<AdminTag> removeTag(UUID garageId, UUID tagId) {
        AdminTag tag = tag(tagId);
        tag.getGarageIds().remove(garageId);
        tagRepository.save(tag);
        return tagsOf(garageId);
    }

    // ── Rappels ────────────────────────────────────────────────────────────────

    @Transactional(readOnly = true)
    public List<AdminGarageReminder> reminders(UUID garageId) {
        requireGarage(garageId);
        return reminderRepository.findByGarageIdOrderByDueDateAsc(garageId);
    }

    @Transactional
    public AdminGarageReminder addReminder(UUID garageId, LocalDate dueDate, String text, User author) {
        requireGarage(garageId);
        String clean = text == null ? "" : text.strip();
        if (dueDate == null) throw new BadRequestException("Indiquez la date du rappel.");
        if (clean.isEmpty()) throw new BadRequestException("Indiquez ce qu'il faut faire.");
        if (clean.length() > 300) throw new BadRequestException("Rappel trop long (300 caractères au plus).");
        return reminderRepository.save(AdminGarageReminder.builder()
                .garageId(garageId).dueDate(dueDate).text(clean).createdBy(displayName(author)).build());
    }

    @Transactional
    public AdminGarageReminder setReminderDone(UUID garageId, UUID reminderId, boolean done) {
        AdminGarageReminder reminder = reminderRepository.findByIdAndGarageId(reminderId, garageId)
                .orElseThrow(() -> new ResourceNotFoundException("AdminGarageReminder", "id", reminderId));
        reminder.setDoneAt(done ? LocalDateTime.now() : null);
        return reminderRepository.save(reminder);
    }

    @Transactional
    public void deleteReminder(UUID garageId, UUID reminderId) {
        reminderRepository.delete(reminderRepository.findByIdAndGarageId(reminderId, garageId)
                .orElseThrow(() -> new ResourceNotFoundException("AdminGarageReminder", "id", reminderId)));
    }

    // ── Modèles d'e-mails ──────────────────────────────────────────────────────

    @Transactional(readOnly = true)
    public List<AdminEmailTemplate> templates() {
        return templateRepository.findAllByOrderByPositionAscNameAsc();
    }

    @Transactional
    public AdminEmailTemplate updateTemplate(UUID id, String name, String subject, String body) {
        AdminEmailTemplate template = templateRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("AdminEmailTemplate", "id", id));
        if (name != null) template.setName(required(name, 80, "Le nom"));
        if (subject != null) template.setSubject(required(subject, 200, "L'objet"));
        if (body != null) template.setBody(required(body, 20000, "Le texte"));
        return templateRepository.save(template);
    }

    /** E-mail type rempli pour un atelier : destinataire, objet et texte, à relire avant l'envoi. */
    public record Draft(String templateKey, String to, String toName, String subject, String body) {
    }

    @Transactional(readOnly = true)
    public Draft preview(UUID garageId, String templateKey) {
        Garage garage = requireGarage(garageId);
        AdminEmailTemplate template = templateRepository.findByTemplateKey(templateKey)
                .orElseThrow(() -> new ResourceNotFoundException("AdminEmailTemplate", "key", templateKey));
        Optional<User> owner = owner(garageId);
        String to = owner.map(User::getEmail).orElse(garage.getEmail());
        if (to == null || to.isBlank()) throw new BadRequestException("Cet atelier n'a pas d'adresse e-mail.");
        Map<String, String> fields = fields(garage, owner.orElse(null));
        return new Draft(template.getTemplateKey(), to,
                owner.map(u -> join(u.getFirstName(), u.getLastName())).orElse(garage.getName()),
                fill(template.getSubject(), fields), fill(template.getBody(), fields));
    }

    /**
     * Envoie l'e-mail type par la messagerie : une conversation liée à l'atelier, adressée à son
     * gérant. Objet et texte peuvent avoir été retouchés ; le destinataire, jamais.
     */
    public AdminConversation sendTemplate(UUID garageId, String templateKey, String subject, String body, User author) {
        Draft draft = preview(garageId, templateKey);
        String finalSubject = subject == null || subject.isBlank() ? draft.subject() : subject.strip();
        String finalBody = body == null || body.isBlank() ? draft.body() : body.strip();
        return inboxService.start(AdminInboxService.NewConversation.builder()
                .garageId(garageId)
                .subject(finalSubject)
                .body(finalBody)
                .build(), author);
    }

    Map<String, String> fields(Garage garage, User owner) {
        Map<String, String> f = new LinkedHashMap<>();
        f.put("prenom", owner != null && owner.getFirstName() != null ? owner.getFirstName().strip() : "");
        f.put("atelier", garage.getName() == null ? "" : garage.getName());
        f.put("ville", garage.getCity() == null ? "" : garage.getCity());
        f.put("lien", appProperties.getUrl() + "/login");
        return f;
    }

    /** Remplace {champ} ; un prénom absent donne « Bonjour, » et non « Bonjour , ». */
    static String fill(String text, Map<String, String> fields) {
        String out = text;
        for (Map.Entry<String, String> e : fields.entrySet()) {
            out = out.replace("{" + e.getKey() + "}", e.getValue());
        }
        return out.replaceAll(" +,", ",").replaceAll(" {2,}", " ");
    }

    // ── Outils ─────────────────────────────────────────────────────────────────

    private Garage requireGarage(UUID garageId) {
        return garageRepository.findById(garageId)
                .orElseThrow(() -> new ResourceNotFoundException("Garage", "id", garageId));
    }

    private Optional<User> owner(UUID garageId) {
        return userRepository.findByGarageIdAndRole(garageId, UserRole.GARAGE_OWNER).stream().findFirst();
    }

    private AdminTag tag(UUID tagId) {
        return tagRepository.findById(tagId).orElseThrow(() -> new ResourceNotFoundException("AdminTag", "id", tagId));
    }

    static String cleanTagName(String name) {
        String clean = name == null ? "" : name.strip().replaceAll("\\s+", " ");
        if (clean.isEmpty()) throw new BadRequestException("Nom d'étiquette vide.");
        if (clean.length() > 40) throw new BadRequestException("Nom d'étiquette trop long (40 caractères au plus).");
        return clean;
    }

    private static String cleanColor(String color) {
        return color != null && TAG_COLORS.contains(color) ? color : "grey";
    }

    private static String required(String value, int max, String label) {
        String clean = value.strip();
        if (clean.isEmpty()) throw new BadRequestException(label + " ne peut pas être vide.");
        if (clean.length() > max) throw new BadRequestException(label + " est trop long.");
        return clean;
    }

    private static String displayName(User author) {
        if (author == null) return null;
        String name = join(author.getFirstName(), author.getLastName());
        return name.isBlank() ? author.getEmail() : name;
    }

    private static String join(String a, String b) {
        return ((a == null ? "" : a.strip()) + " " + (b == null ? "" : b.strip())).strip();
    }
}
