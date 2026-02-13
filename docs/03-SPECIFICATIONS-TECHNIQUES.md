# Mon Petit Atelier - Spécifications Fonctionnelles et Techniques

## Table des matières

1. [Architecture globale](#1-architecture-globale)
2. [Stack technique](#2-stack-technique)
3. [Architecture backend](#3-architecture-backend)
4. [Modèle de données](#4-modèle-de-données)
5. [API REST](#5-api-rest)
6. [Architecture frontend](#6-architecture-frontend)
7. [Sécurité](#7-sécurité)
8. [Performance](#8-performance)
9. [Déploiement](#9-déploiement)
10. [Spécifications fonctionnelles détaillées](#10-spécifications-fonctionnelles-détaillées)

---

## 1. Architecture globale

### 1.1 Vue d'ensemble

```
┌─────────────────┐         ┌─────────────────┐
│   Frontend      │         │   Frontend      │
│   Angular 17    │◄───────►│   (Client)      │
│   (Garage)      │         │   Portal        │
└────────┬────────┘         └────────┬────────┘
         │                           │
         │        HTTPS/REST         │
         └───────────┬───────────────┘
                     │
            ┌────────▼─────────┐
            │   API Gateway    │
            │   Spring Boot    │
            │   (Backend)      │
            └────────┬─────────┘
                     │
         ┌───────────┼───────────┐
         │           │           │
    ┌────▼───┐  ┌───▼────┐  ┌──▼────┐
    │ Auth   │  │ Business│ │ Email │
    │ Service│  │ Services│ │ Service│
    └────┬───┘  └───┬────┘  └──┬────┘
         │          │           │
         └──────┬───┴───────────┘
                │
        ┌───────▼────────┐
        │   PostgreSQL   │
        │   Database     │
        └────────────────┘
```

### 1.2 Pattern architectural

**Type** : Monolithe modulaire avec séparation Frontend/Backend

- **Backend** : API REST stateless
- **Frontend** : SPA (Single Page Application) indépendante
- **Communication** : JSON via HTTP/HTTPS

**Avantages** :

- Simplicité de déploiement
- Réduction de la latence (moins de sauts réseau)
- Transactions ACID garanties
- Évolutivité verticale facilitée

**Évolution future** :

- Migration progressive vers microservices si volumétrie importante
- Séparation possible : Auth, Booking, Billing, Notifications

---

## 2. Stack technique

### 2.1 Backend

| Composant        | Technologie                 | Version | Justification                               |
| ---------------- | --------------------------- | ------- | ------------------------------------------- |
| **Langage**      | Java                        | 21 LTS  | Performance, typage fort, écosystème mature |
| **Framework**    | Spring Boot                 | 3.2.2   | Standard de facto, productivité, communauté |
| **ORM**          | Spring Data JPA / Hibernate | 6.x     | Simplification accès données, portabilité   |
| **Migration DB** | Liquibase                   | 4.25+   | Gestion versionnée du schéma                |
| **Sécurité**     | Spring Security + JWT       | -       | Authentication moderne stateless            |
| **Validation**   | Jakarta Bean Validation     | 3.0     | Validation déclarative                      |
| **Mapping DTO**  | MapStruct                   | 1.5+    | Performance, génération compile-time        |
| **PDF**          | iText7                      | 8.0+    | Génération professionnelle de documents     |
| **Build**        | Maven                       | 3.9+    | Gestion dépendances, reproductibilité       |

### 2.2 Frontend

| Composant          | Technologie           | Version | Justification                       |
| ------------------ | --------------------- | ------- | ----------------------------------- |
| **Framework**      | Angular               | 17.3    | Framework complet, TypeScript natif |
| **Langage**        | TypeScript            | 5.4     | Typage statique, outillage IDE      |
| **Gestion d'état** | RxJS + Services       | 7.8+    | Réactivité, composition             |
| **Routing**        | Angular Router        | 17.3    | Navigation SPA, lazy loading        |
| **HTTP**           | HttpClient            | 17.3    | Observables, intercepteurs          |
| **UI Components**  | Angular Material      | 17.3    | Composants accessibles, cohérence   |
| **Styles**         | SCSS                  | -       | Variables, mixins, modularité       |
| **Build**          | Angular CLI + Webpack | -       | Optimisation, tree-shaking          |

### 2.3 Base de données

| Composant              | Technologie     | Version | Justification                  |
| ---------------------- | --------------- | ------- | ------------------------------ |
| **SGBD**               | PostgreSQL      | 15+     | Robustesse, JSON, performances |
| **Driver**             | PostgreSQL JDBC | 42.7+   | Support PostgreSQL natif       |
| **Pool de connexions** | HikariCP        | 5.1+    | Performance, fiabilité         |

### 2.4 Infrastructure

| Composant            | Technologie    | Version | Justification                       |
| -------------------- | -------------- | ------- | ----------------------------------- |
| **Conteneurisation** | Docker         | 24+     | Isolation, reproductibilité         |
| **Orchestration**    | Docker Compose | 2.23+   | Environnement local simplifié       |
| **Reverse proxy**    | Nginx          | 1.25+   | SSL termination, load balancing     |
| **CI/CD**            | GitHub Actions | -       | Automatisation tests et déploiement |

---

## 3. Architecture backend

### 3.1 Structure en couches

```
┌───────────────────────────────────────┐
│        Controllers (REST)             │
│  @RestController, @RequestMapping     │
└──────────────┬────────────────────────┘
               │
┌──────────────▼────────────────────────┐
│           Services                    │
│  @Service, business logic             │
└──────────────┬────────────────────────┘
               │
┌──────────────▼────────────────────────┐
│         Repositories                  │
│  @Repository, JpaRepository           │
└──────────────┬────────────────────────┘
               │
┌──────────────▼────────────────────────┐
│          Entities                     │
│  @Entity, domain model                │
└───────────────────────────────────────┘
```

**Couches** :

1. **Controllers** : Exposition API REST, validation des entrées
2. **Services** : Logique métier, transactions
3. **Repositories** : Accès aux données, requêtes JPA
4. **Entities** : Modèle de domaine, mapping ORM

**Flux transverses** :

- **DTOs** : Objets de transfert entre couches (Request/Response)
- **Mappers** : Conversion Entity ↔ DTO (MapStruct)
- **Exceptions** : Gestion centralisée (@ControllerAdvice)
- **Validators** : Règles métier personnalisées

### 3.2 Packages

```
com.monpetitatelier
├── controller          # REST endpoints
│   ├── AuthController
│   ├── AppointmentController
│   ├── ClientController
│   └── ...
├── service             # Business logic
│   ├── AuthService
│   ├── AppointmentService
│   ├── SlotCalculationService
│   └── ...
├── repository          # Data access
│   ├── UserRepository
│   ├── AppointmentRepository
│   └── ...
├── entity              # Domain model
│   ├── User
│   ├── Appointment
│   ├── Client
│   └── ...
├── dto                 # Data transfer objects
│   ├── request
│   └── response
├── mapper              # Entity-DTO mapping
├── config              # Spring configuration
│   ├── SecurityConfig
│   ├── JwtConfig
│   └── ...
├── exception           # Custom exceptions
│   └── GlobalExceptionHandler
└── util                # Utilities
    └── PdfGenerator
```

---

## 4. Modèle de données

### 4.1 Schéma relationnel

#### Entités principales

**users**

```sql
CREATE TABLE users (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    email VARCHAR(255) NOT NULL UNIQUE,
    password VARCHAR(255) NOT NULL,
    first_name VARCHAR(100) NOT NULL,
    last_name VARCHAR(100) NOT NULL,
    phone VARCHAR(20),
    role VARCHAR(50) NOT NULL, -- ADMIN, GARAGE_OWNER, MECHANIC, CLIENT
    enabled BOOLEAN DEFAULT true,
    garage_id UUID REFERENCES garages(id),
    created_at TIMESTAMP DEFAULT NOW(),
    updated_at TIMESTAMP DEFAULT NOW()
);
```

**garages**

```sql
CREATE TABLE garages (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    name VARCHAR(255) NOT NULL,
    siret VARCHAR(14) NOT NULL UNIQUE,
    address VARCHAR(500),
    phone VARCHAR(20),
    email VARCHAR(255),
    description TEXT,
    slug VARCHAR(100) UNIQUE, -- URL-friendly name
    logo VARCHAR(500),
    garage_type VARCHAR(50), -- AUTO, MOTORCYCLE
    created_at TIMESTAMP DEFAULT NOW(),
    updated_at TIMESTAMP DEFAULT NOW()
);
```

**clients**

```sql
CREATE TABLE clients (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    first_name VARCHAR(100) NOT NULL,
    last_name VARCHAR(100) NOT NULL,
    email VARCHAR(255),
    phone VARCHAR(20) NOT NULL,
    address VARCHAR(500),
    postal_code VARCHAR(10),
    city VARCHAR(100),
    consent_date TIMESTAMP,
    user_id UUID REFERENCES users(id),
    created_at TIMESTAMP DEFAULT NOW(),
    updated_at TIMESTAMP DEFAULT NOW()
);
```

**client_garages** (Many-to-Many)

```sql
CREATE TABLE client_garages (
    client_id UUID REFERENCES clients(id),
    garage_id UUID REFERENCES garages(id),
    PRIMARY KEY (client_id, garage_id)
);
```

**vehicles**

```sql
CREATE TABLE vehicles (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    registration VARCHAR(50) NOT NULL,
    serial_number VARCHAR(100),
    brand VARCHAR(100) NOT NULL,
    model VARCHAR(100) NOT NULL,
    year INTEGER,
    vin VARCHAR(17),
    fuel_type VARCHAR(50), -- PETROL, DIESEL, ELECTRIC, HYBRID
    mileage INTEGER,
    next_mot_date DATE,
    next_service_date DATE,
    client_id UUID REFERENCES clients(id),
    garage_id UUID REFERENCES garages(id),
    created_at TIMESTAMP DEFAULT NOW(),
    updated_at TIMESTAMP DEFAULT NOW()
);
```

**appointments**

```sql
CREATE TABLE appointments (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    start_time TIMESTAMP NOT NULL,
    end_time TIMESTAMP NOT NULL,
    status VARCHAR(50) NOT NULL, -- PENDING, CONFIRMED, IN_PROGRESS, COMPLETED, CANCELLED
    client_notes TEXT,
    garage_notes TEXT,
    garage_id UUID NOT NULL REFERENCES garages(id),
    client_id UUID NOT NULL REFERENCES clients(id),
    vehicle_id UUID REFERENCES vehicles(id),
    service_id UUID REFERENCES garage_services(id),
    mechanic_id UUID REFERENCES users(id),
    created_at TIMESTAMP DEFAULT NOW(),
    updated_at TIMESTAMP DEFAULT NOW()
);

CREATE INDEX idx_appointments_garage_time ON appointments(garage_id, start_time);
CREATE INDEX idx_appointments_mechanic_time ON appointments(mechanic_id, start_time);
CREATE INDEX idx_appointments_status ON appointments(status);
```

**garage_services**

```sql
CREATE TABLE garage_services (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    name VARCHAR(255) NOT NULL,
    description TEXT,
    duration_minutes INTEGER NOT NULL,
    estimated_price DECIMAL(10,2),
    garage_id UUID NOT NULL REFERENCES garages(id),
    created_at TIMESTAMP DEFAULT NOW(),
    updated_at TIMESTAMP DEFAULT NOW()
);
```

**availabilities**

```sql
CREATE TABLE availabilities (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    day_of_week INTEGER NOT NULL, -- 1=Monday, 7=Sunday
    start_time TIME NOT NULL,
    end_time TIME NOT NULL,
    slot_duration_minutes INTEGER NOT NULL,
    garage_id UUID NOT NULL REFERENCES garages(id),
    created_at TIMESTAMP DEFAULT NOW(),
    updated_at TIMESTAMP DEFAULT NOW()
);
```

**closure_days**

```sql
CREATE TABLE closure_days (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    date DATE NOT NULL,
    reason VARCHAR(255),
    garage_id UUID NOT NULL REFERENCES garages(id),
    created_at TIMESTAMP DEFAULT NOW()
);
```

**quotes**

```sql
CREATE TABLE quotes (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    quote_number VARCHAR(50) UNIQUE NOT NULL,
    date DATE NOT NULL,
    status VARCHAR(50) NOT NULL, -- DRAFT, SENT, ACCEPTED, REFUSED
    total_ht DECIMAL(10,2) NOT NULL,
    total_tva DECIMAL(10,2) NOT NULL,
    total_ttc DECIMAL(10,2) NOT NULL,
    validity_days INTEGER DEFAULT 30,
    garage_id UUID NOT NULL REFERENCES garages(id),
    client_id UUID NOT NULL REFERENCES clients(id),
    vehicle_id UUID REFERENCES vehicles(id),
    appointment_id UUID REFERENCES appointments(id),
    repair_order_id UUID REFERENCES repair_orders(id),
    created_at TIMESTAMP DEFAULT NOW(),
    updated_at TIMESTAMP DEFAULT NOW()
);
```

**repair_orders**

```sql
CREATE TABLE repair_orders (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    order_number VARCHAR(50) UNIQUE NOT NULL,
    date DATE NOT NULL,
    status VARCHAR(50) NOT NULL, -- DRAFT, IN_PROGRESS, WAITING_PARTS, COMPLETED, INVOICED
    labor_hours DECIMAL(5,2),
    hourly_rate DECIMAL(10,2),
    parts_cost DECIMAL(10,2),
    total_ht DECIMAL(10,2),
    total_tva DECIMAL(10,2),
    total_ttc DECIMAL(10,2),
    garage_id UUID NOT NULL REFERENCES garages(id),
    client_id UUID NOT NULL REFERENCES clients(id),
    vehicle_id UUID REFERENCES vehicles(id),
    mechanic_id UUID REFERENCES users(id),
    appointment_id UUID REFERENCES appointments(id),
    created_at TIMESTAMP DEFAULT NOW(),
    updated_at TIMESTAMP DEFAULT NOW()
);
```

**invoices**

```sql
CREATE TABLE invoices (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    invoice_number VARCHAR(50) UNIQUE NOT NULL,
    issue_date DATE NOT NULL,
    due_date DATE NOT NULL,
    status VARCHAR(50) NOT NULL, -- DRAFT, ISSUED, PAID, OVERDUE
    total_ht DECIMAL(10,2) NOT NULL,
    total_tva DECIMAL(10,2) NOT NULL,
    total_ttc DECIMAL(10,2) NOT NULL,
    garage_id UUID NOT NULL REFERENCES garages(id),
    client_id UUID NOT NULL REFERENCES clients(id),
    repair_order_id UUID REFERENCES repair_orders(id),
    quote_id UUID REFERENCES quotes(id),
    created_at TIMESTAMP DEFAULT NOW(),
    updated_at TIMESTAMP DEFAULT NOW()
);
```

**notifications**

```sql
CREATE TABLE notifications (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    type VARCHAR(50) NOT NULL,
    title VARCHAR(255) NOT NULL,
    message TEXT NOT NULL,
    read BOOLEAN DEFAULT false,
    send_email BOOLEAN DEFAULT false,
    send_sms BOOLEAN DEFAULT false,
    user_id UUID REFERENCES users(id),
    garage_id UUID REFERENCES garages(id),
    created_at TIMESTAMP DEFAULT NOW()
);
```

**appointment_messages**

```sql
CREATE TABLE appointment_messages (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    content TEXT NOT NULL,
    sender VARCHAR(50) NOT NULL, -- CLIENT, GARAGE
    read BOOLEAN DEFAULT false,
    appointment_id UUID NOT NULL REFERENCES appointments(id),
    user_id UUID REFERENCES users(id),
    created_at TIMESTAMP DEFAULT NOW()
);
```

### 4.2 Relations

```
garages (1) ──────< (N) garage_services
garages (1) ──────< (N) availabilities
garages (1) ──────< (N) closure_days
garages (1) ──────< (N) appointments
garages (N) >────< (N) clients [via client_garages]

clients (1) ──────< (N) vehicles
clients (1) ──────< (N) appointments

appointments (1) ──────< (N) appointment_messages
appointments (1) ───?──< (1) repair_order
appointments (1) ───?──< (1) quote

repair_orders (1) ───?──< (1) invoice
quotes (1) ───?──< (1) invoice
```

### 4.3 Contraintes métier

**Unicité** :

- Email utilisateur unique
- SIRET garage unique
- Numéros de devis/facture/OR unique

**Intégrité référentielle** :

- Suppression en cascade : garage → services, availabilities, closure_days
- Suppression restreinte : client → appointments (archive required)

**Validation** :

- start_time < end_time (appointments, availabilities)
- due_date >= issue_date (invoices)
- total_ttc = total_ht + total_tva

---

## 5. API REST

### 5.1 Conventions

**URL** : `/api/v1/resource`
**Méthodes HTTP** :

- GET : Lecture
- POST : Création
- PUT : Remplacement complet
- PATCH : Mise à jour partielle
- DELETE : Suppression

**Codes HTTP** :

- 200 OK : Succès GET/PUT/PATCH
- 201 Created : Succès POST
- 204 No Content : Succès DELETE
- 400 Bad Request : Validation échouée
- 401 Unauthorized : Non authentifié
- 403 Forbidden : Non autorisé
- 404 Not Found : Ressource inexistante
- 409 Conflict : Conflit (doublon)
- 500 Internal Server Error : Erreur serveur

**Format de réponse d'erreur** :

```json
{
  "timestamp": "2024-01-15T10:30:00Z",
  "status": 400,
  "error": "Bad Request",
  "message": "Validation failed",
  "errors": [
    {
      "field": "email",
      "message": "Email already exists"
    }
  ],
  "path": "/api/v1/clients"
}
```

### 5.2 Authentification

**JWT (JSON Web Token)** :

- Header : `Authorization: Bearer <token>`
- Expiration : 1 heure (access token)
- Refresh token : 7 jours

**Endpoints** :

```
POST /api/v1/auth/register
POST /api/v1/auth/login
POST /api/v1/auth/refresh
GET  /api/v1/auth/me
POST /api/v1/auth/logout
```

**Exemple login** :

```json
// Request
POST /api/v1/auth/login
{
  "email": "garage@example.com",
  "password": "password123"
}

// Response 200
{
  "accessToken": "eyJhbGciOiJIUzI1NiIs...",
  "refreshToken": "dGVzdCByZWZyZXNoIHRv...",
  "tokenType": "Bearer",
  "expiresIn": 3600,
  "user": {
    "id": "uuid",
    "email": "garage@example.com",
    "firstName": "Jean",
    "lastName": "Dupont",
    "role": "GARAGE_OWNER"
  }
}
```

### 5.3 Endpoints principaux

#### Garages

```
GET    /api/v1/garages
POST   /api/v1/garages
GET    /api/v1/garages/{id}
PUT    /api/v1/garages/{id}
DELETE /api/v1/garages/{id}

GET    /api/v1/public/garages/{slug}
```

#### Appointments

```
GET    /api/v1/garages/{garageId}/appointments
POST   /api/v1/garages/{garageId}/appointments
GET    /api/v1/garages/{garageId}/appointments/{id}
PATCH  /api/v1/garages/{garageId}/appointments/{id}/confirm
PATCH  /api/v1/garages/{garageId}/appointments/{id}/start
PATCH  /api/v1/garages/{garageId}/appointments/{id}/complete
PATCH  /api/v1/garages/{garageId}/appointments/{id}/cancel
PATCH  /api/v1/garages/{garageId}/appointments/{id}/assign-mechanic
DELETE /api/v1/garages/{garageId}/appointments/{id}

GET    /api/v1/garages/{garageId}/appointments/slots?serviceId=...&date=...
POST   /api/v1/public/garages/{slug}/appointments (public booking)
```

#### Clients

```
GET    /api/v1/garages/{garageId}/clients
POST   /api/v1/garages/{garageId}/clients
GET    /api/v1/garages/{garageId}/clients/{id}
PUT    /api/v1/garages/{garageId}/clients/{id}
DELETE /api/v1/garages/{garageId}/clients/{id}
GET    /api/v1/garages/{garageId}/clients/search?q=...
```

#### Quotes, RepairOrders, Invoices

```
GET    /api/v1/garages/{garageId}/quotes
POST   /api/v1/garages/{garageId}/quotes
GET    /api/v1/garages/{garageId}/quotes/{id}
PATCH  /api/v1/garages/{garageId}/quotes/{id}/status
GET    /api/v1/garages/{garageId}/quotes/{id}/pdf

(Similaire pour repair-orders et invoices)
```

### 5.4 Pagination

**Query params** :

- `page` : Numéro de page (0-indexed)
- `size` : Taille de page (défaut: 20)
- `sort` : Champ de tri (ex: `name,asc`)

**Exemple** :

```
GET /api/v1/garages/uuid/clients?page=0&size=20&sort=lastName,asc
```

**Réponse** :

```json
{
  "content": [...],
  "totalElements": 150,
  "totalPages": 8,
  "size": 20,
  "number": 0,
  "first": true,
  "last": false
}
```

---

## 6. Architecture frontend

### 6.1 Structure modulaire

```
src/
├── app/
│   ├── core/                 # Singletons (services globaux)
│   │   ├── auth/
│   │   │   ├── auth.service.ts
│   │   │   ├── auth.guard.ts
│   │   │   └── token.interceptor.ts
│   │   ├── api/
│   │   │   └── api.service.ts
│   │   └── layout/
│   │       ├── header.component.ts
│   │       └── sidebar.component.ts
│   ├── shared/               # Composants réutilisables
│   │   ├── components/
│   │   │   ├── date-picker/
│   │   │   ├── modal/
│   │   │   └── loader/
│   │   ├── pipes/
│   │   └── directives/
│   ├── features/             # Modules métier
│   │   ├── appointments/
│   │   │   ├── appointment-list/
│   │   │   ├── appointment-detail/
│   │   │   ├── appointment-form/
│   │   │   └── appointment.service.ts
│   │   ├── clients/
│   │   ├── vehicles/
│   │   ├── quotes/
│   │   ├── repair-orders/
│   │   ├── invoices/
│   │   └── client-portal/
│   ├── public/               # Pages publiques
│   │   └── booking/
│   ├── models/               # Interfaces TypeScript
│   │   ├── appointment.model.ts
│   │   ├── client.model.ts
│   │   └── ...
│   └── app.component.ts
├── assets/
├── environments/
│   ├── environment.ts
│   └── environment.prod.ts
└── styles/
```

### 6.2 Routing

**Lazy loading** : Modules chargés à la demande

```typescript
const routes: Routes = [
  { path: '', redirectTo: '/dashboard', pathMatch: 'full' },
  { path: 'login', loadChildren: () => import('./auth/auth.module') },
  {
    path: 'dashboard',
    loadChildren: () => import('./features/dashboard/dashboard.module'),
    canActivate: [AuthGuard]
  },
  {
    path: 'appointments',
    loadChildren: () => import('./features/appointments/appointments.module'),
    canActivate: [AuthGuard]
  },
  // ...
  { path: 'public/booking/:slug', loadChildren: () => import('./public/booking/booking.module') },
  { path: '**', component: NotFoundComponent }
];
```

### 6.3 Gestion d'état

**Services + RxJS** :

- Pas de lib externe (NgRx/Akita) pour simplicité
- Services injectables avec BehaviorSubject
- Observables pour réactivité

**Exemple** :

```typescript
@Injectable({ providedIn: 'root' })
export class AppointmentService {
  private appointmentsSubject = new BehaviorSubject<Appointment[]>([]);
  public appointments$ = this.appointmentsSubject.asObservable();

  constructor(private http: HttpClient) {}

  loadAppointments(garageId: string): void {
    this.http.get<Appointment[]>(`/api/v1/garages/${garageId}/appointments`)
      .subscribe(appointments => this.appointmentsSubject.next(appointments));
  }
}
```

### 6.4 Intercepteurs HTTP

**Token Interceptor** : Ajoute JWT automatiquement

```typescript
intercept(req: HttpRequest<any>, next: HttpHandler): Observable<HttpEvent<any>> {
  const token = this.authService.getToken();
  if (token) {
    req = req.clone({
      setHeaders: { Authorization: `Bearer ${token}` }
    });
  }
  return next.handle(req);
}
```

**Error Interceptor** : Gestion centralisée des erreurs

```typescript
intercept(req: HttpRequest<any>, next: HttpHandler): Observable<HttpEvent<any>> {
  return next.handle(req).pipe(
    catchError((error: HttpErrorResponse) => {
      if (error.status === 401) {
        this.authService.logout();
      }
      return throwError(() => error);
    })
  );
}
```

---

## 7. Sécurité

### 7.1 Authentification & Autorisation

**JWT (JSON Web Token)** :

- Signature : HMAC-SHA256
- Claims : userId, email, role, garageId
- Stockage : LocalStorage (frontend)
- Refresh token : HttpOnly cookie (recommandé pour production)

**Spring Security** :

```java
@Configuration
@EnableMethodSecurity
public class SecurityConfig {
  @Bean
  public SecurityFilterChain filterChain(HttpSecurity http) {
    http
      .csrf().disable()
      .authorizeHttpRequests(auth -> auth
        .requestMatchers("/api/v1/auth/**", "/api/v1/public/**").permitAll()
        .requestMatchers("/api/v1/admin/**").hasRole("ADMIN")
        .anyRequest().authenticated()
      )
      .sessionManagement().sessionCreationPolicy(STATELESS)
      .addFilterBefore(jwtAuthFilter, UsernamePasswordAuthenticationFilter.class);
  }
}
```

**Annotations de sécurité** :

```java
@PreAuthorize("hasRole('GARAGE_OWNER')")
@GetMapping("/garages/{id}")
public Garage getGarage(@PathVariable UUID id) { ... }
```

### 7.2 Protection des données

**Chiffrement** :

- Mots de passe : BCrypt (cost factor 12)
- Données sensibles : AES-256 (si nécessaire)
- Communication : TLS 1.3

**RGPD** :

- Consentement explicite enregistré
- Export des données personnelles sur demande
- Suppression (droit à l'oubli) avec anonymisation
- Journalisation des accès

### 7.3 Validation

**Backend** :

```java
public class ClientRequest {
  @NotBlank(message = "First name is required")
  @Size(max = 100)
  private String firstName;

  @Email(message = "Invalid email format")
  private String email;

  @Pattern(regexp = "^\\d{10}$", message = "Phone must be 10 digits")
  private String phone;
}
```

**Frontend** :

```typescript
this.clientForm = this.fb.group({
  firstName: ['', [Validators.required, Validators.maxLength(100)]],
  email: ['', [Validators.required, Validators.email]],
  phone: ['', [Validators.required, Validators.pattern(/^\d{10}$/)]]
});
```

### 7.4 Protection CSRF/XSS

- **CSRF** : Non nécessaire avec JWT stateless (pas de cookies de session)
- **XSS** : Sanitization automatique par Angular
- **SQL Injection** : Requêtes paramétrées (JPA)
- **CORS** : Configuration restrictive en production

---

## 8. Performance

### 8.1 Backend

**Caching** :

- Spring Cache (Caffeine)
- Cache des garages, services (rare modifications)
- TTL : 1h pour données quasi-statiques

**Requêtes optimisées** :

- Fetch LAZY par défaut
- JOIN FETCH explicite si nécessaire
- Index sur colonnes recherchées/triées
- Pagination systématique

**Pool de connexions** :

- HikariCP : 20 connexions max
- Timeout : 30s
- Connection test query

### 8.2 Frontend

**Lazy loading** :

- Modules chargés à la demande
- Réduction bundle initial (~300 KB gzipped)

**OnPush Change Detection** :

- Composants immutables
- Réduction cycles de détection

**Virtual scrolling** :

- Liste clients/appointments longues
- Rendu uniquement éléments visibles

**Service Workers** (PWA) :

- Cache statique (assets)
- Stratégie Cache-First pour images

### 8.3 Base de données

**Index** :

```sql
CREATE INDEX idx_appointments_garage_time ON appointments(garage_id, start_time);
CREATE INDEX idx_appointments_status ON appointments(status);
CREATE INDEX idx_clients_email ON clients(email);
CREATE INDEX idx_vehicles_registration ON vehicles(registration);
```

**Partitioning** (si volumétrie élevée) :

- Partitionnement par date (appointments, invoices)
- Archivage des données > 2 ans

---

## 9. Déploiement

### 9.1 Environnements

**Local (Docker Compose)** :

```yaml
services:
  postgres:
    image: postgres:15
    environment:
      POSTGRES_DB: monpetitatelier
      POSTGRES_USER: user
      POSTGRES_PASSWORD: password
    ports:
      - "5432:5432"

  backend:
    build: ./back
    environment:
      SPRING_DATASOURCE_URL: jdbc:postgresql://postgres:5432/monpetitatelier
      JWT_SECRET: ${JWT_SECRET}
    ports:
      - "8080:8080"
    depends_on:
      - postgres

  frontend:
    build: ./front
    ports:
      - "4200:80"
    depends_on:
      - backend
```

**Production (Kubernetes ou VM)** :

- **Frontend** : Nginx servant le build Angular
- **Backend** : JAR Spring Boot sur JRE 21
- **Database** : PostgreSQL managé (AWS RDS, Azure Database)
- **Reverse proxy** : Nginx/Traefik avec Let's Encrypt

### 9.2 CI/CD

**GitHub Actions** :

```yaml
name: CI/CD

on:
  push:
    branches: [main, develop]

jobs:
  test:
    runs-on: ubuntu-latest
    steps:
      - uses: actions/checkout@v3
      - uses: actions/setup-java@v3
        with:
          java-version: '21'
      - run: mvn test
      - run: npm test --prefix front

  build:
    needs: test
    runs-on: ubuntu-latest
    steps:
      - run: mvn package
      - run: npm run build --prefix front --prod

  deploy:
    needs: build
    if: github.ref == 'refs/heads/main'
    runs-on: ubuntu-latest
    steps:
      - run: docker build -t app:latest .
      - run: docker push registry/app:latest
```

---

## 10. Spécifications fonctionnelles détaillées

### 10.1 Calcul des créneaux disponibles

**Algorithme** :

```
Input:
  - serviceId (durée du service)
  - date (jour souhaité)
  - garageId

Process:
1. Récupérer availabilities du garage pour le jour de la semaine
2. Récupérer closure_days pour vérifier si fermé
3. Récupérer appointments existants pour cette date
4. Générer slots possibles basés sur availability.slot_duration_minutes
5. Pour chaque slot potentiel :
   a. Vérifier si assez de place pour service.duration_minutes
   b. Vérifier pas de chevauchement avec appointments existants
   c. Si OK, ajouter à liste des slots disponibles
6. Retourner liste triée des slots

Output: Liste de créneaux (startTime, endTime)
```

**Exemple** :

```
Availability: 08:00-12:00, slots de 30 min
Service: Vidange, 60 min
Appointments existants: 09:00-10:00

Slots générés:
08:00-09:00 ✅ OK
08:30-09:30 ❌ Chevauchement
09:00-10:00 ❌ Occupé
09:30-10:30 ❌ Chevauchement
10:00-11:00 ✅ OK
10:30-11:30 ✅ OK
11:00-12:00 ✅ OK
11:30-12:30 ❌ Dépasse horaire fermeture
```

### 10.2 Génération de PDF

**iText7** :

```java
public byte[] generateInvoicePdf(Invoice invoice) {
  ByteArrayOutputStream baos = new ByteArrayOutputStream();
  PdfWriter writer = new PdfWriter(baos);
  PdfDocument pdf = new PdfDocument(writer);
  Document document = new Document(pdf);

  // En-tête avec logo
  if (invoice.getGarage().getLogo() != null) {
    Image logo = new Image(ImageDataFactory.create(invoice.getGarage().getLogo()));
    logo.setWidth(100);
    document.add(logo);
  }

  // Informations garage
  document.add(new Paragraph(invoice.getGarage().getName()).setBold());
  document.add(new Paragraph("SIRET: " + invoice.getGarage().getSiret()));

  // Table des lignes
  Table table = new Table(new float[]{3, 1, 1, 1, 1});
  table.addHeaderCell("Description");
  table.addHeaderCell("Qté");
  table.addHeaderCell("PU HT");
  table.addHeaderCell("TVA");
  table.addHeaderCell("Total TTC");

  for (InvoiceLine line : invoice.getLines()) {
    table.addCell(line.getDescription());
    table.addCell(String.valueOf(line.getQuantity()));
    table.addCell(String.format("%.2f €", line.getUnitPriceHT()));
    table.addCell("20%");
    table.addCell(String.format("%.2f €", line.getTotalTTC()));
  }

  document.add(table);

  // Totaux
  document.add(new Paragraph("Total HT: " + invoice.getTotalHT() + " €"));
  document.add(new Paragraph("TVA: " + invoice.getTotalTVA() + " €"));
  document.add(new Paragraph("Total TTC: " + invoice.getTotalTTC() + " €").setBold());

  document.close();
  return baos.toByteArray();
}
```

### 10.3 Workflow de statut

**Appointment** :

```java
@Service
public class AppointmentService {
  public void confirmAppointment(UUID id) {
    Appointment apt = repository.findById(id).orElseThrow();
    if (apt.getStatus() != AppointmentStatus.PENDING) {
      throw new InvalidStatusTransitionException();
    }
    apt.setStatus(AppointmentStatus.CONFIRMED);
    repository.save(apt);
    notificationService.sendConfirmation(apt);
  }

  public void startAppointment(UUID id) {
    Appointment apt = repository.findById(id).orElseThrow();
    if (apt.getStatus() != AppointmentStatus.CONFIRMED) {
      throw new InvalidStatusTransitionException();
    }
    apt.setStatus(AppointmentStatus.IN_PROGRESS);
    repository.save(apt);
  }

  // Similaire pour complete, cancel
}
```

---

## Conclusion

**Mon Petit Atelier** repose sur une architecture moderne et éprouvée :

- **Backend robuste** avec Java/Spring Boot et PostgreSQL
- **Frontend réactif** avec Angular et TypeScript
- **Sécurité** renforcée avec JWT et validation multi-couches
- **Performance** optimisée par caching, indexation et lazy loading
- **Scalabilité** permise par l'architecture stateless et la conteneurisation

Le système est prêt pour une mise en production avec possibilité d'évolution vers une architecture microservices si la charge augmente significativement.
