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
              <strong>🍪 Nous utilisons des cookies</strong><br>
              Ce site utilise uniquement des cookies techniques nécessaires à son fonctionnement.
              <a routerLink="/legal/privacy-policy">En savoir plus</a>
            </p>
          </div>
          <div class="cookie-actions">
            <button class="btn btn-secondary" (click)="declineCookies()">
              Refuser
            </button>
            <button class="btn btn-primary" (click)="acceptCookies()">
              Accepter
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
      background: white;
      border-top: 1px solid #e2e8f0;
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
        color: #475569;
        line-height: 1.6;
      }

      strong {
        color: #1e293b;
        font-weight: 600;
      }

      a {
        color: #667eea;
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
        background: #667eea;
        color: white;

        &:hover {
          background: #5568d3;
        }
      }

      &.btn-secondary {
        background: #f1f5f9;
        color: #475569;
        border: 1px solid #e2e8f0;

        &:hover {
          background: #e2e8f0;
        }
      }
    }
  `]
})
export class CookieBannerComponent implements OnInit {
  showBanner = false;

  ngOnInit(): void {
    const cookiesChoice = localStorage.getItem('cookiesAccepted');
    if (!cookiesChoice) {
      setTimeout(() => { this.showBanner = true; }, 1000);
    }
  }

  acceptCookies(): void {
    localStorage.setItem('cookiesAccepted', 'true');
    localStorage.setItem('cookiesAcceptedDate', new Date().toISOString());
    this.showBanner = false;
  }

  declineCookies(): void {
    localStorage.setItem('cookiesAccepted', 'declined');
    this.showBanner = false;
  }
}
