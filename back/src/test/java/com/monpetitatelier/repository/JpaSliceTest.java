package com.monpetitatelier.repository;

import org.springframework.boot.test.autoconfigure.jdbc.AutoConfigureTestDatabase;
import org.springframework.boot.test.autoconfigure.orm.jpa.DataJpaTest;
import org.springframework.test.context.TestPropertySource;

import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/**
 * Tranche JPA sur H2 en mode PostgreSQL.
 *
 * <p>Liquibase est coupé : les changesets contiennent du SQL propre à PostgreSQL et le schéma est
 * ici dérivé du mapping Hibernate. Les contraintes que les migrations ajoutent et qu'Hibernate ne
 * génère pas (index uniques partiels, notamment) sont recréées explicitement par les tests qui en
 * dépendent — voir {@code DocumentNumberingIsolationTest}.
 *
 * <p>La validation réelle des migrations reste le « boot smoke test » de la CI, qui démarre
 * l'application sur un PostgreSQL éphémère.
 */
@Target(ElementType.TYPE)
@Retention(RetentionPolicy.RUNTIME)
@DataJpaTest
// La base embarquée par défaut ignorerait l'URL ci-dessous, et donc ses NON_KEYWORDS.
@AutoConfigureTestDatabase(replace = AutoConfigureTestDatabase.Replace.NONE)
@TestPropertySource(properties = {
        "spring.liquibase.enabled=false",
        "spring.jpa.hibernate.ddl-auto=create-drop",
        "spring.jpa.properties.hibernate.default_schema=",
        // NON_KEYWORDS : « year » (vehicles) et « value » sont des mots réservés H2, pas PostgreSQL.
        // halt_on_error : sans lui, une table qu'H2 refuse de créer échoue en silence et le test
        // part sur un schéma incomplet.
        "spring.datasource.url=jdbc:h2:mem:mpa-slice;MODE=PostgreSQL;DATABASE_TO_LOWER=TRUE;NON_KEYWORDS=YEAR,VALUE,KEY",
        "spring.jpa.properties.hibernate.hbm2ddl.halt_on_error=true",
        "spring.datasource.driver-class-name=org.h2.Driver",
        "spring.datasource.username=sa",
        "spring.datasource.password=",
        "app.encryption.field-key=",
})
public @interface JpaSliceTest {
}
