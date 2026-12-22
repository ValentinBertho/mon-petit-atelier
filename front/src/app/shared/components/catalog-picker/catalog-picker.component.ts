import { Component, EventEmitter, Input, Output } from '@angular/core';
import { DecimalPipe } from '@angular/common';
import { FormsModule } from '@angular/forms';
import { WorkshopCatalogItem } from '../../../core/models/garage.model';

/**
 * Ajout d'une ligne depuis les tarifs de l'atelier : on tape quelques lettres, on touche l'article, il est
 * ajouté. Remplace la liste déroulante sans recherche suivie d'un bouton « + » sans libellé.
 */
@Component({
  selector: 'app-catalog-picker',
  standalone: true,
  imports: [FormsModule, DecimalPipe],
  template: `
    <div class="cp-wrap">
      <div class="cp-search">
        <svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2" stroke-linecap="round" aria-hidden="true"><circle cx="11" cy="11" r="7"/><line x1="21" y1="21" x2="16.65" y2="16.65"/></svg>
        <input type="search" [(ngModel)]="query" [ngModelOptions]="{standalone: true}"
               (focus)="open = true" (keydown.enter)="$event.preventDefault(); pickFirst()"
               (keydown.escape)="open = false"
               placeholder="Ajouter depuis vos tarifs : vidange, plaquettes…" aria-label="Rechercher dans vos tarifs" />
      </div>
      @if (open) {
        <ul class="cp-results" role="listbox">
          @for (item of results; track item.id) {
            <li>
              <button type="button" (click)="pick(item)">
                <span class="cp-name">{{ item.name }}</span>
                <span class="cp-price">
                  @if (item.defaultPriceHt == null) { Sur devis } @else {
                    {{ item.defaultPriceHt | number:'1.2-2':'fr' }} € HT<small>{{ item.priceTtc | number:'1.2-2':'fr' }} € TTC</small>
                  }
                </span>
                <span class="cp-add">Ajouter</span>
              </button>
            </li>
          } @empty {
            <li class="cp-empty">Aucun article ne correspond. Utilisez « Ajouter » pour une ligne libre.</li>
          }
        </ul>
        @if (!query) {
          <button type="button" class="cp-close" (click)="open = false">Fermer la liste</button>
        }
      }
    </div>
  `,
  styles: [`
    .cp-wrap { margin-bottom: 16px; }
    .cp-search {
      display: flex; align-items: center; gap: 8px;
      padding: 0 12px; min-height: 44px;
      border: 1.5px solid var(--line); border-radius: 10px; background: var(--paper);
      svg { width: 16px; height: 16px; color: var(--ink-3); flex-shrink: 0; }
      input { flex: 1; min-width: 0; border: none; outline: none; background: transparent; font: inherit; font-size: 15px; color: var(--ink); padding: 10px 0; }
      &:focus-within { border-color: var(--primary); }
    }
    .cp-results {
      list-style: none; margin: 6px 0 0; padding: 4px;
      border: 1px solid var(--line); border-radius: 10px; background: var(--paper);
      max-height: 264px; overflow-y: auto;
      button {
        width: 100%; display: flex; align-items: center; gap: 10px;
        padding: 10px 8px; min-height: 44px; border: none; border-radius: 8px;
        background: transparent; font: inherit; text-align: left; cursor: pointer; color: var(--ink);
        &:hover, &:focus-visible { background: var(--paper-2); }
      }
    }
    .cp-name { flex: 1; min-width: 0; font-weight: 500; }
    .cp-price { color: var(--ink-3); font-size: 13px; white-space: nowrap; text-align: right; small { display: block; font-size: 12px; } }
    .cp-add { color: var(--primary-hover); font-weight: 600; font-size: 13px; }
    .cp-empty { padding: 10px 8px; color: var(--ink-3); font-size: 13px; }
    .cp-close { margin-top: 4px; border: none; background: none; color: var(--ink-3); font: inherit; font-size: 13px; text-decoration: underline; cursor: pointer; }
  `]
})
export class CatalogPickerComponent {
  @Input() items: WorkshopCatalogItem[] = [];
  @Output() picked = new EventEmitter<WorkshopCatalogItem>();

  query = '';
  open = false;

  get results(): WorkshopCatalogItem[] {
    const q = normalize(this.query);
    const active = this.items.filter(i => i.active !== false);
    const found = q ? active.filter(i => normalize(i.name + ' ' + (i.description || '')).includes(q)) : active;
    return found.slice(0, q ? 8 : 6);
  }

  pick(item: WorkshopCatalogItem): void {
    this.picked.emit(item);
    this.query = '';
  }

  pickFirst(): void {
    const first = this.results[0];
    if (this.query && first) this.pick(first);
  }
}

function normalize(value: string): string {
  return value.normalize('NFD').replace(/[̀-ͯ]/g, '').toLowerCase().trim();
}
