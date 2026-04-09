import { Injectable, inject, NgZone } from '@angular/core';
import { HttpClient } from '@angular/common/http';
import { Observable, Subject } from 'rxjs';
import { Notification } from '../models/notification.model';
import { environment } from '../../../environments/environment';

@Injectable({ providedIn: 'root' })
export class NotificationService {
  private http = inject(HttpClient);
  private zone = inject(NgZone);
  private base = `${environment.apiUrl}/notifications`;

  private sseEventSource: EventSource | null = null;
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

  /** Connect to the SSE stream. Call once after login. */
  connectSse(token: string): void {
    this.disconnectSse();
    const url = `${this.base}/stream`;
    // Include JWT via query param (EventSource doesn't support custom headers)
    this.sseEventSource = new EventSource(`${url}?token=${encodeURIComponent(token)}`);
    this.sseEventSource.addEventListener('notification', (event: MessageEvent) => {
      this.zone.run(() => {
        try {
          const data = JSON.parse(event.data);
          this.sseNotification$.next(data as Notification);
        } catch { /* ignore parse errors */ }
      });
    });
    this.sseEventSource.onerror = () => {
      // Auto-reconnect handled by browser; on persistent error, clean up
      setTimeout(() => this.connectSse(token), 30_000);
    };
  }

  disconnectSse(): void {
    if (this.sseEventSource) {
      this.sseEventSource.close();
      this.sseEventSource = null;
    }
  }
}
