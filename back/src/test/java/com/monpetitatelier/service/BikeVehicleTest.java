package com.monpetitatelier.service;

import com.monpetitatelier.entity.Client;
import com.monpetitatelier.entity.Garage;
import com.monpetitatelier.entity.Vehicle;
import com.monpetitatelier.entity.enums.BikeType;
import com.monpetitatelier.entity.enums.GarageType;
import com.monpetitatelier.entity.enums.VehicleType;
import com.monpetitatelier.exception.BadRequestException;
import com.monpetitatelier.repository.ClientRepository;
import com.monpetitatelier.repository.GarageRepository;
import com.monpetitatelier.repository.VehicleRepository;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

/** Ateliers vélo : un vélo s'identifie par sa marque ou son numéro de série, jamais par une plaque. */
class BikeVehicleTest {

    private final VehicleRepository vehicleRepository = mock(VehicleRepository.class);
    private final ClientRepository clientRepository = mock(ClientRepository.class);
    private final GarageRepository garageRepository = mock(GarageRepository.class);
    private final VehicleService service = new VehicleService(
            vehicleRepository, clientRepository, garageRepository, mock(AuditLogService.class));

    private static Garage garage(GarageType type) {
        Garage g = new Garage();
        g.setId(UUID.randomUUID());
        g.setGarageType(type);
        return g;
    }

    private static Vehicle bike(String brand, String serial) {
        return Vehicle.builder().vehicleType(VehicleType.CYCLE).brand(brand).serialNumber(serial).build();
    }

    @Test
    void vehicleTypeFollowsTheWorkshop() {
        assertThat(VehicleService.resolveVehicleType(garage(GarageType.CYCLE), VehicleType.AUTO)).isEqualTo(VehicleType.CYCLE);
        assertThat(VehicleService.resolveVehicleType(garage(GarageType.AUTO), VehicleType.CYCLE)).isEqualTo(VehicleType.AUTO);
        assertThat(VehicleService.resolveVehicleType(garage(GarageType.MULTI), VehicleType.CYCLE)).isEqualTo(VehicleType.CYCLE);
        assertThat(VehicleService.resolveVehicleType(garage(GarageType.MULTI), null)).isEqualTo(VehicleType.AUTO);
    }

    @Test
    void bikeNeedsBrandOrSerialButNoPlate() {
        VehicleService.validateIdentification(bike("Giant", null));
        VehicleService.validateIdentification(bike(null, "GNT-123"));
        assertThatThrownBy(() -> VehicleService.validateIdentification(bike(" ", "")))
                .isInstanceOf(BadRequestException.class)
                .hasMessageContaining("numéro de série");
    }

    @Test
    void carStillNeedsAPlate() {
        Vehicle car = Vehicle.builder().brand("Renault").registrationNumber("").build();
        assertThatThrownBy(() -> VehicleService.validateIdentification(car))
                .isInstanceOf(BadRequestException.class)
                .hasMessageContaining("immatriculation");
    }

    @Test
    void displayLabelShowsSerialNumberForABike() {
        assertThat(bike("Giant", "GNT2023ESC3001").getDisplayLabel()).isEqualTo("Giant - n° de série GNT2023ESC3001");
        Vehicle typedOnly = bike(null, null);
        typedOnly.setBikeType(BikeType.CARGO);
        assertThat(typedOnly.getDisplayLabel()).isEqualTo("Vélo cargo");
        assertThat(bike("Giant", "GNT1").getIdentifierLabel()).isEqualTo("N° de série");
        assertThat(bike("Giant", "GNT1").getIdentifier()).isEqualTo("GNT1");
    }

    @Test
    void existingBikeIsFoundBySerialIgnoringCaseAndDashes() {
        Garage g = garage(GarageType.CYCLE);
        Client client = new Client();
        client.setId(UUID.randomUUID());
        Vehicle known = bike("Giant", "GNT-2023-001");
        known.setId(UUID.randomUUID());
        when(garageRepository.findById(g.getId())).thenReturn(Optional.of(g));
        when(clientRepository.findByIdAndGarageId(any(), any())).thenReturn(Optional.of(client));
        when(vehicleRepository.findByGarageId(g.getId())).thenReturn(List.of(known));

        VehicleService.VehicleCreationResult result = service.createVehicle(g.getId(), bike("Giant", "gnt 2023 001"), client.getId());

        assertThat(result.wasExisting()).isTrue();
        assertThat(result.vehicle()).isSameAs(known);
        verify(vehicleRepository, never()).save(any());
    }

    @Test
    void bikeWithoutSerialIsNeverMergedWithAnother() {
        Garage g = garage(GarageType.CYCLE);
        Client client = new Client();
        client.setId(UUID.randomUUID());
        when(garageRepository.findById(g.getId())).thenReturn(Optional.of(g));
        when(clientRepository.findByIdAndGarageId(any(), any())).thenReturn(Optional.of(client));
        when(vehicleRepository.findByGarageId(g.getId())).thenReturn(List.of(bike("Giant", null)));
        when(vehicleRepository.save(any())).thenAnswer(inv -> {
            Vehicle v = inv.getArgument(0);
            v.setId(UUID.randomUUID());
            return v;
        });

        VehicleService.VehicleCreationResult result = service.createVehicle(g.getId(), bike("Giant", null), client.getId());

        assertThat(result.wasExisting()).isFalse();
        verify(vehicleRepository).save(any());
    }

    @Test
    void plateSearchAlsoMatchesBikeSerialNumbers() {
        assertThat(VehicleService.matchesPlateOrSerial(bike("Giant", "GNT-2023-001"), "2023001")).isTrue();
        Vehicle car = Vehicle.builder().registrationNumber("AB-123-CD").build();
        assertThat(VehicleService.matchesPlateOrSerial(car, "AB123")).isTrue();
        assertThat(VehicleService.matchesPlateOrSerial(car, "")).isFalse();
    }
}
