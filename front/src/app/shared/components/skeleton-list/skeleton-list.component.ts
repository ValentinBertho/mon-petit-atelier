import { Component, Input } from '@angular/core';
import { CommonModule } from '@angular/common';

@Component({
  selector: 'app-skeleton-list',
  standalone: true,
  imports: [CommonModule],
  template: `
    <div class="skeleton-list" [attr.aria-busy]="true" aria-label="Chargement...">
      @for (row of rows; track $index) {
        <div class="skeleton-row">
          <div class="skeleton-cell skeleton-cell--sm"></div>
          <div class="skeleton-cell skeleton-cell--lg"></div>
          <div class="skeleton-cell skeleton-cell--md"></div>
          <div class="skeleton-cell skeleton-cell--sm"></div>
        </div>
      }
    </div>
  `,
  styles: [`
    .skeleton-list { display: flex; flex-direction: column; gap: 0; }
    .skeleton-row {
      display: flex; align-items: center; gap: 16px;
      padding: 14px 20px;
      border-bottom: 1px solid var(--line);
      &:last-child { border-bottom: none; }
    }
    .skeleton-cell {
      height: 14px; border-radius: 6px;
      background: linear-gradient(90deg, var(--paper-sunk) 25%, var(--line) 50%, var(--paper-sunk) 75%);
      background-size: 200% 100%;
      animation: shimmer 1.4s infinite;
      flex-shrink: 0;
      &--sm  { width: 60px; }
      &--md  { width: 120px; }
      &--lg  { flex: 1; max-width: 220px; }
    }
    @keyframes shimmer {
      0%   { background-position: 200% 0; }
      100% { background-position: -200% 0; }
    }
  `]
})
export class SkeletonListComponent {
  @Input() rowCount = 6;
  get rows() { return Array(this.rowCount).fill(0); }
}
