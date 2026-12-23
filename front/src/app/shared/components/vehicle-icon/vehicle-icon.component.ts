import { Component, Input } from '@angular/core';

/** Silhouette du véhicule selon son type : voiture, moto, utilitaire, vélo. */
@Component({
  selector: 'app-vehicle-icon',
  standalone: true,
  template: `
    <svg [attr.width]="size" [attr.height]="size" viewBox="0 0 32 32" fill="none" stroke="currentColor"
         stroke-width="1.8" stroke-linecap="round" stroke-linejoin="round" aria-hidden="true">
      @switch (kind) {
        @case ('CYCLE') {
          <circle cx="8" cy="21" r="5.5"/><circle cx="24" cy="21" r="5.5"/>
          <path d="M8 21l5-9h8l3 9M13 12l3 9h-8M21 12l-1.5-4H17M12 9h3"/>
        }
        @case ('MOTO') {
          <circle cx="7.5" cy="21.5" r="4.5"/><circle cx="24.5" cy="21.5" r="4.5"/>
          <path d="M7.5 21.5l6-7h6l5 7M13.5 14.5h-4M19.5 14.5l-2-4h-3M17 21.5h-3l-2-4"/>
        }
        @case ('VAN') {
          <path d="M3 22V10a2 2 0 0 1 2-2h15l6 6h1.5A1.5 1.5 0 0 1 29 15.5V22h-2.5M7.5 22h-4.5M21.5 22H12.5M20 8v6h6"/>
          <circle cx="10" cy="22.5" r="2.5"/><circle cx="24" cy="22.5" r="2.5"/>
        }
        @default {
          <path d="M3 21v-4.5l2.5-1 3-5a2 2 0 0 1 1.7-1h10.6a2 2 0 0 1 1.6.8l3.6 5.2 2.4.8A2 2 0 0 1 29.5 18v3h-2.5M8 21H3M22 21H13"/>
          <path d="M8.5 15.5h17"/>
          <circle cx="10.5" cy="21.5" r="2.5"/><circle cx="24.5" cy="21.5" r="2.5"/>
        }
      }
    </svg>
  `,
  styles: [':host { display: inline-flex; color: var(--ink-2); }']
})
export class VehicleIconComponent {
  /** AUTO, MOTO, TRUCK, VAN, CYCLE (comme Vehicle.vehicleType). */
  @Input() type?: string | null;
  @Input() size = 24;

  get kind(): string {
    if (this.type === 'TRUCK') return 'VAN';
    return this.type || 'AUTO';
  }
}
