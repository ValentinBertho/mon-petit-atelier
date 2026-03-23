import { Injectable, inject } from '@angular/core';
import { HttpClient } from '@angular/common/http';
import { SwPush } from '@angular/service-worker';
import { AuthService } from './auth.service';
import { environment } from '../../../environments/environment';

const VAPID_PUBLIC_KEY = 'BJVPS4lAvVmygXWdVuojOp8XuRTxheVRFg8dAjRSpd6X5IDf5OXTuV6EE-lVhQilx6mvdxv_PPWHspkluTccox0';

@Injectable({ providedIn: 'root' })
export class PushNotificationService {
  private http = inject(HttpClient);
  private swPush = inject(SwPush);
  private authService = inject(AuthService);
  private readonly apiUrl = environment.apiUrl;

  get isSupported(): boolean {
    return this.swPush.isEnabled;
  }

  async subscribeIfSupported(): Promise<void> {
    if (!this.swPush.isEnabled) return;

    const garageId = this.authService.getGarageId();
    if (!garageId) return;

    try {
      const sub = await this.swPush.requestSubscription({ serverPublicKey: VAPID_PUBLIC_KEY });
      const keys = (sub as any).toJSON().keys as { p256dh: string; auth: string };
      this.http.post(`${this.apiUrl}/garages/${garageId}/push-subscriptions`, {
        endpoint: sub.endpoint,
        p256dh: keys.p256dh,
        authKey: keys.auth
      }).subscribe({ error: (e) => console.warn('Push subscription error:', e) });
    } catch (e) {
      // User denied or not supported — silent fail
    }
  }

  listenForMessages(): void {
    if (!this.swPush.isEnabled) return;
    this.swPush.messages.subscribe((msg: any) => {
      // Messages received while app is in foreground (SW handles background ones)
      console.log('Push message received in app:', msg);
    });
  }
}
