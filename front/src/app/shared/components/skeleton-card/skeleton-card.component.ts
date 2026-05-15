import { Component, Input } from '@angular/core';

@Component({
  selector: 'app-skeleton-card',
  standalone: true,
  template: `
    <div class="skeleton-card" aria-busy="true" aria-label="Chargement...">
      <div class="sk-eyebrow"></div>
      <div class="sk-value"></div>
      <div class="sk-label"></div>
    </div>
  `,
  styles: [`
    .skeleton-card {
      background: var(--paper-2);
      border: 1.5px solid var(--line);
      border-radius: var(--radius-xl);
      padding: 20px;
      display: flex; flex-direction: column; gap: 10px;
    }
    .sk-eyebrow, .sk-value, .sk-label {
      border-radius: 6px;
      background: linear-gradient(90deg, var(--paper-sunk) 25%, var(--line) 50%, var(--paper-sunk) 75%);
      background-size: 200% 100%;
      animation: shimmer 1.4s infinite;
    }
    .sk-eyebrow { width: 80px; height: 10px; }
    .sk-value   { width: 60px; height: 32px; border-radius: 8px; }
    .sk-label   { width: 120px; height: 12px; }
    @keyframes shimmer {
      0%   { background-position: 200% 0; }
      100% { background-position: -200% 0; }
    }
  `]
})
export class SkeletonCardComponent {}
