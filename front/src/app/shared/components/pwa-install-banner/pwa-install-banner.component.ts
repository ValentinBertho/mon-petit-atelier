import { Component, OnInit, OnDestroy, HostListener, inject } from '@angular/core';
import { CommonModule } from '@angular/common';
import { PwaService } from '../../../core/services/pwa.service';

export type MobilePlatform = 'ios' | 'android';

/**
 * Pop-up d'aide à l'installation PWA, affichée uniquement sur mobile hors mode installé.
 * iOS n'expose aucune API d'installation : on explique le parcours Partager → « Sur l'écran
 * d'accueil ». Sur Android, le bouton déclenche l'invite native quand le navigateur l'a fournie
 * (`beforeinstallprompt`), sinon on décrit le passage par le menu du navigateur.
 */
@Component({
  selector: 'app-pwa-install-banner',
  standalone: true,
  imports: [CommonModule],
  templateUrl: './pwa-install-banner.component.html',
  styleUrl: './pwa-install-banner.component.scss'
})
export class PwaInstallBannerComponent implements OnInit, OnDestroy {
  showBanner = false;
  platform: MobilePlatform | null = null;
  canPromptInstall = false;

  private pwaService = inject(PwaService);

  private deferredPrompt: any = null;
  private showTimer: ReturnType<typeof setTimeout> | null = null;
  private readonly DISMISSED_KEY = 'pwa_install_dismissed';
  private readonly DISMISS_DURATION_MS = 7 * 24 * 60 * 60 * 1000; // 7 jours
  // Laisse la page s'afficher avant d'ouvrir la pop-up, pour ne pas masquer le premier rendu
  private readonly SHOW_DELAY_MS = 2500;

  ngOnInit(): void {
    if (this.pwaService.isStandalone) return;

    this.platform = detectMobilePlatform(navigator.userAgent, navigator.platform, navigator.maxTouchPoints);
    if (!this.platform || this.isRecentlyDismissed()) return;

    this.showTimer = setTimeout(() => this.showBanner = true, this.SHOW_DELAY_MS);
  }

  ngOnDestroy(): void {
    if (this.showTimer) clearTimeout(this.showTimer);
    this.deferredPrompt = null;
  }

  @HostListener('window:beforeinstallprompt', ['$event'])
  onBeforeInstallPrompt(event: Event): void {
    // Sur desktop on laisse le navigateur proposer l'installation à sa manière
    if (this.platform !== 'android') return;
    event.preventDefault();
    this.deferredPrompt = event;
    this.canPromptInstall = true;
  }

  @HostListener('window:appinstalled')
  onAppInstalled(): void {
    this.close();
  }

  @HostListener('document:keydown.escape')
  onEscape(): void {
    if (this.showBanner) this.dismiss();
  }

  async install(): Promise<void> {
    if (!this.deferredPrompt) return;

    this.deferredPrompt.prompt();
    const { outcome } = await this.deferredPrompt.userChoice;
    // L'invite native n'est utilisable qu'une fois
    this.deferredPrompt = null;
    this.canPromptInstall = false;

    if (outcome === 'accepted') {
      this.close();
    }
  }

  dismiss(): void {
    this.close();
    localStorage.setItem(this.DISMISSED_KEY, Date.now().toString());
  }

  private close(): void {
    this.showBanner = false;
    if (this.showTimer) {
      clearTimeout(this.showTimer);
      this.showTimer = null;
    }
  }

  private isRecentlyDismissed(): boolean {
    const dismissed = localStorage.getItem(this.DISMISSED_KEY);
    if (!dismissed) return false;
    return Date.now() - parseInt(dismissed, 10) < this.DISMISS_DURATION_MS;
  }
}

/** Plateforme mobile du visiteur, `null` sur desktop. */
export function detectMobilePlatform(userAgent: string, platform: string, maxTouchPoints: number): MobilePlatform | null {
  if (/iphone|ipad|ipod/i.test(userAgent)) return 'ios';
  // iPadOS 13+ se présente comme un Mac : seul l'écran tactile le distingue
  if (platform === 'MacIntel' && maxTouchPoints > 1) return 'ios';
  if (/android/i.test(userAgent)) return 'android';
  return null;
}
