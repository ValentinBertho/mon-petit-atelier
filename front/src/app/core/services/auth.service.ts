import { Injectable } from '@angular/core';
import { HttpClient } from '@angular/common/http';
import { BehaviorSubject, Observable, tap } from 'rxjs';
import { AuthResponse, LoginRequest, MfaSetupResponse, RegisterRequest } from '../models/user.model';
import { environment } from '../../../environments/environment';

@Injectable({ providedIn: 'root' })
export class AuthService {
  private readonly apiUrl = environment.apiUrl;
  private readonly TOKEN_KEY = 'auth_token';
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

  register(request: RegisterRequest): Observable<AuthResponse> {
    return this.http.post<AuthResponse>(`${this.apiUrl}/auth/register`, request);
  }

  logout(): void {
    const token = this.getToken();
    if (token) {
      this.http.post(`${this.apiUrl}/auth/logout`, {}).subscribe({ error: () => {} });
    }
    localStorage.removeItem(this.TOKEN_KEY);
    localStorage.removeItem(this.USER_KEY);
    this.currentUserSubject.next(null);
  }

  getToken(): string | null {
    return localStorage.getItem(this.TOKEN_KEY);
  }

  isLoggedIn(): boolean {
    return !!this.getToken();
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

  /** true quand la session courante est une observation « voir en tant que » ouverte par un admin. */
  isImpersonating(): boolean {
    return !!this.getCurrentUser()?.impersonatedBy;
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
    localStorage.setItem(this.TOKEN_KEY, response.token);
    localStorage.setItem(this.USER_KEY, JSON.stringify(response));
    this.currentUserSubject.next(response);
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

  storeAuthPublic(response: AuthResponse): void {
    this.storeAuth(response);
  }

  private loadUserFromStorage(): void {
    const userJson = localStorage.getItem(this.USER_KEY);
    if (userJson) {
      try {
        const user = JSON.parse(userJson) as AuthResponse;
        this.currentUserSubject.next(user);
      } catch {
        this.logout();
      }
    }
  }
}
