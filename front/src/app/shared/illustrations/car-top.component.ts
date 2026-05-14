import { Component, Input, OnChanges, ChangeDetectionStrategy } from '@angular/core';
import { CommonModule } from '@angular/common';

export interface CarTopZones {
  engine?: 'ok' | 'warn' | 'bad';
  brakes_fl?: 'ok' | 'warn' | 'bad';
  brakes_fr?: 'ok' | 'warn' | 'bad';
  brakes_rl?: 'ok' | 'warn' | 'bad';
  brakes_rr?: 'ok' | 'warn' | 'bad';
  battery?: 'ok' | 'warn' | 'bad';
  exhaust?: 'ok' | 'warn' | 'bad';
}

interface ZoneDot { cx: number; cy: number; color: string; }

@Component({
  selector: 'app-car-top',
  standalone: true,
  imports: [CommonModule],
  changeDetection: ChangeDetectionStrategy.OnPush,
  template: `
    <svg [attr.viewBox]="'0 0 200 360'"
         [attr.width]="width"
         style="display: block; max-width: 100%; height: auto;"
         aria-hidden="true" focusable="false">
      <!-- shadow -->
      <ellipse cx="100" cy="346" rx="80" ry="6" fill="#15110D" opacity="0.10"/>

      <!-- car body (top-down outline) -->
      <path d="M40 40 C 40 22, 56 12, 100 12 C 144 12, 160 22, 160 40 L 160 320 C 160 338, 144 348, 100 348 C 56 348, 40 338, 40 320 Z"
            fill="#FBF7F1" stroke="#15110D" stroke-width="2.5"/>

      <!-- windshield front -->
      <path d="M52 56 L 100 80 L 148 56 L 148 78 C 148 86, 130 92, 100 92 C 70 92, 52 86, 52 78 Z"
            fill="#EFE9DF" stroke="#15110D" stroke-width="1.5" stroke-linejoin="round"/>

      <!-- roof panel -->
      <rect x="56" y="100" width="88" height="160" rx="6" fill="#EFE9DF" stroke="#15110D" stroke-width="1.5"/>

      <!-- rear window -->
      <path d="M52 290 L 100 268 L 148 290 L 148 268 C 148 262, 130 256, 100 256 C 70 256, 52 262, 52 268 Z"
            fill="#EFE9DF" stroke="#15110D" stroke-width="1.5" stroke-linejoin="round"/>

      <!-- wing mirrors -->
      <rect x="32" y="72" width="10" height="8" rx="2" fill="#15110D"/>
      <rect x="158" y="72" width="10" height="8" rx="2" fill="#15110D"/>

      <!-- center dashed line -->
      <line x1="100" y1="100" x2="100" y2="260"
            stroke="#15110D" stroke-width="0.5" stroke-dasharray="3 4" opacity="0.4"/>

      <!-- wheel pads -->
      <rect x="34"  y="70"  width="14" height="44" rx="3" fill="#15110D" opacity="0.85"/>
      <rect x="152" y="70"  width="14" height="44" rx="3" fill="#15110D" opacity="0.85"/>
      <rect x="34"  y="248" width="14" height="44" rx="3" fill="#15110D" opacity="0.85"/>
      <rect x="152" y="248" width="14" height="44" rx="3" fill="#15110D" opacity="0.85"/>

      <!-- Zone dots -->
      @for (dot of dots; track $index) {
        <g>
          <circle [attr.cx]="dot.cx" [attr.cy]="dot.cy" r="11"
                  fill="#fff" [attr.stroke]="dot.color" stroke-width="2.5"/>
          <circle [attr.cx]="dot.cx" [attr.cy]="dot.cy" r="5"
                  [attr.fill]="dot.color"/>
        </g>
      }
    </svg>
  `,
})
export class CarTopComponent implements OnChanges {
  @Input() width: number | string = 200;
  @Input() zones: CarTopZones = {};

  dots: ZoneDot[] = [];

  private readonly COLORS = {
    ok:   '#2D6A4F',
    warn: '#C97A0F',
    bad:  '#B2382A',
  };

  // Zone cx/cy positions on the 200×360 viewBox
  private readonly POSITIONS: Record<string, { cx: number; cy: number }> = {
    engine:    { cx: 100, cy: 42 },
    battery:   { cx:  72, cy: 50 },
    brakes_fl: { cx:  41, cy: 92 },
    brakes_fr: { cx: 159, cy: 92 },
    brakes_rl: { cx:  41, cy: 270 },
    brakes_rr: { cx: 159, cy: 270 },
    exhaust:   { cx: 100, cy: 322 },
  };

  ngOnChanges(): void {
    this.dots = [];
    for (const [key, pos] of Object.entries(this.POSITIONS)) {
      const status = (this.zones as any)[key] as 'ok' | 'warn' | 'bad' | undefined;
      if (status && this.COLORS[status]) {
        this.dots.push({ cx: pos.cx, cy: pos.cy, color: this.COLORS[status] });
      }
    }
  }
}
