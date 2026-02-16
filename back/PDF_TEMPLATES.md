# Système de génération de PDF avec templates HTML

## Vue d'ensemble

Le système de génération de PDF a été modernisé pour utiliser des templates HTML professionnels avec Thymeleaf et openhtmltopdf, remplaçant la génération programmatique avec iText.

## Architecture

### Technologies utilisées

- **Thymeleaf** : Moteur de templates pour générer le HTML
- **openhtmltopdf** : Conversion HTML vers PDF (avec support CSS moderne)
- **Spring Boot Starter Thymeleaf** : Autoconfiguration de Thymeleaf

### Dépendances ajoutées (pom.xml)

```xml
<!-- Thymeleaf for HTML templating -->
<dependency>
    <groupId>org.springframework.boot</groupId>
    <artifactId>spring-boot-starter-thymeleaf</artifactId>
</dependency>

<!-- HTML to PDF conversion -->
<dependency>
    <groupId>com.openhtmltopdf</groupId>
    <artifactId>openhtmltopdf-core</artifactId>
    <version>1.0.10</version>
</dependency>
<dependency>
    <groupId>com.openhtmltopdf</groupId>
    <artifactId>openhtmltopdf-pdfbox</artifactId>
    <version>1.0.10</version>
</dependency>
<dependency>
    <groupId>com.openhtmltopdf</groupId>
    <artifactId>openhtmltopdf-slf4j</artifactId>
    <version>1.0.10</version>
</dependency>
<dependency>
    <groupId>com.openhtmltopdf</groupId>
    <artifactId>openhtmltopdf-svg-support</artifactId>
    <version>1.0.10</version>
</dependency>
```

## Templates HTML

### Localisation

Les templates sont situés dans : `/src/main/resources/templates/pdf/`

### Templates disponibles

1. **quote.html** - Devis (Template bleu)
2. **invoice.html** - Factures (Template vert)
3. **repair-order.html** - Ordres de réparation (Template rouge)

### Caractéristiques des templates

Tous les templates incluent :

- ✅ Design moderne et professionnel
- ✅ CSS intégré pour un rendu optimal
- ✅ Layout responsive et bien structuré
- ✅ Couleurs distinctives par type de document :
  - Devis : Bleu (#2563eb)
  - Factures : Vert (#059669)
  - OR : Rouge (#dc2626)
- ✅ Logo du garage (placeholder personnalisable)
- ✅ Informations garage et client en colonnes
- ✅ Tableaux de lignes formatés
- ✅ Totaux mis en évidence
- ✅ Badges de statut colorés
- ✅ Sections conditionnelles (véhicule, notes, etc.)
- ✅ Pieds de page avec mentions légales

### Variables Thymeleaf disponibles

#### Template Devis (quote.html)

- `quoteNumber` : Numéro du devis
- `status` : Statut (DRAFT, SENT, ACCEPTED, REFUSED, EXPIRED)
- `createdAt` : Date de création
- `validUntil` : Date de validité
- `garage` : Objet Garage complet
- `client` : Objet Client complet
- `vehicle` : Objet Vehicle (optionnel)
- `notes` : Notes/description
- `lines` : Liste des lignes (QuoteLine[])
- `totalHt`, `totalTva`, `totalTtc` : Montants

#### Template Facture (invoice.html)

- `invoiceNumber` : Numéro de facture
- `status` : Statut (DRAFT, ISSUED, PAID, OVERDUE, CANCELLED)
- `createdAt` : Date de création
- `issueDate` : Date d'émission
- `dueDate` : Date d'échéance
- `garage` : Objet Garage complet
- `client` : Objet Client complet
- `notes` : Notes
- `lines` : Liste des lignes (InvoiceLine[])
- `totalHt`, `totalTva`, `totalTtc` : Montants

#### Template OR (repair-order.html)

- `orderNumber` : Numéro d'ordre
- `status` : Statut (DRAFT, PENDING, IN_PROGRESS, WAITING_PARTS, COMPLETED, INVOICED, CANCELLED)
- `createdAt` : Date de création
- `garage` : Objet Garage complet
- `client` : Objet Client complet
- `vehicle` : Objet Vehicle
- `mechanic` : Objet User (mécanicien assigné, optionnel)
- `description` : Description des travaux
- `notes` : Notes supplémentaires
- `lines` : Liste des lignes (RepairOrderLine[])
- `laborHours` : Heures de main d'œuvre
- `hourlyRate` : Taux horaire
- `totalParts`, `totalLabor`, `totalAmount` : Montants
- `clientSignatureUrl` : URL de la signature client (optionnel)

## Service PdfGeneratorService

### Méthodes publiques

```java
public byte[] generateQuotePdf(Quote quote)
public byte[] generateInvoicePdf(Invoice invoice)
public byte[] generateRepairOrderPdf(RepairOrder repairOrder)
```

### Fonctionnement interne

1. **Préparation du contexte Thymeleaf**
   - Création d'un objet `Context`
   - Injection de toutes les variables depuis l'entité

2. **Rendu HTML**
   - Utilisation de `TemplateEngine.process()` avec le template approprié
   - Génération du HTML complet avec CSS

3. **Conversion PDF**
   - Utilisation de `PdfRendererBuilder` (openhtmltopdf)
   - Mode rapide activé (`useFastMode()`)
   - Génération du PDF en mémoire

## Personnalisation

### Modifier les templates

1. Éditer le fichier HTML correspondant dans `/templates/pdf/`
2. Utiliser la syntaxe Thymeleaf standard :
   - `th:text="${variable}"` : Afficher une variable
   - `th:if="${condition}"` : Condition
   - `th:each="item : ${list}"` : Boucle
   - `#numbers.formatDecimal(value, 1, 2)` : Formater un nombre
   - `#temporals.format(date, 'dd/MM/yyyy')` : Formater une date

### Exemple de modification

Pour ajouter un champ personnalisé :

```html
<div th:if="${customField != null}">
    <strong>Mon champ :</strong>
    <span th:text="${customField}">Valeur</span>
</div>
```

### Ajouter un logo

Remplacer dans les templates :

```html
<div class="logo-placeholder" th:text="${garage.name}">LOGO</div>
```

Par :

```html
<img th:src="${garage.logoUrl}" alt="Logo" style="max-width: 150px; max-height: 80px;" />
```

(Nécessite d'ajouter un champ `logoUrl` dans l'entité Garage)

### Modifier les couleurs

Dans la section `<style>` de chaque template, modifier les variables CSS :

**Devis (bleu)** :
```css
border-bottom: 3px solid #2563eb;  /* Couleur principale */
background: linear-gradient(135deg, #2563eb 0%, #1d4ed8 100%);
```

**Factures (vert)** :
```css
border-bottom: 3px solid #059669;
background: linear-gradient(135deg, #059669 0%, #047857 100%);
```

**OR (rouge)** :
```css
border-bottom: 3px solid #dc2626;
background: linear-gradient(135deg, #dc2626 0%, #b91c1c 100%);
```

## Avantages du nouveau système

### Par rapport à iText programmatique

1. **Maintenabilité** : Templates HTML/CSS séparés du code Java
2. **Design** : Liberté totale avec CSS moderne (gradients, bordures arrondies, etc.)
3. **Performance** : Templates pré-compilés par Thymeleaf
4. **Flexibilité** : Facile d'ajouter/modifier des sections conditionnelles
5. **Prévisualisation** : Possibilité de tester le HTML directement dans un navigateur
6. **Évolutivité** : Support SVG, images, polices personnalisées via openhtmltopdf

### Fonctionnalités professionnelles

- Sections d'en-tête avec logo personnalisable
- Mise en page en colonnes (garage/client)
- Badges de statut colorés
- Tableaux avec alternance de couleurs
- Sections conditionnelles (véhicule, mécanicien, etc.)
- Totaux visuellement distincts
- Pieds de page avec mentions légales
- Design spécifique par type de document

## Tests

### Test unitaire

```java
@Test
void testGenerateQuotePdf() {
    Quote quote = createTestQuote();
    byte[] pdf = pdfGeneratorService.generateQuotePdf(quote);

    assertNotNull(pdf);
    assertTrue(pdf.length > 0);
}
```

### Test d'intégration (via API)

```bash
# Télécharger un devis en PDF
curl -X POST "http://localhost:8080/api/garages/{garageId}/quotes/{quoteId}/pdf" \
  -H "Authorization: Bearer {token}" \
  --output devis.pdf

# Télécharger une facture en PDF
curl -X POST "http://localhost:8080/api/garages/{garageId}/invoices/{invoiceId}/pdf" \
  -H "Authorization: Bearer {token}" \
  --output facture.pdf

# Télécharger un OR en PDF
curl -X POST "http://localhost:8080/api/garages/{garageId}/repair-orders/{orderId}/pdf" \
  -H "Authorization: Bearer {token}" \
  --output ordre-reparation.pdf
```

## Dépannage

### Le PDF est vide ou mal formaté

- Vérifier que les variables Thymeleaf correspondent aux noms des propriétés des entités
- Vérifier les logs pour les erreurs de rendu Thymeleaf
- Tester le HTML généré en l'affichant dans un navigateur

### Erreur "Template not found"

- Vérifier que les templates sont bien dans `/src/main/resources/templates/pdf/`
- Vérifier que le nom du template est correct (sans extension .html dans le code)
- Redémarrer l'application pour recharger les templates

### CSS non appliqué

- openhtmltopdf supporte CSS 2.1 et certaines propriétés CSS3
- Utiliser du CSS inline ou dans une balise `<style>` (pas de fichiers externes)
- Tester les propriétés CSS complexes une par une

### Erreur de conversion PDF

- Vérifier que toutes les dépendances openhtmltopdf sont présentes
- Vérifier que le HTML est bien formé (XHTML valide)
- Consulter les logs pour plus de détails

## Évolutions futures possibles

- [ ] Support des polices personnalisées (via @font-face)
- [ ] Images de logo depuis le filesystem ou base64
- [ ] Graphiques avec Chart.js en SVG
- [ ] QR codes pour paiement/validation
- [ ] Multi-langues avec i18n Thymeleaf
- [ ] Watermarks pour brouillons
- [ ] Numérotation de pages automatique
- [ ] Tableaux de signatures électroniques

## Documentation Thymeleaf

- Guide officiel : https://www.thymeleaf.org/doc/tutorials/3.1/usingthymeleaf.html
- Spring Boot + Thymeleaf : https://spring.io/guides/gs/serving-web-content/

## Documentation openhtmltopdf

- GitHub : https://github.com/danfickle/openhtmltopdf
- Wiki : https://github.com/danfickle/openhtmltopdf/wiki
