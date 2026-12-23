import { Component, ElementRef, Input, OnChanges, OnDestroy, OnInit, ViewEncapsulation, inject } from '@angular/core';
import { FacadeGarage, facadeSvg } from '../../../core/facade/facade.mjs';
import { skyAt } from '../../../core/facade/sky';

let nextId = 0;

/**
 * Façade dessinée d'un garage, à la taille de son conteneur. De jour ou de nuit selon l'heure qu'il est,
 * portes ouvertes ou fermées selon `open`.
 */
@Component({
  selector: 'app-facade',
  standalone: true,
  template: '',
  encapsulation: ViewEncapsulation.None,
  styles: [`
    app-facade { display: block; overflow: hidden; background: #D3E4E6; }
    app-facade svg { display: block; width: 100%; height: 100%; }
    app-facade .bulb { animation: facade-bulb 1.9s infinite alternate; }
    @keyframes facade-bulb { from { opacity: 0.55; } to { opacity: 1; } }
    @media (prefers-reduced-motion: reduce) { app-facade .bulb { animation: none; } }
  `]
})
export class FacadeComponent implements OnInit, OnChanges, OnDestroy {
  @Input({ required: true }) garage!: FacadeGarage;
  @Input() open = true;
  /** Ardoise du trottoir : titre, jour, heure. */
  @Input() slot: [string, string, string] | null = null;
  /** Toujours de jour, sans guirlande : pour ce qui s'imprime. */
  @Input() daytime = false;
  /** Lève ou baisse les portes quand `open` change, et à l'arrivée sur la page. */
  @Input() animate = false;
  /** Rue de chaque côté, ciel au-dessus, trottoir devant, dans l'unité du dessin. */
  @Input() margin?: number;
  @Input() air?: number;
  @Input() foot?: number;

  private host: HTMLElement = inject<ElementRef<HTMLElement>>(ElementRef).nativeElement;
  private id = `facade-${nextId++}`;
  private resize?: ResizeObserver;
  private shownOpen = false;

  ngOnInit(): void {
    this.resize = new ResizeObserver(() => this.draw());
    this.resize.observe(this.host);
  }

  ngOnChanges(): void {
    this.draw();
  }

  ngOnDestroy(): void {
    this.resize?.disconnect();
  }

  private draw(): void {
    const { clientWidth: width, clientHeight: height } = this.host;
    if (!width || !height) return;
    const sky = this.daytime ? { night: false, garlands: false } : skyAt();
    this.host.innerHTML = facadeSvg(this.garage, {
      width, height, id: this.id, margin: this.margin, air: this.air, foot: this.foot,
      open: this.open, slot: this.slot, ...sky
    });
    if (this.animate && this.open !== this.shownOpen) this.moveDoors();
    this.shownOpen = this.open;
  }

  private moveDoors(): void {
    if (matchMedia('(prefers-reduced-motion: reduce)').matches) return;
    this.host.querySelectorAll<SVGGElement>('.roll').forEach((door, i) => {
      const lifted = `translateY(${door.dataset['lift']}px)`;
      const closed = 'translateY(0px)';
      door.animate(
        [{ transform: this.open ? closed : lifted }, { transform: this.open ? lifted : closed }],
        { duration: 1350, delay: 250 + i * 220, easing: 'cubic-bezier(.5,.02,.25,1)', fill: 'backwards' }
      );
    });
  }
}
