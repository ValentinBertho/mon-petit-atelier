import { Injectable, inject } from '@angular/core';
import { AuthService } from './auth.service';

const DEFAULT_TEMPLATES = [
  'Votre rendez-vous est confirmé. À bientôt !',
  'Les travaux sont en cours sur votre véhicule.',
  'Votre véhicule est prêt, vous pouvez venir le récupérer.',
  'Nous avons besoin de pièces supplémentaires. Délai estimé : 2 à 3 jours.',
  'Un devis vous a été envoyé par email, merci de le consulter.',
  'Pouvez-vous nous rappeler au sujet de votre véhicule ?',
];

@Injectable({ providedIn: 'root' })
export class MessageTemplateService {
  private authService = inject(AuthService);

  private storageKey(): string {
    return `msg_templates_${this.authService.getGarageId() || 'default'}`;
  }

  getTemplates(): string[] {
    try {
      const raw = localStorage.getItem(this.storageKey());
      if (raw) {
        const parsed = JSON.parse(raw);
        if (Array.isArray(parsed) && parsed.length > 0) return parsed;
      }
    } catch {}
    return [...DEFAULT_TEMPLATES];
  }

  saveTemplates(templates: string[]): void {
    localStorage.setItem(this.storageKey(), JSON.stringify(templates.filter(t => t.trim())));
  }

  resetToDefaults(): void {
    localStorage.removeItem(this.storageKey());
  }
}
