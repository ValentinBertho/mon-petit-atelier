package com.monpetitatelier.service;

import com.monpetitatelier.entity.Garage;
import com.monpetitatelier.repository.GarageRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.*;

class GarageLocationServiceTest {

    private final GarageRepository repository = mock(GarageRepository.class);
    private final GeocodingService geocoding = mock(GeocodingService.class);
    private final GarageLocationService service = new GarageLocationService(repository, geocoding);
    private final UUID id = UUID.randomUUID();

    @BeforeEach
    void setUp() {
        when(geocoding.isEnabled()).thenReturn(true);
    }

    private Garage garage(String street) {
        Garage g = Garage.builder().name("Garage Martin").slug("martin")
                .addressLine1(street).zipCode("56000").city("Vannes").build();
        g.setId(id);
        return g;
    }

    @Test
    @DisplayName("Adresse localisée : position et date enregistrées")
    void located() {
        when(repository.findById(id)).thenReturn(Optional.of(garage("12 rue du Port")));
        when(geocoding.locate(anyString(), anyString(), anyString()))
                .thenReturn(Optional.of(new GeocodingService.Coordinates(47.65, -2.76)));

        assertThat(service.locate(id)).isTrue();

        verify(repository).save(argThat(g -> g.getLatitude() == 47.65 && g.getLongitude() == -2.76
                && g.getGeocodedAt() != null));
    }

    @Test
    @DisplayName("Adresse introuvable : pas de position, mais la tentative est datée")
    void notFound() {
        when(repository.findById(id)).thenReturn(Optional.of(garage("zzz")));
        when(geocoding.locate(anyString(), anyString(), anyString())).thenReturn(Optional.empty());

        assertThat(service.locate(id)).isFalse();

        verify(repository).save(argThat(g -> g.getLatitude() == null && g.getGeocodedAt() != null));
    }

    @Test
    @DisplayName("Service injoignable : rien n'est écrit, l'atelier sera retenté")
    void serviceDown() {
        when(repository.findById(id)).thenReturn(Optional.of(garage("12 rue du Port")));
        when(geocoding.locate(anyString(), anyString(), anyString()))
                .thenThrow(new GeocodingService.GeocodingUnavailableException("HTTP 503", null));

        assertThat(service.locate(id)).isFalse();

        verify(repository, never()).save(any());
    }

    @Test
    @DisplayName("Adresse modifiée pendant l'appel : la position de l'ancienne adresse n'est pas écrite")
    void addressChangedMeanwhile() {
        when(repository.findById(id))
                .thenReturn(Optional.of(garage("12 rue du Port")))
                .thenReturn(Optional.of(garage("3 place des Lices")));
        when(geocoding.locate(anyString(), anyString(), anyString()))
                .thenReturn(Optional.of(new GeocodingService.Coordinates(47.65, -2.76)));

        service.locate(id);

        verify(repository, never()).save(any());
    }
}
