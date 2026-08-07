import { Component, OnInit, OnDestroy, HostListener, inject } from '@angular/core';
import { CommonModule } from '@angular/common';
import { PwaService } from '../../../core/services/pwa.service';

@Component({
  selector: 'app-pwa-install-banner',
  standalone: true,
  imports: [CommonModule],
  templateUrl: './pwa-install-banner.component.html',
  styleUrl: './pwa-install-banner.component.scss'
})
export class PwaInstallBannerComponent implements OnInit, OnDestroy {
  showBanner = false;
  isIos = false;
  isStandalone = false;

  private pwaService = inject(PwaService);

  private deferredPrompt: any = null;
  private readonly DISMISSED_KEY = 'pwa_install_dismissed';
  private readonly DISMISS_DURATION_MS = 7 * 24 * 60 * 60 * 1000; // 7 jours

  ngOnInit(): void {
    this.isStandalone = this.pwaService.isStandalone;

    if (this.isStandalone) return;

    this.isIos = /iphone|ipad|ipod/i.test(navigator.userAgent);

    if (this.isIos) {
      this.showBannerIfNotDismissed();
    }
  }

  ngOnDestroy(): void {
    this.deferredPrompt = null;
  }

  @HostListener('window:beforeinstallprompt', ['$event'])
  onBeforeInstallPrompt(event: Event): void {
    event.preventDefault();
    this.deferredPrompt = event;
    this.showBannerIfNotDismissed();
  }

  async install(): Promise<void> {
    if (!this.deferredPrompt) return;

    this.deferredPrompt.prompt();
    const { outcome } = await this.deferredPrompt.userChoice;

    if (outcome === 'accepted') {
      this.showBanner = false;
      this.deferredPrompt = null;
    }
  }

  dismiss(): void {
    this.showBanner = false;
    localStorage.setItem(this.DISMISSED_KEY, Date.now().toString());
  }

  private showBannerIfNotDismissed(): void {
    const dismissed = localStorage.getItem(this.DISMISSED_KEY);
    if (dismissed) {
      const dismissedAt = parseInt(dismissed, 10);
      if (Date.now() - dismissedAt < this.DISMISS_DURATION_MS) return;
    }
    this.showBanner = true;
  }
}
