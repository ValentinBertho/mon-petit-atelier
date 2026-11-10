import { Component, OnInit } from '@angular/core';
import { CommonModule } from '@angular/common';
import { RouterLink } from '@angular/router';

@Component({
  selector: 'app-cookie-banner',
  standalone: true,
  imports: [CommonModule, RouterLink],
  template: `
    @if (showBanner) {
      <div class="cookie-banner">
        <div class="cookie-content">
          <div class="cookie-text">
            <p>
              <strong>🍪 Cookies strictement nécessaires</strong><br>
              Ce site utilise uniquement des cookies techniques indispensables à son fonctionnement
              (maintien de votre session). Aucun cookie publicitaire ni traceur tiers n'est déposé,
              et aucun consentement n'est donc requis.
              <a routerLink="/legal/privacy-policy">En savoir plus</a>
            </p>
          </div>
          <div class="cookie-actions">
            <button class="btn btn-primary" (click)="dismiss()">
              J'ai compris
            </button>
          </div>
        </div>
      </div>
    }
  `,
  styles: [`
    .cookie-banner {
      position: fixed;
      bottom: 0;
      left: 0;
      right: 0;
      background: var(--paper-2);
      border-top: 1px solid var(--line);
      box-shadow: 0 -4px 12px rgba(0, 0, 0, 0.1);
      z-index: 9999;
      animation: slideUp 0.3s ease-out;
    }

    @keyframes slideUp {
      from {
        transform: translateY(100%);
      }
      to {
        transform: translateY(0);
      }
    }

    .cookie-content {
      max-width: 1200px;
      margin: 0 auto;
      padding: 20px 24px;
      display: flex;
      align-items: center;
      justify-content: space-between;
      gap: 24px;

      @media (max-width: 768px) {
        flex-direction: column;
        text-align: center;
      }
    }

    .cookie-text {
      flex: 1;

      p {
        margin: 0;
        color: var(--ink-2);
        line-height: 1.6;
      }

      strong {
        color: var(--ink);
        font-weight: 600;
      }

      a {
        color: var(--primary-hover);
        text-decoration: underline;
        margin-left: 4px;
      }
    }

    .cookie-actions {
      display: flex;
      gap: 12px;
    }

    .btn {
      padding: 10px 24px;
      border-radius: 8px;
      font-weight: 600;
      cursor: pointer;
      border: none;
      transition: all 0.2s;

      &.btn-primary {
        background: var(--primary);
        color: white;

        &:hover {
          background: var(--primary-hover);
        }
      }

      &.btn-secondary {
        background: var(--paper-sunk);
        color: var(--ink-2);
        border: 1px solid var(--line);

        &:hover {
          background: var(--line);
        }
      }
    }
  `]
})
export class CookieBannerComponent implements OnInit {
  showBanner = false;

  ngOnInit(): void {
    const acknowledged = localStorage.getItem('cookiesNoticeAck');
    if (!acknowledged) {
      setTimeout(() => { this.showBanner = true; }, 1000);
    }
  }

  dismiss(): void {
    localStorage.setItem('cookiesNoticeAck', new Date().toISOString());
    this.showBanner = false;
  }
}
