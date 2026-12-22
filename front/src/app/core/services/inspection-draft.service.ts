import { Injectable, inject } from '@angular/core';
import { InspectionReportItem } from '../models/inspection-report.model';
import { AuthService } from './auth.service';

export interface InspectionDraft {
  /** Version du rapport enregistré sur laquelle la saisie a commencé. */
  base: string;
  savedAt: number;
  notes: string;
  items: InspectionReportItem[];
  /** Point affiché en plein écran au moment de l'interruption, `null` hors plein écran. */
  position: number | null;
}

const PREFIX = 'mpa-inspection:';
const RETENTION_MS = 7 * 24 * 60 * 60 * 1000;

/**
 * Garde sur l'appareil une inspection pas encore enregistrée : un appel, un appareil photo qui fait
 * recharger la page ou une panne de réseau ne font plus perdre la saisie. Rangée par utilisateur,
 * sans nom de client ni plaque, effacée à l'enregistrement et au plus tard après 7 jours.
 */
@Injectable({ providedIn: 'root' })
export class InspectionDraftService {
  private authService = inject(AuthService);

  load(repairOrderId: string): InspectionDraft | null {
    this.purge();
    const key = this.key(repairOrderId);
    return key ? this.read(key) : null;
  }

  save(repairOrderId: string, draft: InspectionDraft): void {
    const key = this.key(repairOrderId);
    if (!key) return;
    try {
      localStorage.setItem(key, JSON.stringify(draft));
    } catch {
      // Stockage plein ou refusé : la saisie reste à l'écran, l'enregistrement n'en dépend pas.
    }
  }

  remove(repairOrderId: string): void {
    const key = this.key(repairOrderId);
    if (key) localStorage.removeItem(key);
  }

  purge(): void {
    Object.keys(localStorage)
      .filter(key => key.startsWith(PREFIX))
      .filter(key => Date.now() - (this.read(key)?.savedAt ?? 0) > RETENTION_MS)
      .forEach(key => localStorage.removeItem(key));
  }

  private read(key: string): InspectionDraft | null {
    try {
      const draft = JSON.parse(localStorage.getItem(key) ?? 'null');
      return Array.isArray(draft?.items) ? draft : null;
    } catch {
      return null;
    }
  }

  /** Rien n'est gardé pendant un « voir en tant que » : ce serait la saisie d'un autre, chez l'admin. */
  private key(repairOrderId: string): string | null {
    const userId = this.authService.getCurrentUser()?.userId;
    return userId && !this.authService.isImpersonating() ? `${PREFIX}${userId}:${repairOrderId}` : null;
  }
}
