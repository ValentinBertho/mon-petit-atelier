import { Component, Input, OnChanges, ChangeDetectionStrategy } from '@angular/core';
import { CommonModule } from '@angular/common';

@Component({
  selector: 'app-km-gauge',
  standalone: true,
  imports: [CommonModule],
  changeDetection: ChangeDetectionStrategy.OnPush,
  template: `
    <div class="km-gauge" [style.width.px]="size" [style.height.px]="size">
      <svg [attr.viewBox]="'0 0 ' + size + ' ' + size"
           [attr.width]="size" [attr.height]="size"
           style="transform: rotate(-90deg); display: block;"
           aria-hidden="true">
        <circle
          [attr.cx]="size / 2" [attr.cy]="size / 2" [attr.r]="radius"
          stroke="var(--night-line)" stroke-width="3" fill="none"/>
        <circle
          [attr.cx]="size / 2" [attr.cy]="size / 2" [attr.r]="radius"
          stroke="var(--orange)" stroke-width="3"
          fill="none" stroke-linecap="round"
          [attr.stroke-dasharray]="circ"
          [attr.stroke-dashoffset]="offset"/>
      </svg>
      <div class="km-gauge-text">
        <span class="km-gauge-value">{{ displayK }}</span>
        <span class="km-gauge-unit">km</span>
      </div>
    </div>
  `,
  styles: [`
    :host { display: inline-block; }
    .km-gauge {
      position: relative;
      flex-shrink: 0;
    }
    .km-gauge-text {
      position: absolute;
      inset: 0;
      display: flex;
      flex-direction: column;
      align-items: center;
      justify-content: center;
      text-align: center;
    }
    .km-gauge-value {
      font-family: var(--font-mono);
      font-size: 17px;
      font-weight: 600;
      letter-spacing: -0.02em;
      color: var(--night-text);
      line-height: 1;
    }
    .km-gauge-unit {
      font-size: 9px;
      color: var(--night-text-2);
      text-transform: uppercase;
      letter-spacing: 0.12em;
      margin-top: 2px;
    }
  `]
})
export class KmGaugeComponent implements OnChanges {
  @Input() value = 0;
  @Input() pct = 0.5;
  @Input() size = 84;

  radius = 0;
  circ = 0;
  offset = 0;
  displayK = '0k';

  ngOnChanges(): void {
    this.radius = this.size / 2 - 8;
    this.circ = 2 * Math.PI * this.radius;
    this.offset = this.circ * (1 - Math.min(1, Math.max(0, this.pct)));
    this.displayK = this.value >= 1000
      ? `${(this.value / 1000).toFixed(0)}k`
      : `${this.value}`;
  }
}
