package com.monpetitatelier.repository;

import com.monpetitatelier.dto.response.ClientImportPreviewResponse;
import com.monpetitatelier.dto.response.ClientImportResponse;
import com.monpetitatelier.entity.Appointment;
import com.monpetitatelier.entity.Client;
import com.monpetitatelier.entity.Garage;
import com.monpetitatelier.entity.Vehicle;
import com.monpetitatelier.entity.enums.AppointmentStatus;
import com.monpetitatelier.entity.enums.GarageType;
import com.monpetitatelier.exception.BadRequestException;
import com.monpetitatelier.exception.ResourceNotFoundException;
import com.monpetitatelier.service.AuditLogService;
import com.monpetitatelier.service.clientimport.ClientImportService;
import jakarta.persistence.EntityManager;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.context.annotation.Import;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.nio.charset.Charset;
import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.zip.ZipEntry;
import java.util.zip.ZipOutputStream;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/** Import d'un fichier de clients : ce qui est compris, ce qui ne crée pas de doublon, ce qui s'annule. */
@JpaSliceTest
@Import(ClientImportService.class)
class ClientImportTest {

    @Autowired private EntityManager em;
    @Autowired private ClientImportService service;
    @Autowired private ClientRepository clients;
    @Autowired private VehicleRepository vehicles;
    @MockBean private AuditLogService auditLogService;

    private Garage garage;
    private Client julie;

    @BeforeEach
    void setUp() {
        garage = em.merge(JpaTestFixtures.garage("Garage Martin & Fils", "garage-martin-fils"));
        garage.setGarageType(GarageType.AUTO);
        julie = client(garage, "Julie", "Robin", "06 12 34 56 78");
        em.merge(JpaTestFixtures.vehicle(garage, julie, "AA-123-BB"));
        em.flush();
    }

    private Client client(Garage owner, String firstName, String lastName, String phone) {
        Client client = em.merge(JpaTestFixtures.client(owner, firstName, lastName));
        client.setPhone(phone);
        client.getGarages().add(owner);
        return client;
    }

    private static byte[] csv(String... lines) {
        return String.join("\r\n", lines).getBytes(Charset.forName("windows-1252"));
    }

    private Client imported(String lastName) {
        em.flush();
        em.clear();
        return clients.findByGarageId(garage.getId()).stream()
                .filter(c -> c.getLastName().equals(lastName)).findFirst().orElseThrow();
    }

    @Test
    void readsAFrenchExcelCsvWithItsAccentsAndLostZeros() {
        byte[] file = csv("Liste clients au 01/12/2026;;;;;;", "",
                "Civilité;Nom;Prénom;Tél.;CP;Véhicule;Immat;Km",
                "Mme;Lefèvre;Hélène;612345679;1000;Peugeot 208;cd456ef;84 500 km",
                "M.;Garnier;;0144556677;75011;;;");

        service.run(garage.getId(), file, null);

        Client helene = imported("Lefèvre");
        assertThat(helene.getFirstName()).isEqualTo("Hélène");
        assertThat(helene.getPhone()).isEqualTo("06 12 34 56 79");
        assertThat(helene.getZipCode()).isEqualTo("01000");
        Vehicle car = vehicles.findByClientId(helene.getId()).get(0);
        assertThat(car.getDisplayLabel()).isEqualTo("Peugeot 208 - CD-456-EF");
        assertThat(car.getMileage()).isEqualTo(84500);
        // Le prénom est obligatoire : la civilité en tient lieu.
        assertThat(imported("Garnier").getFirstName()).isEqualTo("M.");
        // Rien n'est supposé à la place du client.
        assertThat(helene.isMarketingConsent()).isFalse();
        assertThat(helene.isSmsConsent()).isFalse();
        assertThat(helene.getUser()).isNull();
        assertThat(helene.getUnsubscribeToken()).isNotNull();
    }

    @Test
    void readsAnXlsxFileAndPicksTheSheetOfClients() throws IOException {
        // Téléphone et date saisis comme des nombres, cellule vide sautée, feuille « Notes » en premier.
        byte[] file = xlsx("""
                <row r="1"><c r="A1" t="inlineStr"><is><t>Mes notes</t></is></c></row>""", """
                <row r="1"><c r="A1" t="s"><v>0</v></c><c r="B1" t="s"><v>1</v></c><c r="D1" t="s"><v>2</v></c>\
                <c r="E1" t="s"><v>3</v></c></row>\
                <row r="3"><c r="A3" t="s"><v>4</v></c><c r="B3"><v>6.12345679E8</v></c><c r="D3" t="s"><v>5</v></c>\
                <c r="E3" s="4"><v>46752</v></c></row>""",
                "Nom et prénom", "Téléphone", "Immatriculation", "Prochain contrôle technique", "DE LA TOUR Marc", "EF-789-GH");

        ClientImportPreviewResponse preview = service.preview(garage.getId(), file, null);
        assertThat(preview.sheetName()).isEqualTo("Clients");
        assertThat(preview.newClients()).isEqualTo(1);
        assertThat(preview.examples().get(0).name()).isEqualTo("Marc DE LA TOUR");

        service.run(garage.getId(), file, null);
        Client marc = imported("DE LA TOUR");
        assertThat(marc.getPhone()).isEqualTo("06 12 34 56 79");
        assertThat(vehicles.findByClientId(marc.getId()).get(0).getNextMotDate()).isEqualTo(LocalDate.of(2027, 12, 31));
    }

    @Test
    void recognisesACompanyTypedInTheNameColumn() {
        service.run(garage.getId(), csv("Nom;Prénom;Téléphone", "SARL Toits du Val;;0299001122", "Sarl;Lina;0600000004"), null);

        Client company = imported("SARL Toits du Val");
        assertThat(List.of(company.getFirstName(), company.getCompanyName())).containsExactly("Société", "SARL Toits du Val");
        assertThat(imported("Sarl").getCompanyName()).isNull();
    }

    @Test
    void neverDuplicatesAKnownClientAndOnlyAddsTheNewCar() {
        byte[] file = csv("Nom;Prénom;Téléphone;Immatriculation;Marque",
                "ROBIN;Julie;+33 6 12 34 56 78;AA 123 BB;Renault",
                "Robin;Julie;;GH-111-JK;Dacia",
                "Morel;Paul;0700000001;KL-222-MN;Fiat",
                "Morel;Paul;0700000001;KL-333-MN;Ford");

        ClientImportPreviewResponse preview = service.preview(garage.getId(), file, null);
        assertThat(List.of(preview.newClients(), preview.newVehicles(), preview.knownClients(), preview.knownVehicles()))
                .containsExactly(1, 3, 1, 1);

        service.run(garage.getId(), file, null);
        em.flush();
        em.clear();
        assertThat(clients.findByGarageId(garage.getId())).hasSize(2);
        assertThat(vehicles.findByClientId(julie.getId())).hasSize(2);
        // Le même fichier une seconde fois n'ajoute rien.
        assertThatThrownBy(() -> service.run(garage.getId(), file, null))
                .isInstanceOf(BadRequestException.class).hasMessageContaining("Rien à importer");
    }

    @Test
    void keepsTwoPeopleApartAndSaysWhy() {
        byte[] file = csv("Nom;Prénom;Téléphone;Email;Immatriculation",
                "Robin;Marc;0612345678;;AA-123-BB",
                "Petit;Anne;0600000001;couple@example.com;",
                "Petit;Louis;0600000002;couple@example.com;",
                "Petit;Anne;0600000009;;",
                ";;0600000003;;",
                "Roux;Lina;;pas-un-mail;sans plaque");

        ClientImportPreviewResponse preview = service.preview(garage.getId(), file, null);

        assertThat(preview.newClients()).isEqualTo(5);
        assertThat(preview.newVehicles()).isZero();
        assertThat(preview.skippedRows()).isEqualTo(1);
        assertThat(preview.notices()).extracting(n -> n.line() + " " + n.message()).containsExactlyInAnyOrder(
                "6 Nom du client manquant, ligne non reprise",
                "2 Même téléphone que Julie Robin : fiche à part",
                "2 AA-123-BB est déjà dans la fiche de Julie Robin, véhicule non repris",
                "4 E-mail déjà utilisé par Anne Petit, non repris ici",
                "5 Même nom qu'une autre fiche, coordonnées différentes : fiche à part",
                "7 Adresse e-mail illisible, non reprise : pas-un-mail",
                "7 Immatriculation illisible, véhicule non repris : sans plaque");
    }

    @Test
    void followsTheColumnsChosenByTheOwner() {
        byte[] file = csv("Titulaire,Ref,Num", "\"Durand, Camille\",12,0600000001");

        ClientImportPreviewResponse preview = service.preview(garage.getId(), file, null);
        assertThat(preview.ready()).isFalse();
        assertThat(preview.columns()).extracting(ClientImportPreviewResponse.Column::field).containsExactly(null, null, "PHONE");
        assertThatThrownBy(() -> service.run(garage.getId(), file, null)).isInstanceOf(BadRequestException.class);

        assertThat(service.preview(garage.getId(), file, "FULL_NAME,,PHONE").newClients()).isEqualTo(1);
    }

    @Test
    void readsBikesWithoutPlateAndRecognisesThemTheSecondTime() {
        garage.setGarageType(GarageType.CYCLE);
        byte[] file = csv("Client;Vélo;N° de série", "Léa Martin;Gazelle Ultimate C8;", "Tom Blanc;Cube;WOW 123");
        service.run(garage.getId(), file, null);

        Client lea = imported("Martin");
        assertThat(vehicles.findByClientId(lea.getId()).get(0).isCycle()).isTrue();
        ClientImportPreviewResponse again = service.preview(garage.getId(), file, null);
        assertThat(again.newVehicles()).isZero();
        assertThat(again.knownVehicles()).isEqualTo(2);
    }

    @Test
    void cancelsAnImportButKeepsWhatHasBeenUsed() {
        ClientImportResponse done = service.run(garage.getId(), csv("Nom;Prénom;Immatriculation",
                "Morel;Paul;KL-222-MN", "Petit;Anne;KL-333-MN", "Robin;Julie;KL-444-MN"), null);
        Client paul = imported("Morel");
        em.persist(Appointment.builder().garage(em.getReference(Garage.class, garage.getId())).client(paul)
                .vehicle(vehicles.findByClientId(paul.getId()).get(0)).status(AppointmentStatus.CONFIRMED)
                .startTime(LocalDateTime.now()).endTime(LocalDateTime.now().plusHours(1)).build());
        em.flush();

        assertThatThrownBy(() -> service.cancel(java.util.UUID.randomUUID(), done.id()))
                .isInstanceOf(ResourceNotFoundException.class);

        assertThat(service.cancel(garage.getId(), done.id()))
                .isEqualTo(new ClientImportResponse.Cancellation(1, 2, 1, 1));
        em.flush();
        em.clear();
        assertThat(clients.findByGarageId(garage.getId())).extracting(Client::getLastName)
                .containsExactlyInAnyOrder("Robin", "Morel");
        // La voiture que Julie avait avant l'import reste.
        assertThat(vehicles.findByClientId(julie.getId())).extracting(Vehicle::getRegistrationNumber).containsExactly("AA-123-BB");
    }

    @Test
    void announcesTheInspectionRemindersThatWillLeaveSoon() {
        String soon = LocalDate.now().plusDays(10).format(java.time.format.DateTimeFormatter.ofPattern("dd/MM/yyyy"));
        byte[] file = csv("Nom;Email;Immatriculation;Prochain CT",
                "Morel;a@example.com;KL-222-MN;" + soon, "Petit;;KL-333-MN;" + soon, "Roux;b@example.com;KL-444-MN;01/01/2020");
        assertThat(service.preview(garage.getId(), file, null).motReminders()).isEqualTo(1);
    }

    @Test
    void refusesWhatIsNotASpreadsheet() {
        assertThatThrownBy(() -> service.preview(garage.getId(), new byte[]{(byte) 0xD0, (byte) 0xCF, 0x11, (byte) 0xE0, 0}, null))
                .isInstanceOf(BadRequestException.class).hasMessageContaining(".xlsx");
        assertThatThrownBy(() -> service.preview(garage.getId(), "PK n'importe quoi".getBytes(StandardCharsets.UTF_8), null))
                .isInstanceOf(BadRequestException.class);
        assertThatThrownBy(() -> service.preview(garage.getId(), new byte[]{1, 0, 2}, null))
                .isInstanceOf(BadRequestException.class);
    }

    private static byte[] xlsx(String firstSheet, String secondSheet, String... shared) throws IOException {
        String main = "http://schemas.openxmlformats.org/spreadsheetml/2006/main";
        String rel = "http://schemas.openxmlformats.org/officeDocument/2006/relationships";
        StringBuilder strings = new StringBuilder("<sst xmlns=\"" + main + "\">");
        for (String s : shared) strings.append("<si><t>").append(s).append("</t></si>");
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        try (ZipOutputStream zip = new ZipOutputStream(out)) {
            entry(zip, "xl/workbook.xml", "<workbook xmlns=\"" + main + "\" xmlns:r=\"" + rel + "\"><sheets>"
                    + "<sheet name=\"Notes\" sheetId=\"1\" r:id=\"rId1\"/><sheet name=\"Clients\" sheetId=\"2\" r:id=\"rId2\"/></sheets></workbook>");
            entry(zip, "xl/_rels/workbook.xml.rels", "<Relationships>"
                    + "<Relationship Id=\"rId1\" Target=\"worksheets/sheet1.xml\"/><Relationship Id=\"rId2\" Target=\"/xl/worksheets/sheet2.xml\"/></Relationships>");
            entry(zip, "xl/sharedStrings.xml", strings + "</sst>");
            entry(zip, "xl/worksheets/sheet1.xml", "<worksheet xmlns=\"" + main + "\"><sheetData>" + firstSheet + "</sheetData></worksheet>");
            entry(zip, "xl/worksheets/sheet2.xml", "<worksheet xmlns=\"" + main + "\"><sheetData>" + secondSheet + "</sheetData></worksheet>");
        }
        return out.toByteArray();
    }

    private static void entry(ZipOutputStream zip, String name, String content) throws IOException {
        zip.putNextEntry(new ZipEntry(name));
        zip.write(content.getBytes(StandardCharsets.UTF_8));
        zip.closeEntry();
    }
}
