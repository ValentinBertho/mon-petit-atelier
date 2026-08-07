import { Injectable } from '@angular/core';

/**
 * Contexte d'exécution PWA — permet de distinguer l'app installée
 * (lancée depuis l'écran d'accueil) d'une simple visite navigateur.
 */
@Injectable({ providedIn: 'root' })
export class PwaService {

  /** true quand l'app tourne en mode installé (Android/desktop) ou via l'écran d'accueil iOS. */
  get isStandalone(): boolean {
    return window.matchMedia('(display-mode: standalone)').matches
      || (window.navigator as any).standalone === true;
  }
}
