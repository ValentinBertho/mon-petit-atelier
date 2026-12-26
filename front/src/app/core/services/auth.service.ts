import { rememberTrial } from '../signup-source';
import { Injectable } from '@angular/core';
import { HttpClient } from '@angular/common/http';
import { BehaviorSubject, Observable, finalize, map, shareReplay, tap } from 'rxjs';
import { AuthResponse, LoginRequest, MfaSetupResponse, RegisterRequest } from '../models/user.model';
import { environment } from '../../../environments/environment';

import { clearOfflineRepairOrders } from '../offline-repair-orders';
@Injectable({ providedIn: 'root' })
export class AuthService {
  private readonly apiUrl = environment.apiUrl;
  /** Ancienne clé : le jeton y était stocké avant de ne vivre que dans le cookie httpOnly. */
  private readonly LEGACY_TOKEN_KEY = 'auth_token';
  private readonly USER_KEY = 'auth_user';

  private currentUserSubject = new BehaviorSubject<AuthResponse | null>(null);
  currentUser$ = this.currentUserSubject.asObservable();

  constructor(private http: HttpClient) {
    this.loadUserFromStorage();
  }

  login(request: LoginRequest): Observable<AuthResponse> {
    return this.http.post<AuthResponse>(`${this.apiUrl}/auth/login`, request).pipe(
      // Un admin n'a pas encore de session à ce stade : rien à mémoriser avant le code.
      tap(response => { if (!response.mfaRequired) this.storeAuth(response); })
    );
  }

  setupMfa(mfaToken: string): Observable<MfaSetupResponse> {
    return this.http.post<MfaSetupResponse>(`${this.apiUrl}/auth/mfa/setup`, { mfaToken });
  }

  verifyMfa(mfaToken: string, code: string): Observable<AuthResponse> {
    return this.http.post<AuthResponse>(`${this.apiUrl}/auth/mfa/verify`, { mfaToken, code }).pipe(
      tap(response => this.storeAuth(response))
    );
  }

  /** Le bouton « Essayer sans inscription » n'apparaît que si l'essai est ouvert côté serveur. */
  isDemoAvailable(): Observable<boolean> {
    return this.http.get<{ enabled: boolean }>(`${this.apiUrl}/auth/demo`).pipe(map(r => !!r.enabled));
  }

  /** Crée un atelier d'essai (garage auto, ou atelier vélo si `bike`) et y ouvre une session de gérant. */
  startDemo(bike = false): Observable<AuthResponse> {
    return this.http.post<AuthResponse>(`${this.apiUrl}/auth/demo`, { garageType: bike ? 'CYCLE' : 'AUTO' }).pipe(
      tap(response => {
        rememberTrial(response.trialToken);
        this.storeAuth({ ...response, trialToken: undefined });
      })
    );
  }

  register(request: RegisterRequest): Observable<AuthResponse> {
    return this.http.post<AuthResponse>(`${this.apiUrl}/auth/register`, request);
  }

  logout(): void {
    if (this.isLoggedIn()) {
      // Le serveur révoque le jeton et efface les cookies : le front ne peut pas les effacer lui-même.
      this.http.post(`${this.apiUrl}/auth/logout`, {}).subscribe({ error: () => {} });
    }
    localStorage.removeItem(this.LEGACY_TOKEN_KEY);
    localStorage.removeItem(this.USER_KEY);
    clearOfflineRepairOrders();
    this.currentUserSubject.next(null);
  }

  /**
   * Le jeton de session vit dans un cookie httpOnly que le script ne peut pas lire : on sait
   * seulement qu'un profil a été mémorisé à la connexion. Si le cookie a expiré, le premier appel
   * répond 401 et l'intercepteur d'erreurs referme la session.
   */
  isLoggedIn(): boolean {
    return !!this.currentUserSubject.value;
  }

  private refreshInFlight: Observable<void> | null = null;

  /**
   * Renouvelle la session : le cookie d'accès dure une heure, celui de renouvellement sept jours.
   * Plusieurs appels refusés au même moment partagent un seul renouvellement, sinon le second
   * présenterait un jeton déjà consommé (il ne sert qu'une fois).
   */
  refreshSession(): Observable<void> {
    if (!this.refreshInFlight) {
      this.refreshInFlight = this.http.post(`${this.apiUrl}/auth/refresh`, {}).pipe(
        map(() => undefined),
        finalize(() => { this.refreshInFlight = null; }),
        shareReplay(1)
      );
    }
    return this.refreshInFlight;
  }

  getCurrentUser(): AuthResponse | null {
    return this.currentUserSubject.value;
  }

  /**
   * Propriétaire d'atelier. Factures, encaissements et paramètres lui sont réservés côté API :
   * les écrans masquent ces entrées pour un mécanicien plutôt que d'afficher un refus.
   */
  isGarageOwner(): boolean {
    return this.getCurrentUser()?.role === 'GARAGE_OWNER';
  }

  /** Client d'un atelier : son espace connaît déjà son nom et ses véhicules. */
  isClient(): boolean {
    return this.getCurrentUser()?.role === 'CLIENT';
  }

  /** Atelier vélo : on y parle de vélos, de numéro de série, jamais de plaque ni de kilométrage. */
  isBikeWorkshop(): boolean {
    return this.getCurrentUser()?.garageType === 'CYCLE';
  }

  /** Le type d'atelier vient de changer (assistant de démarrage) : menus et libellés suivent sans reconnexion. */
  updateGarageType(garageType: string | null | undefined): void {
    const current = this.getCurrentUser();
    if (!current || !garageType || current.garageType === garageType) return;
    this.storeAuth({ ...current, garageType } as AuthResponse);
  }

  /** true quand la session courante est une observation « voir en tant que » ouverte par un admin. */
  isImpersonating(): boolean {
    return !!this.getCurrentUser()?.impersonatedBy;
  }

  /** Session ouverte par « Essayer sans inscription » sur un atelier d'essai. */
  isDemo(): boolean {
    return !!this.getCurrentUser()?.demoExpiresAt;
  }

  /**
   * Ouvre une session d'observation sur un utilisateur. Le jeton renvoyé remplace celui de l'admin :
   * son propre jeton n'est volontairement pas conservé côté navigateur, c'est le serveur qui le
   * ré-émet à la sortie après avoir revérifié ses droits.
   */
  impersonate(userId: string): Observable<AuthResponse> {
    return this.http.post<AuthResponse>(`${this.apiUrl}/admin/impersonate/${userId}`, {}).pipe(
      tap(response => this.storeAuth(response))
    );
  }

  /** Referme l'observation et restaure la session administrateur. */
  stopImpersonation(): Observable<AuthResponse> {
    return this.http.post<AuthResponse>(`${this.apiUrl}/auth/stop-impersonation`, {}).pipe(
      tap(response => this.storeAuth(response))
    );
  }

  getGarageId(): string | null {
    const user = this.getCurrentUser();
    if (!user?.garageId || user.garageId === 'undefined') {
      return null;
    }

    const uuidRegex =
      /^[0-9a-f]{8}-[0-9a-f]{4}-[1-5][0-9a-f]{3}-[89ab][0-9a-f]{3}-[0-9a-f]{12}$/i;
    return uuidRegex.test(user.garageId) ? user.garageId : null;
  }

  private storeAuth(response: AuthResponse): void {
    const profile = this.withoutTokens(response);
    localStorage.removeItem(this.LEGACY_TOKEN_KEY);
    localStorage.setItem(this.USER_KEY, JSON.stringify(profile));
    this.currentUserSubject.next(profile);
  }

  /** Le profil mémorisé ne contient aucun jeton : un script injecté dans la page ne peut pas voler la session. */
  private withoutTokens(response: AuthResponse): AuthResponse {
    const { token, refreshToken, mfaToken, ...profile } = response as AuthResponse & Record<string, unknown>;
    return profile as AuthResponse;
  }

  forgotPassword(email: string): Observable<any> {
    return this.http.post(`${this.apiUrl}/auth/forgot-password`, { email });
  }

  resetPassword(token: string, newPassword: string): Observable<any> {
    return this.http.post(`${this.apiUrl}/auth/reset-password`, { token, newPassword });
  }

  setPassword(token: string, password: string): Observable<any> {
    return this.http.post(`${this.apiUrl}/auth/set-password`, { token, password });
  }

  validateToken(token: string): Observable<any> {
    return this.http.get(`${this.apiUrl}/auth/validate-token/${encodeURIComponent(token.trim())}`);
  }

  loginWithMagicLink(token: string): Observable<AuthResponse> {
    return this.http.get<AuthResponse>(
      `${this.apiUrl}/public/magic-link/auth?token=${encodeURIComponent(token)}`
    ).pipe(
      tap(response => this.storeAuth(response))
    );
  }

  private loadUserFromStorage(): void {
    const userJson = localStorage.getItem(this.USER_KEY);
    if (userJson) {
      try {
        const user = this.withoutTokens(JSON.parse(userJson) as AuthResponse);
        // Sessions ouvertes avant le passage au cookie seul : on retire les jetons déjà stockés.
        localStorage.removeItem(this.LEGACY_TOKEN_KEY);
        localStorage.setItem(this.USER_KEY, JSON.stringify(user));
        this.currentUserSubject.next(user);
      } catch {
        this.logout();
      }
    }
  }
}
