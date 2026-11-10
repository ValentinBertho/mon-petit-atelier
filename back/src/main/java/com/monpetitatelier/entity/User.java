package com.monpetitatelier.entity;

import com.monpetitatelier.entity.enums.UserRole;
import jakarta.persistence.*;
import lombok.*;

import java.time.LocalDateTime;

@Entity
@Table(name = "users")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class User extends BaseEntity {

    @Column(nullable = false, unique = true)
    private String email;

    @Column(nullable = false)
    private String password;

    @Column(name = "first_name", nullable = false)
    private String firstName;

    @Column(name = "last_name", nullable = false)
    private String lastName;

    @Column(name = "phone")
    private String phone;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private UserRole role;

    @Column(nullable = false)
    private boolean enabled = true;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "garage_id")
    private Garage garage;

    /**
     * Dernier changement de mot de passe. Tout jeton émis avant cet instant est refusé par
     * {@code JwtAuthenticationFilter} : changer son mot de passe ferme les sessions ouvertes
     * ailleurs, y compris celle d'un éventuel voleur de jeton.
     */
    @Column(name = "credentials_changed_at")
    private LocalDateTime credentialsChangedAt;

    /** Mots de passe faux consécutifs depuis la dernière connexion réussie ou le dernier verrouillage. */
    @Column(name = "failed_login_attempts", nullable = false)
    private int failedLoginAttempts;

    /** Connexion par mot de passe refusée jusqu'à cet instant ({@code null} : compte non verrouillé). */
    @Column(name = "locked_until")
    private LocalDateTime lockedUntil;

    /**
     * Toute modification du mot de passe d'un compte existant date le changement. Le builder et
     * le chargement Hibernate (accès par champ) ne passent pas par ici : la création d'un compte
     * ne révoque rien.
     */
    public void setPassword(String password) {
        if (this.password != null && !this.password.equals(password)) {
            this.credentialsChangedAt = LocalDateTime.now();
        }
        this.password = password;
    }
}
