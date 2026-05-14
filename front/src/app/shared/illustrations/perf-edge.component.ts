import { Component, Input, ChangeDetectionStrategy } from '@angular/core';

/**
 * Decorative perforated edge — a row of half-circles that mimics a paper ticket tear.
 * Place above a ticket card; set [color] to match the page background.
 */
@Component({
  selector: 'app-perf-edge',
  standalone: true,
  changeDetection: ChangeDetectionStrategy.OnPush,
  template: `
    <div class="perf-edge" [style.--perf-color]="color">
      @for (n of holes; track $index) {
        <div class="perf-hole"></div>
      }
    </div>
  `,
  styles: [`
    :host { display: block; }
    .perf-edge {
      display: flex;
      justify-content: space-between;
      padding: 0 6px;
      height: 10px;
      margin-bottom: -1px;
    }
    .perf-hole {
      width: 14px;
      height: 10px;
      border-radius: 0 0 14px 14px;
      background: var(--perf-color, var(--paper));
    }
  `],
})
export class PerfEdgeComponent {
  /** Background color behind the edge (so holes appear transparent). Defaults to page background. */
  @Input() color = 'var(--paper)';
  /** Number of holes to render. */
  @Input() count = 14;

  get holes(): number[] { return Array.from({ length: this.count }, (_, i) => i); }
}
