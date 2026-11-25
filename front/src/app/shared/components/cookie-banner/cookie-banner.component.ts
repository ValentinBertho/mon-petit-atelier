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
              Uniquement des cookies techniques (votre session), aucun traceur.
              <a routerLink="/legal/privacy-policy">En savoir plus</a>
            </p>
          </div>
          <div class="cookie-actions">
            <button class="btn btn-primary" (click)="dismiss()">
              OK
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
      padding: 10px 16px calc(10px + env(safe-area-inset-bottom, 0px));
      display: flex;
      align-items: center;
      justify-content: space-between;
      gap: 12px;
    }

    .cookie-text {
      flex: 1;

      p {
        margin: 0;
        color: var(--ink-2);
        font-size: 13px;
        line-height: 1.4;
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
      padding: 8px 18px;
      white-space: nowrap;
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
