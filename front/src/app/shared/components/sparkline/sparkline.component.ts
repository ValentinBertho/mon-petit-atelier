import { Component, Input, OnChanges } from '@angular/core';
import { CommonModule } from '@angular/common';

@Component({
  selector: 'app-sparkline',
  standalone: true,
  imports: [CommonModule],
  template: `
    <svg [attr.viewBox]="'0 0 ' + w + ' ' + h" width="100%" [attr.height]="h"
         preserveAspectRatio="none" style="display:block;overflow:visible">
      <defs>
        <linearGradient [attr.id]="gradId" x1="0" y1="0" x2="0" y2="1">
          <stop offset="0%" stop-color="var(--orange)" stop-opacity="0.18"/>
          <stop offset="100%" stop-color="var(--orange)" stop-opacity="0"/>
        </linearGradient>
      </defs>
      <path [attr.d]="areaPath" [attr.fill]="'url(#' + gradId + ')'"/>
      <path [attr.d]="linePath" fill="none" stroke="var(--orange)"
            stroke-width="1.8" stroke-linecap="round" stroke-linejoin="round"/>
      @if (lastX !== null) {
        <circle [attr.cx]="lastX" [attr.cy]="lastY" r="3.5"
                fill="var(--orange)" stroke="var(--paper-2)" stroke-width="2"/>
      }
    </svg>
  `,
})
export class SparklineComponent implements OnChanges {
  @Input() data: number[] = [28, 32, 24, 40, 36, 44, 42, 52, 48, 60];

  readonly w = 280;
  readonly h = 40;
  readonly gradId = 'sl-' + Math.random().toString(36).slice(2, 7);

  linePath = '';
  areaPath = '';
  lastX: number | null = null;
  lastY: number | null = null;

  ngOnChanges(): void {
    this.compute();
  }

  ngOnInit(): void {
    this.compute();
  }

  private compute(): void {
    const pts = this.data.length > 0 ? this.data : [0, 0];
    const max = Math.max(...pts) || 1;
    const { w, h } = this;
    const pad = 4;
    const coords = pts.map((v, i) => ({
      x: pts.length === 1 ? w / 2 : (i / (pts.length - 1)) * w,
      y: pad + (h - pad * 2) * (1 - v / max),
    }));
    this.linePath = coords.map((p, i) => `${i === 0 ? 'M' : 'L'} ${p.x.toFixed(1)} ${p.y.toFixed(1)}`).join(' ');
    this.areaPath = this.linePath + ` L ${w} ${h} L 0 ${h} Z`;
    const last = coords[coords.length - 1];
    this.lastX = last.x;
    this.lastY = last.y;
  }
}
