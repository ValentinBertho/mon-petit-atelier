-- =============================================================================
-- SCRIPT DE DONNÉES DE TEST - Mon Petit Atelier
-- =============================================================================
-- Description : Jeu de données complet pour présentation / démonstration
-- Base        : PostgreSQL
-- Usage       : Exécuter depuis PgAdmin (Query Tool) sur la base de dev
--
-- IMPORTANT : Ce script suppose que le schéma Liquibase est déjà appliqué.
-- Pour repartir d'une base propre, exécuter d'abord le bloc TRUNCATE ci-dessous.
-- =============================================================================

-- -----------------------------------------------------------------------------
-- 0. NETTOYAGE (optionnel — décommenter pour repartir à zéro)
-- -----------------------------------------------------------------------------
/*
TRUNCATE TABLE
    audit_logs,
    notifications,
    appointment_messages,
    invoice_lines,
    invoices,
    repair_order_lines,
    repair_orders,
    quote_lines,
    quotes,
    appointments,
    slot_reservations,
    closure_days,
    availabilities,
    garage_services,
    vehicles,
    client_garages,
    clients,
    verification_tokens,
    users,
    garages,
    workshop_creation_requests
CASCADE;
*/

-- =============================================================================
-- 1. GARAGES
-- =============================================================================

INSERT INTO garages (
    id, name, siret, address_line1, address_line2, zip_code, city,
    phone, email, description, slug, logo_url, active, garage_type,
    subscription_plan, default_tva_rate, allowed_tva_rates,
    created_at, updated_at
) VALUES
-- Garage principal AUTO
(
    'aaaaaaaa-0001-0001-0001-000000000001',
    'Garage Martin & Fils',
    '12345678900012',
    '42 rue de la Mécanique', NULL, '69003', 'Lyon',
    '04 72 00 11 22', 'contact@garage-martin.fr',
    'Votre garage de confiance depuis 1985. Toutes marques, révisions, réparations.',
    'garage-martin-et-fils',
    NULL, TRUE, 'AUTO',
    'PREMIUM', 20.00, '20.00,10.00,5.50,0.00',
    NOW() - INTERVAL '2 years', NOW()
),
-- Garage CYCLE (vélos / motos)
(
    'aaaaaaaa-0001-0001-0001-000000000002',
    'Atelier Deux Roues Bertrand',
    '98765432100034',
    '8 avenue des Cyclistes', NULL, '75011', 'Paris',
    '01 43 00 55 66', 'contact@deuxroues-bertrand.fr',
    'Spécialiste vélos et motos électriques. Réparations rapides.',
    'atelier-deux-roues-bertrand',
    NULL, TRUE, 'CYCLE',
    'STANDARD', 20.00, '20.00,10.00,5.50,0.00',
    NOW() - INTERVAL '1 year', NOW()
),
-- Garage MULTI (auto + cycle)
(
    'aaaaaaaa-0001-0001-0001-000000000003',
    'Auto-Moto Express Bordeaux',
    '55544433300056',
    '156 cours de la Marne', NULL, '33000', 'Bordeaux',
    '05 56 00 77 88', 'hello@automoto-express.fr',
    'Garage multiservice : voitures, motos, scooters. Devis gratuit.',
    'auto-moto-express-bordeaux',
    NULL, TRUE, 'MULTI',
    'BASIC', 20.00, '20.00,10.00,5.50,0.00',
    NOW() - INTERVAL '6 months', NOW()
);


-- =============================================================================
-- 2. USERS (mot de passe = "Password123!" haché BCrypt — à adapter si besoin)
-- =============================================================================
-- Hash BCrypt pour "Password123!" (cost 12)
-- $2a$12$Kix96kBpGNhEWj.0rF6K2eM5z3OQhMa3qVWVn8bXkN/WUY1pDNnLi

INSERT INTO users (
    id, email, password, first_name, last_name, phone, role, enabled,
    garage_id, created_at, updated_at
) VALUES
-- ADMIN global
(
    'bbbbbbbb-0002-0002-0002-000000000001',
    'admin@monpetitatelier.fr',
    '$2a$12$Kix96kBpGNhEWj.0rF6K2eM5z3OQhMa3qVWVn8bXkN/WUY1pDNnLi',
    'Sophie', 'Administrateur',
    '06 00 00 00 01', 'ADMIN', TRUE,
    NULL, NOW() - INTERVAL '2 years', NOW()
),
-- GARAGE_OWNER — Garage Martin
(
    'bbbbbbbb-0002-0002-0002-000000000002',
    'martin@garage-martin.fr',
    '$2a$12$Kix96kBpGNhEWj.0rF6K2eM5z3OQhMa3qVWVn8bXkN/WUY1pDNnLi',
    'Jacques', 'Martin',
    '06 72 00 11 23', 'GARAGE_OWNER', TRUE,
    'aaaaaaaa-0001-0001-0001-000000000001', NOW() - INTERVAL '2 years', NOW()
),
-- MECHANIC — Garage Martin
(
    'bbbbbbbb-0002-0002-0002-000000000003',
    'lucas.dupont@garage-martin.fr',
    '$2a$12$Kix96kBpGNhEWj.0rF6K2eM5z3OQhMa3qVWVn8bXkN/WUY1pDNnLi',
    'Lucas', 'Dupont',
    '06 72 00 11 24', 'MECHANIC', TRUE,
    'aaaaaaaa-0001-0001-0001-000000000001', NOW() - INTERVAL '18 months', NOW()
),
-- MECHANIC 2 — Garage Martin
(
    'bbbbbbbb-0002-0002-0002-000000000004',
    'emma.lefebvre@garage-martin.fr',
    '$2a$12$Kix96kBpGNhEWj.0rF6K2eM5z3OQhMa3qVWVn8bXkN/WUY1pDNnLi',
    'Emma', 'Lefebvre',
    '06 72 00 11 25', 'MECHANIC', TRUE,
    'aaaaaaaa-0001-0001-0001-000000000001', NOW() - INTERVAL '12 months', NOW()
),
-- GARAGE_OWNER — Deux Roues Bertrand
(
    'bbbbbbbb-0002-0002-0002-000000000005',
    'bertrand@deuxroues-bertrand.fr',
    '$2a$12$Kix96kBpGNhEWj.0rF6K2eM5z3OQhMa3qVWVn8bXkN/WUY1pDNnLi',
    'Théo', 'Bertrand',
    '06 43 00 55 67', 'GARAGE_OWNER', TRUE,
    'aaaaaaaa-0001-0001-0001-000000000002', NOW() - INTERVAL '1 year', NOW()
),
-- GARAGE_OWNER — Auto-Moto Express
(
    'bbbbbbbb-0002-0002-0002-000000000006',
    'owner@automoto-express.fr',
    '$2a$12$Kix96kBpGNhEWj.0rF6K2eM5z3OQhMa3qVWVn8bXkN/WUY1pDNnLi',
    'Clara', 'Rousseau',
    '06 56 00 77 89', 'GARAGE_OWNER', TRUE,
    'aaaaaaaa-0001-0001-0001-000000000003', NOW() - INTERVAL '6 months', NOW()
),
-- CLIENT user (lié à un client)
(
    'bbbbbbbb-0002-0002-0002-000000000007',
    'paul.renard@email.fr',
    '$2a$12$Kix96kBpGNhEWj.0rF6K2eM5z3OQhMa3qVWVn8bXkN/WUY1pDNnLi',
    'Paul', 'Renard',
    '06 11 22 33 44', 'CLIENT', TRUE,
    NULL, NOW() - INTERVAL '14 months', NOW()
),
(
    'bbbbbbbb-0002-0002-0002-000000000008',
    'marie.nguyen@email.fr',
    '$2a$12$Kix96kBpGNhEWj.0rF6K2eM5z3OQhMa3qVWVn8bXkN/WUY1pDNnLi',
    'Marie', 'Nguyen',
    '06 22 33 44 55', 'CLIENT', TRUE,
    NULL, NOW() - INTERVAL '10 months', NOW()
);


-- =============================================================================
-- 3. CLIENTS
-- =============================================================================

INSERT INTO clients (
    id, first_name, last_name, email, phone,
    address_line1, zip_code, city, notes,
    consent_given, consent_date, marketing_consent,
    preferred_communication_channel, anonymized,
    user_id, created_at, updated_at
) VALUES
(
    'cccccccc-0003-0003-0003-000000000001',
    'Paul', 'Renard',
    'paul.renard@email.fr', '06 11 22 33 44',
    '5 rue des Lilas', '69006', 'Lyon',
    'Client fidèle depuis 3 ans. Préfère les créneaux du matin.',
    TRUE, NOW() - INTERVAL '14 months', FALSE,
    'EMAIL', FALSE,
    'bbbbbbbb-0002-0002-0002-000000000007',
    NOW() - INTERVAL '14 months', NOW()
),
(
    'cccccccc-0003-0003-0003-000000000002',
    'Marie', 'Nguyen',
    'marie.nguyen@email.fr', '06 22 33 44 55',
    '12 allée des Roses', '69003', 'Lyon',
    NULL,
    TRUE, NOW() - INTERVAL '10 months', TRUE,
    'SMS', FALSE,
    'bbbbbbbb-0002-0002-0002-000000000008',
    NOW() - INTERVAL '10 months', NOW()
),
(
    'cccccccc-0003-0003-0003-000000000003',
    'Antoine', 'Moreau',
    'antoine.moreau@email.fr', '06 33 44 55 66',
    '27 boulevard Victor Hugo', '69002', 'Lyon',
    'A une Tesla Model 3 et un vélo électrique Specialized.',
    TRUE, NOW() - INTERVAL '8 months', TRUE,
    'EMAIL', FALSE,
    NULL,
    NOW() - INTERVAL '8 months', NOW()
),
(
    'cccccccc-0003-0003-0003-000000000004',
    'Isabelle', 'Petit',
    'isabelle.petit@email.fr', '06 44 55 66 77',
    '3 rue Gambetta', '69001', 'Lyon',
    'Cliente professionnelle - flotte de 3 véhicules utilitaires.',
    TRUE, NOW() - INTERVAL '5 months', FALSE,
    'PHONE', FALSE,
    NULL,
    NOW() - INTERVAL '5 months', NOW()
),
(
    'cccccccc-0003-0003-0003-000000000005',
    'Kevin', 'Bernard',
    'kevin.bernard@email.fr', '06 55 66 77 88',
    '88 rue de la Paix', '75009', 'Paris',
    NULL,
    TRUE, NOW() - INTERVAL '3 months', FALSE,
    'EMAIL', FALSE,
    NULL,
    NOW() - INTERVAL '3 months', NOW()
);


-- =============================================================================
-- 4. ASSOCIATION CLIENTS <-> GARAGES
-- =============================================================================

INSERT INTO client_garages (client_id, garage_id) VALUES
('cccccccc-0003-0003-0003-000000000001', 'aaaaaaaa-0001-0001-0001-000000000001'),
('cccccccc-0003-0003-0003-000000000002', 'aaaaaaaa-0001-0001-0001-000000000001'),
('cccccccc-0003-0003-0003-000000000003', 'aaaaaaaa-0001-0001-0001-000000000001'),
('cccccccc-0003-0003-0003-000000000003', 'aaaaaaaa-0001-0001-0001-000000000002'), -- multi-garage
('cccccccc-0003-0003-0003-000000000004', 'aaaaaaaa-0001-0001-0001-000000000001'),
('cccccccc-0003-0003-0003-000000000005', 'aaaaaaaa-0001-0001-0001-000000000002');


-- =============================================================================
-- 5. VÉHICULES
-- =============================================================================

INSERT INTO vehicles (
    id, registration_number, serial_number, vehicle_type,
    brand, model, year, vin, fuel_type, mileage,
    next_mot_date, next_service_date, notes,
    client_id, garage_id, created_at, updated_at
) VALUES
-- Paul Renard
(
    'dddddddd-0004-0004-0004-000000000001',
    'AB-123-CD', 'SER001', 'AUTO',
    'Renault', 'Clio V', 2020, 'VF1RJA00064123456', 'ESSENCE', 45000,
    '2027-09-15', '2026-11-15',
    'Révision faite en mars 2026.',
    'cccccccc-0003-0003-0003-000000000001',
    'aaaaaaaa-0001-0001-0001-000000000001',
    NOW() - INTERVAL '14 months', NOW()
),
-- Marie Nguyen
(
    'dddddddd-0004-0004-0004-000000000002',
    'EF-456-GH', 'SER002', 'AUTO',
    'Peugeot', '308 SW', 2019, 'VF3LCBHZBJS123789', 'DIESEL', 78500,
    '2026-11-20', '2027-05-20',
    'Courroie de distribution à surveiller.',
    'cccccccc-0003-0003-0003-000000000002',
    'aaaaaaaa-0001-0001-0001-000000000001',
    NOW() - INTERVAL '10 months', NOW()
),
-- Antoine Moreau — voiture
(
    'dddddddd-0004-0004-0004-000000000003',
    'IJ-789-KL', 'SER003', 'AUTO',
    'Tesla', 'Model 3', 2022, '5YJ3E1EA7NF123456', 'ELECTRIQUE', 32000,
    '2028-04-10', '2027-10-10',
    'Véhicule électrique — pas de révision huile.',
    'cccccccc-0003-0003-0003-000000000003',
    'aaaaaaaa-0001-0001-0001-000000000001',
    NOW() - INTERVAL '8 months', NOW()
),
-- Antoine Moreau — vélo électrique
(
    'dddddddd-0004-0004-0004-000000000004',
    NULL, 'SER004', 'CYCLE',
    'Specialized', 'Turbo Vado 4.0', 2023, NULL, 'ELECTRIQUE', 5200,
    NULL, '2026-12-01',
    NULL,
    'cccccccc-0003-0003-0003-000000000003',
    'aaaaaaaa-0001-0001-0001-000000000002',
    NOW() - INTERVAL '8 months', NOW()
),
-- Isabelle Petit — utilitaire 1
(
    'dddddddd-0004-0004-0004-000000000005',
    'MN-321-OP', 'SER005', 'AUTO',
    'Citroën', 'Berlingo', 2021, 'VF7GEK7HADJ123111', 'DIESEL', 95000,
    '2027-07-30', '2026-11-28',
    'Utilitaire pro — vidange tous les 20 000 km.',
    'cccccccc-0003-0003-0003-000000000004',
    'aaaaaaaa-0001-0001-0001-000000000001',
    NOW() - INTERVAL '5 months', NOW()
),
-- Kevin Bernard — moto
(
    'dddddddd-0004-0004-0004-000000000006',
    'QR-654-ST', 'SER006', 'CYCLE',
    'Yamaha', 'MT-07', 2021, 'JYARM28E41A123456', 'ESSENCE', 18000,
    '2027-08-15', '2027-02-15',
    NULL,
    'cccccccc-0003-0003-0003-000000000005',
    'aaaaaaaa-0001-0001-0001-000000000002',
    NOW() - INTERVAL '3 months', NOW()
);


-- =============================================================================
-- 6. SERVICES DU GARAGE
-- =============================================================================

INSERT INTO garage_services (
    id, name, description, duration_minutes, estimated_price,
    active, garage_id, created_at, updated_at
) VALUES
-- Services Garage Martin
(
    'eeeeeeee-0005-0005-0005-000000000001',
    'Révision complète',
    'Vidange, filtres, vérification des niveaux et des freins.',
    90, 149.90, TRUE,
    'aaaaaaaa-0001-0001-0001-000000000001', NOW() - INTERVAL '2 years', NOW()
),
(
    'eeeeeeee-0005-0005-0005-000000000002',
    'Changement de pneus (x4)',
    'Démontage, montage et équilibrage de 4 pneus.',
    60, 79.90, TRUE,
    'aaaaaaaa-0001-0001-0001-000000000001', NOW() - INTERVAL '2 years', NOW()
),
(
    'eeeeeeee-0005-0005-0005-000000000003',
    'Diagnostic électronique',
    'Lecture des codes défauts, rapport complet.',
    30, 49.90, TRUE,
    'aaaaaaaa-0001-0001-0001-000000000001', NOW() - INTERVAL '2 years', NOW()
),
(
    'eeeeeeee-0005-0005-0005-000000000004',
    'Remplacement plaquettes de frein',
    'Remplacement des plaquettes avant ou arrière.',
    60, 129.00, TRUE,
    'aaaaaaaa-0001-0001-0001-000000000001', NOW() - INTERVAL '2 years', NOW()
),
(
    'eeeeeeee-0005-0005-0005-000000000005',
    'Contrôle technique préparatoire',
    'Inspection complète avant le contrôle technique officiel.',
    60, 59.90, TRUE,
    'aaaaaaaa-0001-0001-0001-000000000001', NOW() - INTERVAL '2 years', NOW()
),
-- Services Deux Roues Bertrand
(
    'eeeeeeee-0005-0005-0005-000000000006',
    'Révision vélo / trottinette',
    'Freins, dérailleur, chaîne, gonflage.',
    45, 49.00, TRUE,
    'aaaaaaaa-0001-0001-0001-000000000002', NOW() - INTERVAL '1 year', NOW()
),
(
    'eeeeeeee-0005-0005-0005-000000000007',
    'Diagnostic batterie VAE',
    'Test de la batterie et du moteur d''assistance électrique.',
    30, 35.00, TRUE,
    'aaaaaaaa-0001-0001-0001-000000000002', NOW() - INTERVAL '1 year', NOW()
);


-- =============================================================================
-- 7. DISPONIBILITÉS (horaires d'ouverture)
-- =============================================================================

INSERT INTO availabilities (
    id, day_of_week, start_time, end_time, slot_duration_minutes,
    max_concurrent_appointments, active, garage_id, created_at, updated_at
) VALUES
-- Garage Martin — Lun à Ven 8h-18h, Sam 8h-12h
('ffffffff-0006-0006-0006-000000000001', 'MONDAY',    '08:00', '18:00', 30, 2, TRUE, 'aaaaaaaa-0001-0001-0001-000000000001', NOW(), NOW()),
('ffffffff-0006-0006-0006-000000000002', 'TUESDAY',   '08:00', '18:00', 30, 2, TRUE, 'aaaaaaaa-0001-0001-0001-000000000001', NOW(), NOW()),
('ffffffff-0006-0006-0006-000000000003', 'WEDNESDAY', '08:00', '18:00', 30, 2, TRUE, 'aaaaaaaa-0001-0001-0001-000000000001', NOW(), NOW()),
('ffffffff-0006-0006-0006-000000000004', 'THURSDAY',  '08:00', '18:00', 30, 2, TRUE, 'aaaaaaaa-0001-0001-0001-000000000001', NOW(), NOW()),
('ffffffff-0006-0006-0006-000000000005', 'FRIDAY',    '08:00', '17:00', 30, 2, TRUE, 'aaaaaaaa-0001-0001-0001-000000000001', NOW(), NOW()),
('ffffffff-0006-0006-0006-000000000006', 'SATURDAY',  '08:00', '12:00', 30, 1, TRUE, 'aaaaaaaa-0001-0001-0001-000000000001', NOW(), NOW()),
-- Deux Roues Bertrand — Mar à Sam 9h-19h
('ffffffff-0006-0006-0006-000000000007', 'TUESDAY',   '09:00', '19:00', 45, 1, TRUE, 'aaaaaaaa-0001-0001-0001-000000000002', NOW(), NOW()),
('ffffffff-0006-0006-0006-000000000008', 'WEDNESDAY', '09:00', '19:00', 45, 1, TRUE, 'aaaaaaaa-0001-0001-0001-000000000002', NOW(), NOW()),
('ffffffff-0006-0006-0006-000000000009', 'THURSDAY',  '09:00', '19:00', 45, 1, TRUE, 'aaaaaaaa-0001-0001-0001-000000000002', NOW(), NOW()),
('ffffffff-0006-0006-0006-000000000010', 'FRIDAY',    '09:00', '19:00', 45, 1, TRUE, 'aaaaaaaa-0001-0001-0001-000000000002', NOW(), NOW()),
('ffffffff-0006-0006-0006-000000000011', 'SATURDAY',  '09:00', '17:00', 45, 1, TRUE, 'aaaaaaaa-0001-0001-0001-000000000002', NOW(), NOW());


-- =============================================================================
-- 8. JOURS DE FERMETURE
-- =============================================================================

INSERT INTO closure_days (id, closure_date, reason, garage_id, created_at, updated_at) VALUES
('11111111-0007-0007-0007-000000000001', '2026-07-14', 'Fête Nationale',     'aaaaaaaa-0001-0001-0001-000000000001', NOW(), NOW()),
('11111111-0007-0007-0007-000000000002', '2026-08-03', 'Fermeture estivale', 'aaaaaaaa-0001-0001-0001-000000000001', NOW(), NOW()),
('11111111-0007-0007-0007-000000000003', '2026-08-04', 'Fermeture estivale', 'aaaaaaaa-0001-0001-0001-000000000001', NOW(), NOW()),
('11111111-0007-0007-0007-000000000004', '2026-11-11', 'Armistice',          'aaaaaaaa-0001-0001-0001-000000000001', NOW(), NOW()),
('11111111-0007-0007-0007-000000000005', '2026-12-25', 'Noël',               'aaaaaaaa-0001-0001-0001-000000000001', NOW(), NOW()),
('11111111-0007-0007-0007-000000000006', '2026-07-14', 'Fête Nationale',     'aaaaaaaa-0001-0001-0001-000000000002', NOW(), NOW());


-- =============================================================================
-- 9. CATALOGUE ATELIER
-- =============================================================================

INSERT INTO garage_services (
    id, name, description, price_ht, tva_rate,
    line_type, active, garage_id, created_at, updated_at
) VALUES
('22222222-0008-0008-0008-000000000001', 'Huile moteur 5W40 (5L)',  'Huile synthétique Castrol EDGE',     25.00, 20.00, 'PART',  TRUE, 'aaaaaaaa-0001-0001-0001-000000000001', NOW(), NOW()),
('22222222-0008-0008-0008-000000000002', 'Filtre à huile',          'Filtre huile compatible toutes marques', 8.50, 20.00, 'PART',  TRUE, 'aaaaaaaa-0001-0001-0001-000000000001', NOW(), NOW()),
('22222222-0008-0008-0008-000000000003', 'Filtre à air',            NULL,                                  12.00, 20.00, 'PART',  TRUE, 'aaaaaaaa-0001-0001-0001-000000000001', NOW(), NOW()),
('22222222-0008-0008-0008-000000000004', 'Filtre habitacle',        NULL,                                   9.00, 20.00, 'PART',  TRUE, 'aaaaaaaa-0001-0001-0001-000000000001', NOW(), NOW()),
('22222222-0008-0008-0008-000000000005', 'Plaquettes frein avant',  'Jeu de 4 plaquettes avant',           45.00, 20.00, 'PART',  TRUE, 'aaaaaaaa-0001-0001-0001-000000000001', NOW(), NOW()),
('22222222-0008-0008-0008-000000000006', 'Main d''œuvre (/ heure)', 'Taux horaire atelier',                65.00, 20.00, 'LABOR', TRUE, 'aaaaaaaa-0001-0001-0001-000000000001', NOW(), NOW()),
('22222222-0008-0008-0008-000000000007', 'Plaquettes frein vélo',   'Plaquettes compatibles Shimano',       8.00, 20.00, 'PART',  TRUE, 'aaaaaaaa-0001-0001-0001-000000000002', NOW(), NOW()),
('22222222-0008-0008-0008-000000000008', 'Câble de frein',          NULL,                                   5.50, 20.00, 'PART',  TRUE, 'aaaaaaaa-0001-0001-0001-000000000002', NOW(), NOW()),
('22222222-0008-0008-0008-000000000009', 'Main d''œuvre cycle',     'Taux horaire atelier cycle',          45.00, 20.00, 'LABOR', TRUE, 'aaaaaaaa-0001-0001-0001-000000000002', NOW(), NOW());

-- Une seule liste de prix (migration 086) : pièces et main d'œuvre ne se réservent pas, et chaque
-- ligne porte son prix HT et son prix TTC.
UPDATE garage_services SET bookable = FALSE, estimated_price = price_ht + ROUND(price_ht * tva_rate / 100, 2)
WHERE duration_minutes IS NULL;
UPDATE garage_services SET price_ht = ROUND(estimated_price / (1 + tva_rate / 100), 2)
WHERE price_ht IS NULL;


-- =============================================================================
-- 10. RENDEZ-VOUS
-- =============================================================================

INSERT INTO appointments (
    id, start_time, end_time, status, notes, client_notes,
    garage_id, client_id, vehicle_id, service_id, mechanic_id,
    created_at, updated_at
) VALUES
-- Passé — COMPLETED
(
    '33333333-0009-0009-0009-000000000001',
    NOW() - INTERVAL '45 days' + INTERVAL '9 hours',
    NOW() - INTERVAL '45 days' + INTERVAL '10 hours 30 minutes',
    'COMPLETED',
    'Révision complète effectuée. Filtre habitacle changé en plus.',
    'Je voudrais aussi vérifier la clim si possible.',
    'aaaaaaaa-0001-0001-0001-000000000001',
    'cccccccc-0003-0003-0003-000000000001',
    'dddddddd-0004-0004-0004-000000000001',
    'eeeeeeee-0005-0005-0005-000000000001',
    'bbbbbbbb-0002-0002-0002-000000000003',
    NOW() - INTERVAL '50 days', NOW() - INTERVAL '45 days'
),
-- Passé — COMPLETED (avec facture)
(
    '33333333-0009-0009-0009-000000000002',
    NOW() - INTERVAL '30 days' + INTERVAL '14 hours',
    NOW() - INTERVAL '30 days' + INTERVAL '15 hours',
    'COMPLETED',
    'Diagnostic électronique et remplacement des plaquettes avant.',
    NULL,
    'aaaaaaaa-0001-0001-0001-000000000001',
    'cccccccc-0003-0003-0003-000000000002',
    'dddddddd-0004-0004-0004-000000000002',
    'eeeeeeee-0005-0005-0005-000000000003',
    'bbbbbbbb-0002-0002-0002-000000000004',
    NOW() - INTERVAL '35 days', NOW() - INTERVAL '30 days'
),
-- En cours — IN_PROGRESS
(
    '33333333-0009-0009-0009-000000000003',
    NOW() - INTERVAL '2 hours',
    NOW() + INTERVAL '30 minutes',
    'IN_PROGRESS',
    'Changement des 4 pneus été.',
    'Vous pouvez me proposer des pneus Michelin de préférence.',
    'aaaaaaaa-0001-0001-0001-000000000001',
    'cccccccc-0003-0003-0003-000000000003',
    'dddddddd-0004-0004-0004-000000000003',
    'eeeeeeee-0005-0005-0005-000000000002',
    'bbbbbbbb-0002-0002-0002-000000000003',
    NOW() - INTERVAL '3 days', NOW()
),
-- Confirmé — futur proche
(
    '33333333-0009-0009-0009-000000000004',
    NOW() + INTERVAL '2 days' + INTERVAL '10 hours',
    NOW() + INTERVAL '2 days' + INTERVAL '11 hours',
    'CONFIRMED',
    NULL,
    'Voyant moteur allumé depuis hier.',
    'aaaaaaaa-0001-0001-0001-000000000001',
    'cccccccc-0003-0003-0003-000000000004',
    'dddddddd-0004-0004-0004-000000000005',
    'eeeeeeee-0005-0005-0005-000000000003',
    'bbbbbbbb-0002-0002-0002-000000000004',
    NOW() - INTERVAL '1 day', NOW()
),
-- En attente — PENDING
(
    '33333333-0009-0009-0009-000000000005',
    NOW() + INTERVAL '7 days' + INTERVAL '9 hours',
    NOW() + INTERVAL '7 days' + INTERVAL '10 hours',
    'PENDING',
    NULL,
    NULL,
    'aaaaaaaa-0001-0001-0001-000000000001',
    'cccccccc-0003-0003-0003-000000000001',
    'dddddddd-0004-0004-0004-000000000001',
    'eeeeeeee-0005-0005-0005-000000000005',
    NULL,
    NOW() - INTERVAL '2 hours', NOW()
),
-- Annulé
(
    '33333333-0009-0009-0009-000000000006',
    NOW() - INTERVAL '10 days' + INTERVAL '11 hours',
    NOW() - INTERVAL '10 days' + INTERVAL '12 hours',
    'CANCELLED',
    'Annulé par le client.',
    NULL,
    'aaaaaaaa-0001-0001-0001-000000000001',
    'cccccccc-0003-0003-0003-000000000002',
    'dddddddd-0004-0004-0004-000000000002',
    'eeeeeeee-0005-0005-0005-000000000001',
    'bbbbbbbb-0002-0002-0002-000000000003',
    NOW() - INTERVAL '15 days', NOW() - INTERVAL '10 days'
),
-- RDV Deux Roues — CONFIRMED
(
    '33333333-0009-0009-0009-000000000007',
    NOW() + INTERVAL '3 days' + INTERVAL '14 hours',
    NOW() + INTERVAL '3 days' + INTERVAL '14 hours 45 minutes',
    'CONFIRMED',
    NULL,
    'La chaîne saute un peu en côte.',
    'aaaaaaaa-0001-0001-0001-000000000002',
    'cccccccc-0003-0003-0003-000000000005',
    'dddddddd-0004-0004-0004-000000000006',
    'eeeeeeee-0005-0005-0005-000000000006',
    NULL,
    NOW() - INTERVAL '1 day', NOW()
),
-- Futur — CONFIRMED (semaine prochaine)
(
    '33333333-0009-0009-0009-000000000008',
    NOW() + INTERVAL '10 days' + INTERVAL '8 hours 30 minutes',
    NOW() + INTERVAL '10 days' + INTERVAL '9 hours 30 minutes',
    'CONFIRMED',
    'Préparation contrôle technique — vérification freins et éclairage.',
    'Mon CT est dans 3 semaines.',
    'aaaaaaaa-0001-0001-0001-000000000001',
    'cccccccc-0003-0003-0003-000000000002',
    'dddddddd-0004-0004-0004-000000000002',
    'eeeeeeee-0005-0005-0005-000000000005',
    'bbbbbbbb-0002-0002-0002-000000000003',
    NOW() - INTERVAL '4 days', NOW()
),
-- Futur — PENDING (dans 2 semaines)
(
    '33333333-0009-0009-0009-000000000009',
    NOW() + INTERVAL '14 days' + INTERVAL '10 hours',
    NOW() + INTERVAL '14 days' + INTERVAL '11 hours',
    'PENDING',
    NULL,
    'Révision annuelle.',
    'aaaaaaaa-0001-0001-0001-000000000001',
    'cccccccc-0003-0003-0003-000000000003',
    'dddddddd-0004-0004-0004-000000000003',
    'eeeeeeee-0005-0005-0005-000000000001',
    NULL,
    NOW() - INTERVAL '1 day', NOW()
),
-- Passé récent — COMPLETED (il y a 10 jours)
(
    '33333333-0009-0009-0009-000000000010',
    NOW() - INTERVAL '10 days' + INTERVAL '9 hours',
    NOW() - INTERVAL '10 days' + INTERVAL '10 hours',
    'COMPLETED',
    'Remplacement des 4 plaquettes de frein. RAS.',
    NULL,
    'aaaaaaaa-0001-0001-0001-000000000001',
    'cccccccc-0003-0003-0003-000000000004',
    'dddddddd-0004-0004-0004-000000000005',
    'eeeeeeee-0005-0005-0005-000000000004',
    'bbbbbbbb-0002-0002-0002-000000000004',
    NOW() - INTERVAL '15 days', NOW() - INTERVAL '10 days'
);


-- =============================================================================
-- 11. MESSAGES DE RDV
-- =============================================================================

INSERT INTO appointment_messages (
    id, appointment_id, message, sender, user_id,
    read_by_client, read_by_garage, created_at, updated_at
) VALUES
(
    '44444444-0010-0010-0010-000000000001',
    '33333333-0009-0009-0009-000000000001',
    'Bonjour Paul, votre révision est confirmée pour demain à 9h. À bientôt !',
    'GARAGE', 'bbbbbbbb-0002-0002-0002-000000000002',
    TRUE, TRUE,
    NOW() - INTERVAL '51 days', NOW() - INTERVAL '51 days'
),
(
    '44444444-0010-0010-0010-000000000002',
    '33333333-0009-0009-0009-000000000001',
    'Merci, je serai là. Est-ce que vous faites aussi la vérification de la clim ?',
    'CLIENT', NULL,
    TRUE, TRUE,
    NOW() - INTERVAL '51 days' + INTERVAL '2 hours', NOW() - INTERVAL '51 days' + INTERVAL '2 hours'
),
(
    '44444444-0010-0010-0010-000000000003',
    '33333333-0009-0009-0009-000000000001',
    'Oui bien sûr, nous pouvons vérifier la climatisation. Comptez 15 min supplémentaires.',
    'GARAGE', 'bbbbbbbb-0002-0002-0002-000000000002',
    TRUE, TRUE,
    NOW() - INTERVAL '51 days' + INTERVAL '3 hours', NOW() - INTERVAL '51 days' + INTERVAL '3 hours'
),
(
    '44444444-0010-0010-0010-000000000004',
    '33333333-0009-0009-0009-000000000003',
    'Votre Clio est en cours de montage de pneus. Durée estimée : 30 min.',
    'GARAGE', 'bbbbbbbb-0002-0002-0002-000000000003',
    FALSE, TRUE,
    NOW() - INTERVAL '1 hour', NOW() - INTERVAL '1 hour'
);


-- =============================================================================
-- 12. DEVIS
-- =============================================================================

INSERT INTO quotes (
    id, quote_number, status, valid_until,
    total_ht, total_tva, total_ttc, notes,
    garage_id, client_id, vehicle_id, appointment_id,
    created_at, updated_at
) VALUES
-- Devis accepté (lié au RDV passé #2)
(
    '55555555-0011-0011-0011-000000000001',
    'DEV-2026-0001',
    'ACCEPTED', NOW() - INTERVAL '15 days',
    190.42, 38.08, 228.50, 'Devis plaquettes + diagnostic. Accepté par la cliente.',
    'aaaaaaaa-0001-0001-0001-000000000001',
    'cccccccc-0003-0003-0003-000000000002',
    'dddddddd-0004-0004-0004-000000000002',
    '33333333-0009-0009-0009-000000000002',
    NOW() - INTERVAL '40 days', NOW() - INTERVAL '35 days'
),
-- Devis envoyé (en attente de réponse)
(
    '55555555-0011-0011-0011-000000000002',
    'DEV-2026-0002',
    'SENT', NOW() + INTERVAL '25 days',
    341.67, 68.33, 410.00,
    'Remplacement courroie de distribution + kit complet.',
    'aaaaaaaa-0001-0001-0001-000000000001',
    'cccccccc-0003-0003-0003-000000000002',
    'dddddddd-0004-0004-0004-000000000002',
    NULL,
    NOW() - INTERVAL '3 days', NOW() - INTERVAL '3 days'
),
-- Devis brouillon
(
    '55555555-0011-0011-0011-000000000003',
    'DEV-2026-0003',
    'DRAFT', NOW() + INTERVAL '30 days',
    124.17, 24.83, 149.00, NULL,
    'aaaaaaaa-0001-0001-0001-000000000001',
    'cccccccc-0003-0003-0003-000000000004',
    'dddddddd-0004-0004-0004-000000000005',
    NULL,
    NOW() - INTERVAL '1 day', NOW() - INTERVAL '1 day'
),
-- Devis refusé
(
    '55555555-0011-0011-0011-000000000004',
    'DEV-2026-0004',
    'REFUSED', NOW() - INTERVAL '20 days',
    499.17, 99.83, 599.00,
    'Devis complet refusé, client souhaite un devis partiel.',
    'aaaaaaaa-0001-0001-0001-000000000001',
    'cccccccc-0003-0003-0003-000000000001',
    'dddddddd-0004-0004-0004-000000000001',
    NULL,
    NOW() - INTERVAL '60 days', NOW() - INTERVAL '55 days'
);

-- Lignes de devis — DEV-2026-0001
INSERT INTO quote_lines (
    id, description, quantity, unit_price_ht, tva_rate,
    total_ht, total_ttc, line_type, quote_id, created_at, updated_at
) VALUES
('66666666-0012-0012-0012-000000000001', 'Diagnostic électronique',      1,  41.58, 20.00,  41.58,  49.90, 'LABOR', '55555555-0011-0011-0011-000000000001', NOW(), NOW()),
('66666666-0012-0012-0012-000000000002', 'Plaquettes frein avant (jeu)', 1,  45.00, 20.00,  45.00,  54.00, 'PART',  '55555555-0011-0011-0011-000000000001', NOW(), NOW()),
('66666666-0012-0012-0012-000000000003', 'Main d''œuvre pose plaquettes', 1, 87.50, 20.00,  87.50, 105.00, 'LABOR', '55555555-0011-0011-0011-000000000001', NOW(), NOW()),
('66666666-0012-0012-0012-000000000004', 'Liquide de frein DOT 4',        1, 16.33, 20.00,  16.33,  19.60, 'PART',  '55555555-0011-0011-0011-000000000001', NOW(), NOW());

-- Lignes de devis — DEV-2026-0002
INSERT INTO quote_lines (
    id, description, quantity, unit_price_ht, tva_rate,
    total_ht, total_ttc, line_type, quote_id, created_at, updated_at
) VALUES
('66666666-0012-0012-0012-000000000005', 'Kit courroie de distribution', 1, 185.00, 20.00, 185.00, 222.00, 'PART',  '55555555-0011-0011-0011-000000000002', NOW(), NOW()),
('66666666-0012-0012-0012-000000000006', 'Main d''œuvre courroie (2h)',  1, 130.00, 20.00, 130.00, 156.00, 'LABOR', '55555555-0011-0011-0011-000000000002', NOW(), NOW()),
('66666666-0012-0012-0012-000000000007', 'Pompe à eau',                  1,  26.67, 20.00,  26.67,  32.00, 'PART',  '55555555-0011-0011-0011-000000000002', NOW(), NOW());

-- Lignes de devis — DEV-2026-0003
INSERT INTO quote_lines (
    id, description, quantity, unit_price_ht, tva_rate,
    total_ht, total_ttc, line_type, quote_id, created_at, updated_at
) VALUES
('66666666-0012-0012-0012-000000000008', 'Révision complète',            1, 124.92, 20.00, 124.92, 149.90, 'LABOR', '55555555-0011-0011-0011-000000000003', NOW(), NOW());


-- =============================================================================
-- 13. ORDRES DE RÉPARATION
-- =============================================================================

INSERT INTO repair_orders (
    id, order_number, status, description, notes,
    labor_hours, hourly_rate, total_labor, total_parts, total_amount,
    garage_id, client_id, vehicle_id, mechanic_id, appointment_id,
    created_at, updated_at
) VALUES
-- OR terminé et facturé
(
    '77777777-0013-0013-0013-000000000001',
    'OR-2026-0001',
    'INVOICED',
    'Révision complète : vidange, filtres air/huile/habitacle, vérification freins et niveaux.',
    'Clim OK. RAS pour les freins.',
    1.5, 65.00, 97.50, 54.50, 152.00,
    'aaaaaaaa-0001-0001-0001-000000000001',
    'cccccccc-0003-0003-0003-000000000001',
    'dddddddd-0004-0004-0004-000000000001',
    'bbbbbbbb-0002-0002-0002-000000000003',
    '33333333-0009-0009-0009-000000000001',
    NOW() - INTERVAL '45 days', NOW() - INTERVAL '44 days'
),
-- OR terminé et facturé (RDV #2)
(
    '77777777-0013-0013-0013-000000000002',
    'OR-2026-0002',
    'INVOICED',
    'Diagnostic électronique + remplacement plaquettes de frein avant.',
    'Code P0420 effacé — catalyseur à surveiller.',
    2.0, 65.00, 130.00, 90.41, 190.42,
    'aaaaaaaa-0001-0001-0001-000000000001',
    'cccccccc-0003-0003-0003-000000000002',
    'dddddddd-0004-0004-0004-000000000002',
    'bbbbbbbb-0002-0002-0002-000000000004',
    '33333333-0009-0009-0009-000000000002',
    NOW() - INTERVAL '30 days', NOW() - INTERVAL '29 days'
),
-- OR en cours (RDV #3)
(
    '77777777-0013-0013-0013-000000000003',
    'OR-2026-0003',
    'IN_PROGRESS',
    'Changement 4 pneus été Michelin Primacy 4 — 205/55 R16.',
    NULL,
    0.0, 65.00, 0.00, 0.00, 0.00,
    'aaaaaaaa-0001-0001-0001-000000000001',
    'cccccccc-0003-0003-0003-000000000003',
    'dddddddd-0004-0004-0004-000000000003',
    'bbbbbbbb-0002-0002-0002-000000000003',
    '33333333-0009-0009-0009-000000000003',
    NOW() - INTERVAL '1 hour', NOW()
),
-- OR terminé — plaquettes Isabelle (RDV #10)
(
    '77777777-0013-0013-0013-000000000004',
    'OR-2026-0004',
    'INVOICED',
    'Remplacement plaquettes de frein avant et arrière + liquide de frein.',
    'Disques avant OK, juste les plaquettes.',
    1.0, 65.00, 65.00, 101.00, 166.00,
    'aaaaaaaa-0001-0001-0001-000000000001',
    'cccccccc-0003-0003-0003-000000000004',
    'dddddddd-0004-0004-0004-000000000005',
    'bbbbbbbb-0002-0002-0002-000000000004',
    '33333333-0009-0009-0009-000000000010',
    NOW() - INTERVAL '10 days', NOW() - INTERVAL '9 days'
);

-- Lignes OR-2026-0001
INSERT INTO repair_order_lines (
    id, description, quantity, unit_price, tva_rate, total_ht, total_ttc, total_price,
    line_type, repair_order_id, created_at, updated_at
) VALUES
('88888888-0014-0014-0014-000000000001', 'Huile moteur 5W40 (5L)',   1, 25.00, 20.00, 25.00, 30.00, 25.00, 'PART',  '77777777-0013-0013-0013-000000000001', NOW(), NOW()),
('88888888-0014-0014-0014-000000000002', 'Filtre à huile',           1,  8.50, 20.00,  8.50, 10.20,  8.50, 'PART',  '77777777-0013-0013-0013-000000000001', NOW(), NOW()),
('88888888-0014-0014-0014-000000000003', 'Filtre à air',             1, 12.00, 20.00, 12.00, 14.40, 12.00, 'PART',  '77777777-0013-0013-0013-000000000001', NOW(), NOW()),
('88888888-0014-0014-0014-000000000004', 'Filtre habitacle',         1,  9.00, 20.00,  9.00, 10.80,  9.00, 'PART',  '77777777-0013-0013-0013-000000000001', NOW(), NOW()),
('88888888-0014-0014-0014-000000000005', 'Main d''œuvre révision',   1, 97.50, 20.00, 97.50,117.00, 97.50, 'LABOR', '77777777-0013-0013-0013-000000000001', NOW(), NOW());

-- Lignes OR-2026-0002
INSERT INTO repair_order_lines (
    id, description, quantity, unit_price, tva_rate, total_ht, total_ttc, total_price,
    line_type, repair_order_id, created_at, updated_at
) VALUES
('88888888-0014-0014-0014-000000000006', 'Diagnostic électronique',       1,  41.58, 20.00,  41.58,  49.90,  41.58, 'LABOR', '77777777-0013-0013-0013-000000000002', NOW(), NOW()),
('88888888-0014-0014-0014-000000000007', 'Plaquettes frein avant (jeu)',  1,  45.00, 20.00,  45.00,  54.00,  45.00, 'PART',  '77777777-0013-0013-0013-000000000002', NOW(), NOW()),
('88888888-0014-0014-0014-000000000008', 'Liquide de frein DOT 4',         1,  16.33, 20.00,  16.33,  19.60,  16.33, 'PART',  '77777777-0013-0013-0013-000000000002', NOW(), NOW()),
('88888888-0014-0014-0014-000000000009', 'Main d''œuvre pose plaquettes', 1, 130.00, 20.00, 130.00, 156.00, 130.00, 'LABOR', '77777777-0013-0013-0013-000000000002', NOW(), NOW());

-- Lignes OR-2026-0004
INSERT INTO repair_order_lines (
    id, description, quantity, unit_price, tva_rate, total_ht, total_ttc, total_price,
    line_type, repair_order_id, created_at, updated_at
) VALUES
('88888888-0014-0014-0014-000000000010', 'Plaquettes frein avant (jeu)',  1, 45.00, 20.00,  45.00,  54.00,  45.00, 'PART',  '77777777-0013-0013-0013-000000000004', NOW(), NOW()),
('88888888-0014-0014-0014-000000000011', 'Plaquettes frein arrière (jeu)',1, 40.00, 20.00,  40.00,  48.00,  40.00, 'PART',  '77777777-0013-0013-0013-000000000004', NOW(), NOW()),
('88888888-0014-0014-0014-000000000012', 'Liquide de frein DOT 4',        1, 16.00, 20.00,  16.00,  19.20,  16.00, 'PART',  '77777777-0013-0013-0013-000000000004', NOW(), NOW()),
('88888888-0014-0014-0014-000000000013', 'Main d''œuvre freinage',        1, 65.00, 20.00,  65.00,  78.00,  65.00, 'LABOR', '77777777-0013-0013-0013-000000000004', NOW(), NOW());


-- =============================================================================
-- 14. FACTURES
-- =============================================================================

INSERT INTO invoices (
    id, invoice_number, status, issue_date, due_date,
    total_ht, total_tva, total_ttc, notes,
    garage_id, client_id, repair_order_id,
    created_at, updated_at
) VALUES
-- Facture payée — OR #1
(
    '99999999-0015-0015-0015-000000000001',
    'FAC-2026-0001',
    'PAID',
    (NOW() - INTERVAL '44 days')::DATE,
    (NOW() - INTERVAL '14 days')::DATE,
    126.67, 25.33, 152.00,
    'Payée par CB en boutique.',
    'aaaaaaaa-0001-0001-0001-000000000001',
    'cccccccc-0003-0003-0003-000000000001',
    '77777777-0013-0013-0013-000000000001',
    NOW() - INTERVAL '44 days', NOW() - INTERVAL '40 days'
),
-- Facture payée — OR #2
(
    '99999999-0015-0015-0015-000000000002',
    'FAC-2026-0002',
    'PAID',
    (NOW() - INTERVAL '29 days')::DATE,
    (NOW() + INTERVAL '1 day')::DATE,
    190.42, 38.08, 228.50,
    NULL,
    'aaaaaaaa-0001-0001-0001-000000000001',
    'cccccccc-0003-0003-0003-000000000002',
    '77777777-0013-0013-0013-000000000002',
    NOW() - INTERVAL '29 days', NOW() - INTERVAL '25 days'
),
-- Facture émise non payée (en retard)
(
    '99999999-0015-0015-0015-000000000003',
    'FAC-2026-0003',
    'SENT',
    (NOW() - INTERVAL '50 days')::DATE,
    (NOW() - INTERVAL '20 days')::DATE,
    499.17, 99.83, 599.00,
    'Relance envoyée le ' || TO_CHAR(NOW() - INTERVAL '5 days', 'DD/MM/YYYY') || '.',
    'aaaaaaaa-0001-0001-0001-000000000001',
    'cccccccc-0003-0003-0003-000000000001',
    NULL,
    NOW() - INTERVAL '50 days', NOW() - INTERVAL '5 days'
),
-- Facture récente — OR #4 (Isabelle plaquettes)
(
    '99999999-0015-0015-0015-000000000004',
    'FAC-2026-0004',
    'SENT',
    (NOW() - INTERVAL '9 days')::DATE,
    (NOW() + INTERVAL '21 days')::DATE,
    166.00, 33.20, 199.20,
    NULL,
    'aaaaaaaa-0001-0001-0001-000000000001',
    'cccccccc-0003-0003-0003-000000000004',
    '77777777-0013-0013-0013-000000000004',
    NOW() - INTERVAL '9 days', NOW() - INTERVAL '9 days'
);

-- Lignes de facture — FAC-2026-0001
INSERT INTO invoice_lines (
    id, description, quantity, unit_price_ht, tva_rate,
    total_ht, total_ttc, invoice_id, created_at, updated_at
) VALUES
('aaaaaaaa-0016-0016-0016-000000000001', 'Huile moteur 5W40 (5L)',    1, 25.00, 20.00, 25.00,  30.00, '99999999-0015-0015-0015-000000000001', NOW(), NOW()),
('aaaaaaaa-0016-0016-0016-000000000002', 'Filtre à huile',            1,  8.50, 20.00,  8.50,  10.20, '99999999-0015-0015-0015-000000000001', NOW(), NOW()),
('aaaaaaaa-0016-0016-0016-000000000003', 'Filtre à air',              1, 12.00, 20.00, 12.00,  14.40, '99999999-0015-0015-0015-000000000001', NOW(), NOW()),
('aaaaaaaa-0016-0016-0016-000000000004', 'Filtre habitacle',          1,  9.00, 20.00,  9.00,  10.80, '99999999-0015-0015-0015-000000000001', NOW(), NOW()),
('aaaaaaaa-0016-0016-0016-000000000005', 'Main d''œuvre révision',    1, 97.50, 20.00, 97.50, 117.00, '99999999-0015-0015-0015-000000000001', NOW(), NOW());

-- Lignes de facture — FAC-2026-0002
INSERT INTO invoice_lines (
    id, description, quantity, unit_price_ht, tva_rate,
    total_ht, total_ttc, invoice_id, created_at, updated_at
) VALUES
('aaaaaaaa-0016-0016-0016-000000000006', 'Diagnostic électronique',       1,  41.58, 20.00,  41.58,  49.90, '99999999-0015-0015-0015-000000000002', NOW(), NOW()),
('aaaaaaaa-0016-0016-0016-000000000007', 'Plaquettes frein avant (jeu)',  1,  45.00, 20.00,  45.00,  54.00, '99999999-0015-0015-0015-000000000002', NOW(), NOW()),
('aaaaaaaa-0016-0016-0016-000000000008', 'Liquide de frein DOT 4',         1,  16.33, 20.00,  16.33,  19.60, '99999999-0015-0015-0015-000000000002', NOW(), NOW()),
('aaaaaaaa-0016-0016-0016-000000000009', 'Main d''œuvre pose plaquettes', 1, 130.00, 20.00, 130.00, 156.00, '99999999-0015-0015-0015-000000000002', NOW(), NOW());

-- Lignes de facture — FAC-2026-0003
INSERT INTO invoice_lines (
    id, description, quantity, unit_price_ht, tva_rate,
    total_ht, total_ttc, invoice_id, created_at, updated_at
) VALUES
('aaaaaaaa-0016-0016-0016-000000000010', 'Remplacement boîte de vitesses',  1, 349.17, 20.00, 349.17, 419.00, '99999999-0015-0015-0015-000000000003', NOW(), NOW()),
('aaaaaaaa-0016-0016-0016-000000000011', 'Main d''œuvre boîte (3h)',         1, 150.00, 20.00, 150.00, 180.00, '99999999-0015-0015-0015-000000000003', NOW(), NOW());

-- Lignes de facture — FAC-2026-0004
INSERT INTO invoice_lines (
    id, description, quantity, unit_price_ht, tva_rate,
    total_ht, total_ttc, invoice_id, created_at, updated_at
) VALUES
('aaaaaaaa-0016-0016-0016-000000000012', 'Plaquettes frein avant (jeu)',  1, 45.00, 20.00,  45.00,  54.00, '99999999-0015-0015-0015-000000000004', NOW(), NOW()),
('aaaaaaaa-0016-0016-0016-000000000013', 'Plaquettes frein arrière (jeu)',1, 40.00, 20.00,  40.00,  48.00, '99999999-0015-0015-0015-000000000004', NOW(), NOW()),
('aaaaaaaa-0016-0016-0016-000000000014', 'Liquide de frein DOT 4',        1, 16.00, 20.00,  16.00,  19.20, '99999999-0015-0015-0015-000000000004', NOW(), NOW()),
('aaaaaaaa-0016-0016-0016-000000000015', 'Main d''œuvre freinage',        1, 65.00, 20.00,  65.00,  78.00, '99999999-0015-0015-0015-000000000004', NOW(), NOW());


-- =============================================================================
-- 15. NOTIFICATIONS
-- =============================================================================

INSERT INTO notifications (
    id, type, title, message, is_read,
    sent_by_email, sent_by_sms,
    user_id, garage_id, created_at, updated_at
) VALUES
(
    'bbbbbbbb-0017-0017-0017-000000000001',
    'APPOINTMENT_CONFIRMATION',
    'Rendez-vous confirmé',
    'Votre rendez-vous du ' || TO_CHAR(NOW() + INTERVAL '2 days', 'DD/MM/YYYY') || ' à 10h00 est confirmé.',
    FALSE, TRUE, FALSE,
    'bbbbbbbb-0002-0002-0002-000000000007',
    'aaaaaaaa-0001-0001-0001-000000000001',
    NOW() - INTERVAL '1 day', NOW() - INTERVAL '1 day'
),
(
    'bbbbbbbb-0017-0017-0017-000000000002',
    'INVOICE_SENT',
    'Nouvelle facture disponible',
    'La facture FAC-2026-0002 d''un montant de 228,50 € est disponible.',
    TRUE, TRUE, FALSE,
    'bbbbbbbb-0002-0002-0002-000000000008',
    'aaaaaaaa-0001-0001-0001-000000000001',
    NOW() - INTERVAL '29 days', NOW() - INTERVAL '29 days'
),
(
    'bbbbbbbb-0017-0017-0017-000000000003',
    'REPAIR_STARTED',
    'Réparation en cours',
    'Votre véhicule Tesla Model 3 est pris en charge par notre équipe.',
    FALSE, TRUE, FALSE,
    'bbbbbbbb-0002-0002-0002-000000000007',
    'aaaaaaaa-0001-0001-0001-000000000001',
    NOW() - INTERVAL '2 hours', NOW() - INTERVAL '2 hours'
),
(
    'bbbbbbbb-0017-0017-0017-000000000004',
    'MOT_REMINDER',
    'Contrôle technique à prévoir',
    'Le contrôle technique de votre Peugeot 308 arrive à échéance le 20/11/2026.',
    TRUE, TRUE, FALSE,
    'bbbbbbbb-0002-0002-0002-000000000008',
    'aaaaaaaa-0001-0001-0001-000000000001',
    NOW() - INTERVAL '60 days', NOW() - INTERVAL '60 days'
),
(
    'bbbbbbbb-0017-0017-0017-000000000005',
    'QUOTE_SENT',
    'Devis envoyé',
    'Le devis DEV-2026-0002 d''un montant de 410,00 € a été envoyé à Marie Nguyen.',
    FALSE, FALSE, FALSE,
    'bbbbbbbb-0002-0002-0002-000000000002',
    'aaaaaaaa-0001-0001-0001-000000000001',
    NOW() - INTERVAL '3 days', NOW() - INTERVAL '3 days'
);


-- =============================================================================
-- 16. AUDIT LOGS
-- =============================================================================

INSERT INTO audit_logs (
    id, user_id, user_email, action, entity_type, entity_id,
    detail, ip_address, created_at
) VALUES
(
    'cccccccc-0018-0018-0018-000000000001',
    'bbbbbbbb-0002-0002-0002-000000000002', 'martin@garage-martin.fr',
    'AUTH:LOGIN_SUCCESS', NULL, NULL,
    'Connexion réussie', '192.168.1.10',
    NOW() - INTERVAL '2 hours'
),
(
    'cccccccc-0018-0018-0018-000000000002',
    'bbbbbbbb-0002-0002-0002-000000000003', 'lucas.dupont@garage-martin.fr',
    'APPOINTMENT:STATUS_CHANGED', 'Appointment', '33333333-0009-0009-0009-000000000003',
    'Statut changé : CONFIRMED → IN_PROGRESS', '192.168.1.11',
    NOW() - INTERVAL '2 hours'
),
(
    'cccccccc-0018-0018-0018-000000000003',
    'bbbbbbbb-0002-0002-0002-000000000002', 'martin@garage-martin.fr',
    'INVOICE:CREATED', 'Invoice', '99999999-0015-0015-0015-000000000001',
    'Facture FAC-2026-0001 créée — 152,00 €', '192.168.1.10',
    NOW() - INTERVAL '44 days'
),
(
    'cccccccc-0018-0018-0018-000000000004',
    'bbbbbbbb-0002-0002-0002-000000000007', 'paul.renard@email.fr',
    'AUTH:LOGIN_SUCCESS', NULL, NULL,
    'Connexion réussie (espace client)', '90.0.1.55',
    NOW() - INTERVAL '3 days'
),
(
    'cccccccc-0018-0018-0018-000000000005',
    'bbbbbbbb-0002-0002-0002-000000000004', 'emma.lefebvre@garage-martin.fr',
    'REPAIR_ORDER:STATUS_CHANGED', 'RepairOrder', '77777777-0013-0013-0013-000000000002',
    'Statut changé : IN_PROGRESS → COMPLETED', '192.168.1.12',
    NOW() - INTERVAL '29 days'
);


-- =============================================================================
-- 17. DEMANDES DE CRÉATION D'ATELIER
-- =============================================================================

INSERT INTO workshop_creation_requests (
    id, workshop_name, contact_first_name, contact_last_name,
    email, phone, city, message, status, admin_note,
    created_at, updated_at
) VALUES
(
    'dddddddd-0019-0019-0019-000000000001',
    'Garage des Alpes', 'Frédéric', 'Lacombe',
    'fred.lacombe@garage-alpes.fr', '04 76 00 12 34', 'Grenoble',
    'Je souhaite rejoindre la plateforme pour gérer mes RDV en ligne.',
    'APPROVED', 'Compte créé manuellement le 15/01/2026.',
    NOW() - INTERVAL '35 days', NOW() - INTERVAL '30 days'
),
(
    'dddddddd-0019-0019-0019-000000000002',
    'Mécanique du Soleil', 'Nadia', 'Ferrand',
    'nadia@mecadusoleil.fr', '04 91 00 88 99', 'Marseille',
    'Garage spécialisé SUV et 4x4.',
    'PENDING', NULL,
    NOW() - INTERVAL '5 days', NOW() - INTERVAL '5 days'
),
(
    'dddddddd-0019-0019-0019-000000000003',
    'Vélo & Co', 'Julien', 'Roche',
    'julien@veloetco.fr', '03 88 00 45 67', 'Strasbourg',
    'Atelier spécialisé vélos électriques et cargo bikes.',
    'PENDING', NULL,
    NOW() - INTERVAL '1 day', NOW() - INTERVAL '1 day'
);


-- =============================================================================
-- FIN DU SCRIPT
-- =============================================================================

-- Résumé rapide pour vérification :
SELECT 'garages'                   AS table_name, COUNT(*) AS nb FROM garages                    UNION ALL
SELECT 'users',                                   COUNT(*)        FROM users                      UNION ALL
SELECT 'clients',                                 COUNT(*)        FROM clients                    UNION ALL
SELECT 'client_garages',                          COUNT(*)        FROM client_garages             UNION ALL
SELECT 'vehicles',                                COUNT(*)        FROM vehicles                   UNION ALL
SELECT 'garage_services',                         COUNT(*)        FROM garage_services            UNION ALL
SELECT 'availabilities',                          COUNT(*)        FROM availabilities             UNION ALL
SELECT 'closure_days',                            COUNT(*)        FROM closure_days               UNION ALL
SELECT 'appointments',                            COUNT(*)        FROM appointments               UNION ALL
SELECT 'appointment_messages',                    COUNT(*)        FROM appointment_messages       UNION ALL
SELECT 'quotes',                                  COUNT(*)        FROM quotes                     UNION ALL
SELECT 'quote_lines',                             COUNT(*)        FROM quote_lines                UNION ALL
SELECT 'repair_orders',                           COUNT(*)        FROM repair_orders              UNION ALL
SELECT 'repair_order_lines',                      COUNT(*)        FROM repair_order_lines         UNION ALL
SELECT 'invoices',                                COUNT(*)        FROM invoices                   UNION ALL
SELECT 'invoice_lines',                           COUNT(*)        FROM invoice_lines              UNION ALL
SELECT 'notifications',                           COUNT(*)        FROM notifications              UNION ALL
SELECT 'audit_logs',                              COUNT(*)        FROM audit_logs                 UNION ALL
SELECT 'workshop_creation_requests',              COUNT(*)        FROM workshop_creation_requests
ORDER BY table_name;
