# Captures à réaliser — checklist par document

> Novembre 2026 : la plupart des captures sont régénérées par `captures-tool/` (voir son README)
> sur l'atelier de démonstration « Garage des Tilleuls ». Restent à faire à la main : modales
> (accueil rapide, paiement), exports PDF, QR code, première connexion et assistant de démarrage.
> Nouvelles captures automatiques : `03-a-traiter.png`, `05-client-pro.png`,
> `06-vehicle-health.png`, `09-portal-vehicles.png`, `11-settings-annuaire.png`.

Convention : déposer les PNG dans `front/public-docs/captures/` avec **exactement** le nom indiqué.
Desktop = ~1440 px, thème clair, données fictives anonymisées (pas de vrais clients/IBAN).
Mobile = ~390 px. PDF = 1ʳᵉ page exportée en PNG.

Statut :  ✅ existe (re-shooter à l'identique)  ·  🔄 à refaire (écran modifié)  ·  🆕 nouveau

---

## 1) presentation.html  (Présentation produit)

| Fichier | Écran / URL | Device | Statut |
|---|---|---|---|
| `captures/01-hero.png` | Landing `/` — hero | desktop | ✅ |
| `captures/03-dashboard.png` | Tableau de bord `/dashboard` (KPIs + Atelier du jour + impayés €) | desktop | 🔄 |
| `captures/04-appointments-planning.png` | Agenda semaine `/appointments` (drag&drop) | desktop | ✅ |
| `captures/05-client-detail.png` | Fiche client `/clients/:id` (onglets) | desktop | ✅ |
| `captures/07-or-detail.png` | Fiche OR `/repair-orders/:id` | desktop | ✅ |
| `captures/08-invoice-pdf.png` | Facture PDF (page 1) | desktop | ✅ |
| `captures/09-portal-home.png` | Portail client `/mon-espace` (nav réduite à 4) | desktop | 🔄 |
| `captures/10-garage-page.png` | Page garage publique `/garage/:slug` | desktop | ✅ |
| `captures/12-recap-caisse.png` | Vue journée `/jour` — **carte Récap caisse** | desktop | 🆕 |
| `captures/14-admin-garages.png` | Admin `/admin/garages` (multi-ateliers + Modules) | desktop | 🆕 |
| `captures/13-mobile-dashboard.png` | Dashboard mobile | mobile | ✅ |
| `captures/13-mobile-appointments.png` | Agenda mobile | mobile | ✅ |
| `captures/13-booking-mobile-slot.png` | Réservation en ligne mobile (choix créneau) | mobile | ✅ |

---

## 2) guide.html  (Guide utilisateur — le plus complet)

### Connexion & navigation
| Fichier | Écran / URL | Device | Statut |
|---|---|---|---|
| `captures/02-login.png` | `/login` | desktop | ✅ |
| `captures/00-navigation.png` | Sidebar dépliée (back-office) | desktop | 🆕 |

### Tableau de bord & journée
| Fichier | Écran / URL | Device | Statut |
|---|---|---|---|
| `captures/03-dashboard.png` | `/dashboard` | desktop | 🔄 |
| `captures/03-accueil-rapide.png` | `/dashboard` — **modale Accueil rapide** (plaque → OR) | desktop | 🆕 |
| `captures/12-day-overview.png` | `/jour` — vue journée complète (RDV + OR actifs) | desktop | 🔄 |
| `captures/12-recap-caisse.png` | `/jour` — **carte Récap caisse** (zoom) | desktop | 🆕 |

### Rendez-vous
| Fichier | Écran / URL | Device | Statut |
|---|---|---|---|
| `captures/04-appointments-list.png` | `/appointments/list` (actions inline) | desktop | ✅ |
| `captures/04-appointments-planning.png` | `/appointments` (semaine) | desktop | ✅ |
| `captures/04-appointments-form.png` | `/appointments/new` | desktop | ✅ |
| `captures/04-appointments-detail.png` | `/appointments/:id` (+ messagerie) | desktop | ✅ |

### Clients
| Fichier | Écran / URL | Device | Statut |
|---|---|---|---|
| `captures/05-clients-list.png` | `/clients` | desktop | ✅ |
| `captures/05-client-detail.png` | `/clients/:id` | desktop | ✅ |
| `captures/05-client-form.png` | `/clients/new` — **aides de saisie tél/CP** | desktop | 🆕 |

### Véhicules & PV de réception
| Fichier | Écran / URL | Device | Statut |
|---|---|---|---|
| `captures/06-vehicle-list.png` | `/vehicles` | desktop | 🆕 |
| `captures/06-vehicle-detail.png` | `/vehicles/:id` (timeline) | desktop | ✅ |
| `captures/06-vehicle-form.png` | `/vehicles/new` — **hints + majuscules auto** | desktop | 🆕 |
| `captures/06-reception-auto.png` | `/vehicles/:id/reception` — checklist **AUTO** (flashcard "Tout OK") | desktop ou mobile | 🆕 |
| `captures/06-reception-moto.png` | Réception checklist **MOTO** | desktop ou mobile | 🆕 |
| `captures/06-reception-cycle.png` | Réception checklist **CYCLE** | desktop ou mobile | 🆕 |

### Ordres de réparation
| Fichier | Écran / URL | Device | Statut |
|---|---|---|---|
| `captures/07-or-list.png` | `/repair-orders` | desktop | ✅ |
| `captures/07-or-form.png` | `/repair-orders/new` | desktop | ✅ |
| `captures/07-or-detail.png` | `/repair-orders/:id` (+ modale de clôture km) | desktop | ✅ |
| `captures/07-or-inspection.png` | `/repair-orders/:id/inspection` | desktop | ✅ |
| `captures/07-or-flashcard.png` | Inspection mode flashcard | mobile | ✅ |
| `captures/07-or-pdf.png` | OR PDF (page 1) | desktop | ✅ |

### Devis
| Fichier | Écran / URL | Device | Statut |
|---|---|---|---|
| `captures/08-quotes-list.png` | `/quotes` | desktop | ✅ |
| `captures/08-quote-form.png` | `/quotes/new` | desktop | ✅ |
| `captures/08-quote-detail.png` | `/quotes/:id` — **signature électronique** | desktop | 🆕 |
| `captures/08-quote-pdf.png` | Devis PDF (page 1) | desktop | ✅ |

### Factures
| Fichier | Écran / URL | Device | Statut |
|---|---|---|---|
| `captures/08-invoice-list.png` | `/invoices` | desktop | ✅ |
| `captures/08-invoice-detail.png` | `/invoices/:id` — fiche + boutons d'action | desktop | 🆕 |
| `captures/08-invoice-actions.png` | Facture — **modales Payer / Acompte / Solder / Avoir** (montage ou 1 modale) | desktop | 🆕 |
| `captures/08-invoice-pdf.png` | Facture PDF (page 1) | desktop | ✅ |

### Paramètres
| Fichier | Écran / URL | Device | Statut |
|---|---|---|---|
| `captures/11-settings-garage.png` | `/settings/garage` — **+ bloc coordonnées bancaires guidé** | desktop | 🔄 |
| `captures/11-settings-services.png` | Paramètres > Services | desktop | ✅ |
| `captures/11-settings-hours.png` | `/settings/closure-days` ou horaires | desktop | ✅ |
| `captures/11-settings-availabilities.png` | `/settings/availabilities` (champ "Simultanés") | desktop | 🆕 |
| `captures/11-settings-mechanics.png` | `/settings/mechanics` | desktop | 🆕 |
| `captures/11-settings-catalog.png` | Paramètres > Catalogue pièces | desktop | 🆕 |
| `captures/11-settings-or-template.png` | Paramètres > Templates OR | desktop | 🆕 |
| `captures/11-settings-control-template.png` | Paramètres > Template de contrôle | desktop | 🆕 |
| `captures/11-settings-automations.png` | `/settings/automations` — **+ toggles relances impayées J3/J7/J14/J30** | desktop | 🔄 |
| `captures/11-settings-emails-log.png` | Paramètres > Journal des emails | desktop | 🆕 |
| `captures/11-settings-rgpd.png` | Paramètres > onglet RGPD (registre PDF) | desktop | 🆕 |

### Portail client (vu côté client)
| Fichier | Écran / URL | Device | Statut |
|---|---|---|---|
| `captures/09-portal-home.png` | `/mon-espace` (nav 4 entrées) | desktop | 🔄 |
| `captures/09-portal-documents.png` | `/mon-espace/documents` (devis+factures+OR unifiés) | desktop | 🆕 |

### Administration plateforme (entièrement nouveau)
| Fichier | Écran / URL | Device | Statut |
|---|---|---|---|
| `captures/14-admin-dashboard.png` | `/admin/dashboard` (stats plateforme) | desktop | 🆕 |
| `captures/14-admin-garages.png` | `/admin/garages` (liste + bouton Gérer) | desktop | 🆕 |
| `captures/14-admin-garage-clients.png` | `/admin/garages/:id` — **onglet Clients** (suppr./restaurer) | desktop | 🆕 |
| `captures/14-admin-garage-vehicles.png` | `/admin/garages/:id` — **onglet Véhicules** | desktop | 🆕 |
| `captures/14-admin-garage-modules.png` | Admin — modules par garage (toggles) | desktop | 🆕 |
| `captures/14-admin-users.png` | `/admin/users` | desktop | 🆕 |
| `captures/14-admin-workshop-requests.png` | `/admin/workshop-requests` | desktop | 🆕 |
| `captures/14-admin-communications.png` | `/admin/communications` (email-stats) | desktop | 🆕 |

---

## 3) onboarding.html  (Guide d'onboarding — premiers pas)

| Fichier | Écran / URL | Device | Statut |
|---|---|---|---|
| `captures/00-inscription.png` | `/inscription` (formulaire pro) | desktop | 🆕 |
| `captures/02-first-connection.png` | `/auth/first-connection` (définir mot de passe) | desktop | 🆕 |
| `captures/00-onboarding-wizard-1.png` | `/onboarding` — étape 1 (infos atelier) | desktop | 🆕 |
| `captures/00-onboarding-wizard-2.png` | `/onboarding` — étape 2 (services / horaires) | desktop | 🆕 |
| `captures/00-onboarding-wizard-3.png` | `/onboarding` — étape finale (récap) | desktop | 🆕 |
| `captures/11-settings-services.png` | Configurer ses prestations | desktop | ✅ |
| `captures/11-settings-hours.png` | Configurer ses horaires | desktop | ✅ |
| `captures/11-settings-availabilities.png` | Configurer ses disponibilités | desktop | 🆕 |
| `captures/11-settings-automations.png` | Activer les automatisations | desktop | 🔄 |
| `captures/10-garage-page.png` | Sa page de réservation publique | desktop | ✅ |
| `captures/10-garage-qr.png` | Page garage — **QR code de réservation** (zoom) | desktop | 🆕 |
| `captures/04-appointments-form.png` | Première prise de RDV | desktop | ✅ |
| `captures/07-or-detail.png` | Premier OR | desktop | ✅ |
| `captures/08-invoice-pdf.png` | Première facture | desktop | ✅ |
| `captures/13-mobile-reception.png` | PV de réception sur mobile (terrain) | mobile | 🆕 |

---

### Total
- **À refaire (🔄)** : ~6
- **Nouvelles (🆕)** : ~33
- **Réutilisables (✅)** : ~25

> Astuce : si tu veux automatiser, je peux te fournir un script Playwright qui ouvre l'app en local avec des données de démo et génère ces ~64 captures (desktop + mobile) en une commande.
