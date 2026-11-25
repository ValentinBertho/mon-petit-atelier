package com.monpetitatelier.repository;

import com.monpetitatelier.entity.Client;
import com.monpetitatelier.entity.Garage;
import com.monpetitatelier.entity.Invoice;
import com.monpetitatelier.entity.InvoiceLine;
import com.monpetitatelier.entity.Quote;
import com.monpetitatelier.entity.QuoteLine;
import com.monpetitatelier.entity.RepairOrder;
import com.monpetitatelier.entity.Vehicle;
import com.monpetitatelier.entity.enums.GarageType;
import com.monpetitatelier.entity.enums.InvoiceStatus;
import com.monpetitatelier.entity.enums.QuoteStatus;
import com.monpetitatelier.entity.enums.RepairOrderStatus;
import com.monpetitatelier.entity.enums.VehicleType;

import java.math.BigDecimal;
import java.time.LocalDate;

/** Entités minimales valides pour les tests de tranche JPA. */
final class JpaTestFixtures {

    private JpaTestFixtures() {
    }

    static Garage garage(String name, String slug) {
        return Garage.builder()
                .name(name)
                .slug(slug)
                .active(true)
                .garageType(GarageType.AUTO)
                .defaultTvaRate(new BigDecimal("20.00"))
                .allowedTvaRates("20.00")
                .vatExempt(false)
                .onboardingCompleted(true)
                .build();
    }

    static Client client(Garage garage, String firstName, String lastName) {
        return Client.builder()
                .firstName(firstName)
                .lastName(lastName)
                .email(firstName.toLowerCase() + "." + lastName.toLowerCase() + "@example.fr")
                .build();
    }

    static Vehicle vehicle(Garage garage, Client client, String plate) {
        return Vehicle.builder()
                .garage(garage)
                .client(client)
                .vehicleType(VehicleType.AUTO)
                .brand("Citroën")
                .model("C3")
                .registrationNumber(plate)
                .build();
    }

    static Quote quote(Garage garage, Client client, Vehicle vehicle, String number) {
        return Quote.builder()
                .garage(garage)
                .client(client)
                .vehicle(vehicle)
                .quoteNumber(number)
                .status(QuoteStatus.DRAFT)
                .validUntil(LocalDate.now().plusDays(30))
                .totalHt(new BigDecimal("100.00"))
                .totalTva(new BigDecimal("20.00"))
                .totalTtc(new BigDecimal("120.00"))
                .build();
    }

    static QuoteLine quoteLine(Quote quote, String description) {
        return QuoteLine.builder()
                .quote(quote)
                .description(description)
                .quantity(BigDecimal.ONE)
                .unitPriceHt(new BigDecimal("100.00"))
                .tvaRate(new BigDecimal("20.00"))
                .totalHt(new BigDecimal("100.00"))
                .totalTtc(new BigDecimal("120.00"))
                .build();
    }

    static InvoiceLine invoiceLine(Invoice invoice, String description) {
        return InvoiceLine.builder()
                .invoice(invoice)
                .description(description)
                .quantity(BigDecimal.ONE)
                .unitPriceHt(new BigDecimal("100.00"))
                .tvaRate(new BigDecimal("20.00"))
                .totalHt(new BigDecimal("100.00"))
                .totalTtc(new BigDecimal("120.00"))
                .build();
    }

    static RepairOrder repairOrder(Garage garage, Client client, Vehicle vehicle, String number) {
        return RepairOrder.builder()
                .garage(garage)
                .client(client)
                .vehicle(vehicle)
                .orderNumber(number)
                .status(RepairOrderStatus.DRAFT)
                .description("Révision")
                .build();
    }

    static Invoice invoice(Garage garage, Client client, String number) {
        return Invoice.builder()
                .garage(garage)
                .client(client)
                .invoiceNumber(number)
                .status(InvoiceStatus.ISSUED)
                .issueDate(LocalDate.now())
                .dueDate(LocalDate.now().plusDays(30))
                .totalHt(new BigDecimal("100.00"))
                .totalTva(new BigDecimal("20.00"))
                .totalTtc(new BigDecimal("120.00"))
                .build();
    }
}
