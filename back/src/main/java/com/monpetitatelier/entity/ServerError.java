package com.monpetitatelier.entity;

import jakarta.persistence.*;
import lombok.*;

/**
 * Une réponse 500 de l'API, pour le cockpit de l'admin. Rien de la requête n'est gardé (ni
 * message, ni paramètre, ni corps) : la route est sous forme de modèle. Purgée à 90 jours.
 */
@Entity
@Table(name = "server_errors")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class ServerError extends BaseEntity {

    @Column(name = "status_code", nullable = false)
    private int statusCode;

    @Column(name = "http_method", length = 10)
    private String httpMethod;

    @Column(name = "route", length = 200)
    private String route;

    @Column(name = "exception_type", length = 120)
    private String exceptionType;

    @Column(name = "correlation_id", length = 36)
    private String correlationId;
}
