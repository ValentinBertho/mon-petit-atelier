import { Component, Input, ChangeDetectionStrategy } from '@angular/core';

/**
 * Stylized side-view car silhouette.
 * Ported from handoff/00_design_reference/app/illustrations.jsx → CarSide.
 *
 * Usage:
 *   <app-car-side [width]="280" color="#E8531A" tint="#FCE4D5" body="#0A0907" accent="#FBF7F1" />
 */
@Component({
  selector: 'app-car-side',
  standalone: true,
  changeDetection: ChangeDetectionStrategy.OnPush,
  template: `
    <svg
      viewBox="0 0 320 130"
      [attr.width]="width"
      style="display: block; max-width: 100%; height: auto;"
      aria-hidden="true"
      focusable="false"
    >
      <!-- shadow -->
      <ellipse cx="160" cy="118" rx="125" ry="6" [attr.fill]="body" opacity="0.12"/>

      <!-- body main -->
      <path
        d="M30 95 C 32 80, 42 76, 56 76 L 86 76 L 105 50 C 112 42, 122 38, 134 38 L 208 38 C 220 38, 232 42, 244 50 L 268 70 L 286 74 C 296 76, 302 84, 302 92 L 302 100 C 302 104, 298 107, 294 107 L 250 107"
        [attr.fill]="color" [attr.stroke]="body"
        stroke-width="2.5" stroke-linejoin="round" stroke-linecap="round"
      />
      <!-- body rear -->
      <path
        d="M30 95 L 30 100 C 30 104, 34 107, 38 107 L 70 107"
        [attr.fill]="color" [attr.stroke]="body"
        stroke-width="2.5" stroke-linejoin="round" stroke-linecap="round"
      />

      <!-- window front -->
      <path
        d="M115 55 L 127 45 C 132 42, 138 41, 144 41 L 173 41 L 173 72 L 113 72 Z"
        [attr.fill]="accent" [attr.stroke]="body" stroke-width="2" stroke-linejoin="round"
      />
      <!-- window rear -->
      <path
        d="M178 41 L 204 41 C 212 41, 222 44, 232 50 L 244 60 L 244 72 L 178 72 Z"
        [attr.fill]="accent" [attr.stroke]="body" stroke-width="2" stroke-linejoin="round"
      />
      <!-- pillar B -->
      <line x1="175.5" y1="42" x2="175.5" y2="72" [attr.stroke]="body" stroke-width="2"/>

      <!-- door crease -->
      <line x1="160" y1="76" x2="160" y2="100" [attr.stroke]="body" stroke-width="1.5" opacity="0.5"/>

      <!-- handles -->
      <line x1="125" y1="82" x2="140" y2="82" [attr.stroke]="body" stroke-width="2" stroke-linecap="round"/>
      <line x1="186" y1="82" x2="201" y2="82" [attr.stroke]="body" stroke-width="2" stroke-linecap="round"/>

      <!-- headlight -->
      <path d="M286 80 L 300 84 L 300 92 L 286 92 Z" [attr.fill]="tint" [attr.stroke]="body" stroke-width="1.5"/>

      <!-- tail light -->
      <rect x="32" y="83" width="10" height="9" rx="2" [attr.fill]="tint" [attr.stroke]="body" stroke-width="1.5"/>

      <!-- wheel front -->
      <circle cx="85" cy="107" r="15" [attr.fill]="body"/>
      <circle cx="85" cy="107" r="9"  [attr.fill]="tint"/>
      <circle cx="85" cy="107" r="3"  [attr.fill]="body"/>

      <!-- wheel rear -->
      <circle cx="245" cy="107" r="15" [attr.fill]="body"/>
      <circle cx="245" cy="107" r="9"  [attr.fill]="tint"/>
      <circle cx="245" cy="107" r="3"  [attr.fill]="body"/>
    </svg>
  `,
})
export class CarSideComponent {
  @Input() width: number | string = 280;
  /** Carrosserie (main body fill) */
  @Input() color = '#E8531A';
  /** Tint (rims, lights) */
  @Input() tint = '#FCE4D5';
  /** Body outlines + wheels */
  @Input() body = '#0A0907';
  /** Window glass */
  @Input() accent = '#FBF7F1';
}
