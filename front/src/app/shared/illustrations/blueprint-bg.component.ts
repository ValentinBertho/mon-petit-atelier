import { Component, ChangeDetectionStrategy } from '@angular/core';

/**
 * Full-screen decorative blueprint background.
 * Grid pattern + faint technical drawing (concentric circles, crosshairs).
 * Designed to be placed as position:absolute inside a position:relative container.
 */
@Component({
  selector: 'app-blueprint-bg',
  standalone: true,
  changeDetection: ChangeDetectionStrategy.OnPush,
  template: `
    <svg class="bp-svg" viewBox="0 0 400 800" aria-hidden="true" focusable="false">
      <defs>
        <pattern id="bp-login-grid" width="24" height="24" patternUnits="userSpaceOnUse">
          <path d="M24 0H0V24" fill="none" class="bp-grid-line"/>
        </pattern>
      </defs>
      <rect width="400" height="800" fill="url(#bp-login-grid)"/>
      <g transform="translate(50, 400)" class="bp-drawing">
        <circle cx="150" cy="100" r="120"/>
        <circle cx="150" cy="100" r="70"/>
        <circle cx="150" cy="100" r="40"/>
        <line x1="0" y1="100" x2="300" y2="100"/>
        <line x1="150" y1="-20" x2="150" y2="220"/>
        <path d="M40 30 L 260 30 L 260 50 L 40 50 Z"/>
      </g>
      <text x="330" y="500" class="bp-label">Ø 120</text>
    </svg>
  `,
  styles: [`
    :host {
      position: absolute;
      inset: 0;
      pointer-events: none;
    }
    .bp-svg {
      position: absolute;
      inset: 0;
      width: 100%;
      height: 100%;
    }
    .bp-grid-line {
      stroke: var(--ink, #15110D);
      stroke-width: 0.4;
      opacity: 0.06;
    }
    .bp-drawing {
      fill: none;
      stroke: var(--ink, #15110D);
      stroke-width: 0.7;
      opacity: 0.10;
    }
    .bp-label {
      font: 600 10px 'JetBrains Mono', monospace;
      letter-spacing: 0.08em;
      fill: var(--ink, #15110D);
      stroke: none;
      opacity: 0.07;
    }
  `],
})
export class BlueprintBgComponent {}
