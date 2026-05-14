import { Component, Input, ChangeDetectionStrategy } from '@angular/core';
import { CommonModule } from '@angular/common';

/**
 * Compact stat tile for rail / summary sections.
 * Ported from handoff/00_design_reference/app/illustrations.jsx → StatTile.
 *
 * Usage:
 *   <app-stat-tile label="CA total" value="4 200 €" sub="+12% ce mois" trend="up" />
 *   <app-stat-tile label="Visites" value="18" tone="night" />
 */
@Component({
  selector: 'app-stat-tile',
  standalone: true,
  imports: [CommonModule],
  changeDetection: ChangeDetectionStrategy.OnPush,
  template: `
    <div class="stat-tile" [class.stat-tile--night]="tone === 'night'">
      <div class="stat-tile__label label-eyebrow">{{ label }}</div>
      <div class="stat-tile__bottom">
        <div class="stat-tile__value display-sm tnum">{{ value }}</div>
        @if (sub) {
          <div class="stat-tile__sub">
            @if (trend) {
              <span class="stat-tile__trend" [class.stat-tile__trend--up]="trend === 'up'" [class.stat-tile__trend--down]="trend === 'down'">
                {{ trend === 'up' ? '↑' : '↓' }}
              </span>
            }
            {{ sub }}
          </div>
        }
      </div>
    </div>
  `,
  styles: [`
    .stat-tile {
      background: var(--paper-2);
      border: 1px solid var(--line);
      border-radius: var(--radius-lg);
      padding: 14px 14px 16px;
      flex: 1;
      min-width: 0;
      display: flex;
      flex-direction: column;
      justify-content: space-between;
      gap: 12px;
      min-height: 88px;

      &--night {
        background: var(--night);
        border-color: transparent;
        color: var(--night-text);

        .stat-tile__label { color: var(--night-text-2); }
        .stat-tile__sub    { color: var(--night-text-2); }
      }
    }

    .stat-tile__label {
      color: var(--ink-3);
    }

    .stat-tile__bottom {
      display: flex;
      flex-direction: column;
      gap: 2px;
    }

    .stat-tile__value {
      font-family: var(--font-display);
      line-height: 1;
    }

    .stat-tile__sub {
      font-size: 11.5px;
      color: var(--ink-3);
    }

    .stat-tile__trend {
      font-weight: 600;
      margin-right: 4px;

      &--up   { color: var(--success); }
      &--down { color: var(--danger); }
    }
  `],
})
export class StatTileComponent {
  @Input() label = '';
  @Input() value: string | number = '';
  @Input() sub?: string;
  @Input() trend?: 'up' | 'down';
  @Input() tone: 'paper' | 'night' = 'paper';
}
