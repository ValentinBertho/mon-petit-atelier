import { Component, Input } from '@angular/core';
import { CommonModule } from '@angular/common';
import { RouterLink } from '@angular/router';

export interface BreadcrumbItem {
  label: string;
  link?: string | string[];
}

@Component({
  selector: 'app-breadcrumb',
  standalone: true,
  imports: [CommonModule, RouterLink],
  template: `
    <nav class="breadcrumb" aria-label="Fil d'Ariane">
      @for (item of items; track item.label; let last = $last) {
        @if (!last) {
          @if (item.link) {
            <a [routerLink]="item.link" class="breadcrumb-link">{{ item.label }}</a>
          } @else {
            <span class="breadcrumb-text">{{ item.label }}</span>
          }
          <svg class="breadcrumb-sep" width="13" height="13" viewBox="0 0 24 24" fill="none"
            stroke="currentColor" stroke-width="2.5" stroke-linecap="round" stroke-linejoin="round"
            aria-hidden="true">
            <polyline points="9 18 15 12 9 6"/>
          </svg>
        } @else {
          <span class="breadcrumb-current" aria-current="page">{{ item.label }}</span>
        }
      }
    </nav>
  `,
  styles: [`
    :host { display: block; }
    .breadcrumb {
      display: flex;
      align-items: center;
      gap: 3px;
      font-size: 0.8125rem;
      margin-bottom: 14px;
      flex-wrap: wrap;
    }
    .breadcrumb-link {
      color: var(--text-secondary);
      text-decoration: none;
      font-weight: 500;
      padding: 2px 5px;
      border-radius: 4px;
      transition: color 120ms, background 120ms;
      &:hover {
        color: var(--primary);
        background: var(--primary-light);
      }
    }
    .breadcrumb-sep {
      color: var(--border-strong);
      flex-shrink: 0;
    }
    .breadcrumb-current {
      color: var(--text);
      font-weight: 600;
      white-space: nowrap;
      overflow: hidden;
      text-overflow: ellipsis;
      max-width: 240px;
      padding: 2px 0;
    }
    .breadcrumb-text { color: var(--text-secondary); padding: 2px 5px; }
  `]
})
export class BreadcrumbComponent {
  @Input() items: BreadcrumbItem[] = [];
}
