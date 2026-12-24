import { DecimalPipe, registerLocaleData } from '@angular/common';
import localeFr from '@angular/common/locales/fr';
import { Component, OnInit, inject } from '@angular/core';
import { FormsModule } from '@angular/forms';
import { ActivatedRoute, RouterLink } from '@angular/router';
import { QRCodeComponent } from 'angularx-qrcode';
import { forkJoin } from 'rxjs';
import { defaultFacade, inkOn } from '../../../core/facade/facade.mjs';
import { Garage, WorkshopCatalogItem } from '../../../core/models/garage.model';
import { AuthService } from '../../../core/services/auth.service';
import { GarageService } from '../../../core/services/garage.service';
import { FacadeComponent } from '../../../shared/components/facade/facade.component';

registerLocaleData(localeFr);

/** Affiche du comptoir et panneau de prix, sur une feuille A4 : l'impression est celle du navigateur. */
@Component({
  selector: 'app-page-print',
  standalone: true,
  imports: [DecimalPipe, FormsModule, RouterLink, QRCodeComponent, FacadeComponent],
  templateUrl: './page-print.component.html',
  styleUrl: './page-print.component.scss'
})
export class PagePrintComponent implements OnInit {
  private garageService = inject(GarageService);
  private garageId = inject(AuthService).getGarageId()!;
  readonly prices = inject(ActivatedRoute).snapshot.paramMap.get('what') === 'prix';

  garage: Garage | null = null;
  failed = false;
  /** Prix d'une heure de main-d'œuvre. */
  hourly: WorkshopCatalogItem[] = [];
  /** Prestations au forfait. */
  services: WorkshopCatalogItem[] = [];
  /** Façon de compter le temps, à indiquer à côté du taux horaire (arrêté du 27 mars 1987). */
  timeBasis: 'spent' | 'scale' = 'spent';

  ngOnInit(): void {
    this.load();
  }

  load(): void {
    this.failed = false;
    forkJoin({
      garage: this.garageService.getGarage(this.garageId),
      items: this.garageService.getCatalogItems(this.garageId)
    }).subscribe({
      next: ({ garage, items }) => {
        const priced = items.filter(item => item.active && item.priceTtc);
        this.hourly = priced.filter(item => item.lineType === 'LABOR');
        this.services = priced.filter(item => item.lineType === 'OTHER');
        this.garage = garage;
      },
      error: () => (this.failed = true)
    });
  }

  get accent(): string { return (this.garage!.facade ?? defaultFacade(this.garage!)).accent; }
  get onAccent(): string { return inkOn(this.accent); }
  get publicUrl(): string { return `${window.location.origin}/garage/${this.garage!.slug}`; }

  print(): void {
    window.print();
  }
}
