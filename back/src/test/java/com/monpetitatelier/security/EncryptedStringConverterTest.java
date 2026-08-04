package com.monpetitatelier.security;

import com.monpetitatelier.entity.Vehicle;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Chiffrement au repos des champs sensibles (plaque, VIN, IBAN, BIC).
 *
 * <p>Le back-office affichait « Citroën C3 Aircross - ENC:o35k+cLxT1XOr5Pv… » à la place de la
 * plaque : la clé n'était pas chargée au démarrage, et le convertisseur renvoyait alors le chiffré
 * brut, qui remontait tel quel dans les listes, les PDF et les e-mails.
 */
class EncryptedStringConverterTest {

    private static final String VALID_KEY = "0123456789abcdef0123456789abcdef0123456789abcdef0123456789abcdef";

    private final EncryptedStringConverter converter = new EncryptedStringConverter();

    @AfterEach
    void resetKey() {
        converter.setFieldKey("");
    }

    @Test
    @DisplayName("Une clé entourée d'espaces ou d'un retour à la ligne reste utilisable")
    void trimsSurroundingWhitespaceInKey() {
        // Cas réel : secret monté en fichier ou --env-file, avec un \n final. Le contrôle de
        // longueur échouait, le chiffrement était désactivé et les valeurs déjà en base
        // devenaient illisibles.
        converter.setFieldKey("  " + VALID_KEY + "\n");

        String stored = converter.convertToDatabaseColumn("AB-123-CD");

        assertThat(stored).startsWith("ENC:");
        assertThat(converter.convertToEntityAttribute(stored)).isEqualTo("AB-123-CD");
    }

    @Test
    @DisplayName("Une clé mal formée désactive le chiffrement sans corrompre les valeurs existantes")
    void malformedKeyDisablesEncryption() {
        converter.setFieldKey("pas-une-cle-hexadecimale");

        assertThat(converter.convertToDatabaseColumn("AB-123-CD")).isEqualTo("AB-123-CD");
    }

    @Test
    @DisplayName("Une valeur déjà chiffrée n'est jamais chiffrée une seconde fois")
    void neverDoubleEncrypts() {
        // Sans cette garde, un enregistrement relu sans clé puis sauvegardé repartait chiffré
        // par-dessus le chiffré — définitivement illisible même après restauration de la clé.
        converter.setFieldKey(VALID_KEY);
        String stored = converter.convertToDatabaseColumn("AB-123-CD");

        assertThat(converter.convertToDatabaseColumn(stored)).isEqualTo(stored);
    }

    @Test
    @DisplayName("Sans clé, le chiffré est conservé tel quel en base plutôt que réécrit en clair")
    void keepsCiphertextIntactWhenKeyIsMissing() {
        converter.setFieldKey(VALID_KEY);
        String stored = converter.convertToDatabaseColumn("AB-123-CD");

        converter.setFieldKey("");

        assertThat(converter.convertToEntityAttribute(stored)).isEqualTo(stored);
        assertThat(converter.convertToDatabaseColumn(stored)).isEqualTo(stored);
    }

    @Test
    @DisplayName("Un chiffré non déchiffrable n'atteint jamais l'écran")
    void vehicleHidesUnreadableValues() {
        converter.setFieldKey(VALID_KEY);
        String encryptedPlate = converter.convertToDatabaseColumn("AB-123-CD");
        String encryptedVin = converter.convertToDatabaseColumn("VF1RFA00512345678");

        // Ce que Hibernate pose sur l'entité quand la clé est absente ou a changé.
        Vehicle vehicle = Vehicle.builder()
                .brand("Citroën")
                .model("C3 Aircross")
                .registrationNumber(encryptedPlate)
                .vin(encryptedVin)
                .build();

        assertThat(vehicle.getRegistrationNumber()).isNull();
        assertThat(vehicle.getVin()).isNull();
        assertThat(vehicle.getDisplayLabel()).isEqualTo("Citroën C3 Aircross");
    }

    @Test
    @DisplayName("Le libellé véhicule reprend la plaque dès qu'elle est lisible")
    void vehicleLabelKeepsReadablePlate() {
        Vehicle vehicle = Vehicle.builder()
                .brand("Citroën")
                .model("C3 Aircross")
                .registrationNumber("IJ-789-KL")
                .build();

        assertThat(vehicle.getDisplayLabel()).isEqualTo("Citroën C3 Aircross - IJ-789-KL");
    }
}
