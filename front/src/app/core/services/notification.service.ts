import { Injectable, inject, NgZone } from '@angular/core';
import { HttpClient } from '@angular/common/http';
import { Observable, Subject, Subscription } from 'rxjs';
import { Notification } from '../models/notification.model';
import { environment } from '../../../environments/environment';

interface SseTokenResponse {
  sseToken: string;
  expiresIn: number;
}

@Injectable({ providedIn: 'root' })
export class NotificationService {
  /** Tentatives de reconnexion consécutives avant abandon (le polling HTTP prend le relais). */
  private static readonly MAX_RECONNECT_ATTEMPTS = 5;
  private static readonly BASE_RECONNECT_DELAY_MS = 1_000;
  private static readonly MAX_RECONNECT_DELAY_MS = 30_000;
  /** En deçà, on considère que le flux n'a jamais vraiment tenu : le compteur n'est pas remis à zéro. */
  private static readonly HEALTHY_STREAM_MS = 5_000;

  private http = inject(HttpClient);
  private zone = inject(NgZone);
  private base = `${environment.apiUrl}/notifications`;
  private sseTokenUrl = `${environment.apiUrl}/auth/sse-token`;

  private sseEventSource: EventSource | null = null;
  private tokenRequest: Subscription | null = null;
  private reconnectTimer: ReturnType<typeof setTimeout> | null = null;
  private reconnectAttempts = 0;
  private streamOpenedAt = 0;
  private stopped = true;

  readonly sseNotification$ = new Subject<Notification>();

  getNotifications(): Observable<Notification[]> {
    return this.http.get<Notification[]>(this.base);
  }

  getUnread(): Observable<Notification[]> {
    return this.http.get<Notification[]>(`${this.base}/unread`);
  }

  getUnreadCount(): Observable<number> {
    return this.http.get<number>(`${this.base}/unread/count`);
  }

  markAsRead(id: string): Observable<void> {
    return this.http.patch<void>(`${this.base}/${id}/read`, {});
  }

  markAllAsRead(): Observable<void> {
    return this.http.patch<void>(`${this.base}/read-all`, {});
  }

  /**
   * Ouvre le flux SSE. À appeler une fois après connexion.
   *
   * <p>`EventSource` ne sait pas porter d'en-tête `Authorization` : le serveur authentifie ces
   * connexions avec un jeton éphémère à usage unique (`POST /auth/sse-token`, 30 s de validité),
   * lu en query param `sseToken`. Chaque ouverture de flux consomme un jeton neuf.
   */
  connectSse(): void {
    this.disconnectSse();
    this.stopped = false;
    this.reconnectAttempts = 0;
    this.openStream();
  }

  disconnectSse(): void {
    this.stopped = true;
    this.clearReconnectTimer();
    this.tokenRequest?.unsubscribe();
    this.tokenRequest = null;
    this.closeStream();
  }

  private openStream(): void {
    this.tokenRequest?.unsubscribe();
    this.tokenRequest = this.http.post<SseTokenResponse>(this.sseTokenUrl, {}).subscribe({
      next: response => {
        if (this.stopped) return;
        this.openEventSource(response.sseToken);
      },
      error: () => this.scheduleReconnect(),
    });
  }

  private openEventSource(sseToken: string): void {
    this.closeStream();
    const source = new EventSource(`${this.base}/stream?sseToken=${encodeURIComponent(sseToken)}`);
    this.sseEventSource = source;
    this.streamOpenedAt = Date.now();

    source.addEventListener('notification', (event: MessageEvent) => {
      this.zone.run(() => {
        try {
          this.sseNotification$.next(JSON.parse(event.data) as Notification);
        } catch { /* charge utile illisible : on ignore l'événement */ }
      });
    });

    source.onopen = () => {
      this.streamOpenedAt = Date.now();
    };

    source.onerror = () => {
      // Le jeton étant à usage unique, la reconnexion automatique du navigateur rejouerait un
      // jeton déjà consommé et bouclerait en 401. On ferme et on repart d'un jeton neuf.
      const heldFor = Date.now() - this.streamOpenedAt;
      this.closeStream();
      if (heldFor >= NotificationService.HEALTHY_STREAM_MS) {
        this.reconnectAttempts = 0;
      }
      this.scheduleReconnect();
    };
  }

  private scheduleReconnect(): void {
    if (this.stopped || this.reconnectTimer) return;
    if (this.reconnectAttempts >= NotificationService.MAX_RECONNECT_ATTEMPTS) {
      // Abandon volontaire : sans cette borne, un jeton systématiquement refusé produirait une
      // boucle de requêtes sans fin. Le rafraîchissement périodique du compteur non lus assure
      // le repli fonctionnel.
      this.stopped = true;
      return;
    }

    const delay = Math.min(
      NotificationService.MAX_RECONNECT_DELAY_MS,
      NotificationService.BASE_RECONNECT_DELAY_MS * 2 ** this.reconnectAttempts,
    );
    this.reconnectAttempts++;
    this.reconnectTimer = setTimeout(() => {
      this.reconnectTimer = null;
      if (!this.stopped) this.openStream();
    }, delay);
  }

  private clearReconnectTimer(): void {
    if (this.reconnectTimer) {
      clearTimeout(this.reconnectTimer);
      this.reconnectTimer = null;
    }
  }

  private closeStream(): void {
    if (this.sseEventSource) {
      this.sseEventSource.close();
      this.sseEventSource = null;
    }
  }
}
