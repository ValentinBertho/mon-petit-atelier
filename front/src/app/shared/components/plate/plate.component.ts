import { Component, Input } from '@angular/core';

/**
 * Plaque d'immatriculation dessinée comme la vraie (bande bleue « F », caractères
 * à chasse fixe), ou numéro de série d'un vélo en pastille pointillée.
 * Jamais coupée sur deux lignes.
 */
@Component({
  selector: 'app-plate',
  standalone: true,
  template: `
    @if (serial) {
      <span class="serial" [class.serial--sm]="size === 'sm'" [attr.title]="'N° de série ' + serial">{{ serial }}</span>
    } @else if (value) {
      <span class="plate" [class.plate--sm]="size === 'sm'" [attr.aria-label]="'Immatriculation ' + value">
        <span class="plate__band" aria-hidden="true">F</span>
        <span class="plate__text">{{ value }}</span>
      </span>
    }
  `,
  styles: [`
    :host { display: inline-flex; vertical-align: middle; }
    .plate {
      display: inline-flex;
      align-items: stretch;
      height: 24px;
      border: 1.5px solid #15110D;
      border-radius: 4px;
      background: #fff;
      color: #15110D;
      overflow: hidden;
      white-space: nowrap;
    }
    .plate__band {
      display: inline-flex;
      align-items: flex-end;
      justify-content: center;
      width: 14px;
      padding-bottom: 2px;
      background: #1F4FA8;
      color: #fff;
      font: 600 9px/1 var(--font-ui);
    }
    .plate__text {
      display: inline-flex;
      align-items: center;
      padding: 0 7px;
      font: 600 13px/1 var(--font-mono);
      letter-spacing: 0.04em;
    }
    .plate--sm { height: 20px; }
    .plate--sm .plate__band { width: 11px; font-size: 8px; }
    .plate--sm .plate__text { font-size: 12px; padding: 0 5px; }
    .serial {
      display: inline-flex;
      align-items: center;
      height: 24px;
      padding: 0 8px;
      border: 1.5px dashed var(--line-strong);
      border-radius: 4px;
      font: 500 12px/1 var(--font-mono);
      color: var(--ink-2);
      white-space: nowrap;
    }
    .serial--sm { height: 20px; font-size: 11px; padding: 0 6px; }
  `]
})
export class PlateComponent {
  @Input() value?: string | null;
  /** N° de série d'un vélo : affiché à la place de la plaque. */
  @Input() serial?: string | null;
  @Input() size: 'md' | 'sm' = 'md';
}
