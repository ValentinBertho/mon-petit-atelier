import { Component, inject } from '@angular/core';
import { FormsModule } from '@angular/forms';
import { Router } from '@angular/router';
import { FacadeGarage } from '../../core/facade/facade.mjs';
import { FacadeComponent } from '../../shared/components/facade/facade.component';

const NAMES: Record<string, string> = { AUTO: 'Garage du Centre', MOTO: 'Moto du Centre', CYCLE: 'Cycles du Centre' };

/** « Voyez votre garage en ligne » : la façade que l'application proposera au garage une fois inscrit. */
@Component({
  selector: 'app-your-garage',
  standalone: true,
  imports: [FormsModule, FacadeComponent],
  template: `
    <form class="yg-form" (ngSubmit)="keep()">
      <div class="yg-field yg-field--name">
        <label for="yg-name">Nom de votre garage</label>
        <input id="yg-name" name="name" class="form-control" maxlength="60" autocomplete="organization"
               [placeholder]="example" [(ngModel)]="name" (ngModelChange)="redrawSoon()" />
      </div>
      <div class="yg-field">
        <label for="yg-zip">Code postal</label>
        <input id="yg-zip" name="zip" class="form-control" maxlength="5" inputmode="numeric" autocomplete="postal-code"
               placeholder="44000" [(ngModel)]="zipCode" (ngModelChange)="redrawSoon()" />
      </div>
      <div class="yg-field">
        <span class="yg-label" id="yg-type">Activité</span>
        <div class="yg-types" role="group" aria-labelledby="yg-type">
          @for (type of types; track type.value) {
            <button type="button" [attr.aria-pressed]="garageType === type.value" (click)="choose(type.value)">{{ type.label }}</button>
          }
        </div>
      </div>
      <button class="btn btn-primary btn-lg">Garder cette page</button>
    </form>
    <app-facade [garage]="garage" [slot]="['Prochaine place', 'demain', '8 h 30']" [daytime]="true" [animate]="true" />
  `,
  styleUrl: './your-garage.component.scss'
})
export class YourGarageComponent {
  private router = inject(Router);

  readonly types = [{ value: 'AUTO', label: 'Auto' }, { value: 'MOTO', label: 'Moto' }, { value: 'CYCLE', label: 'Vélo' }];
  name = '';
  zipCode = '';
  garageType = 'AUTO';
  garage: FacadeGarage = this.typed();
  private timer?: ReturnType<typeof setTimeout>;

  get example(): string { return NAMES[this.garageType]; }

  private typed(): FacadeGarage {
    return {
      name: this.name.trim() || this.example, zipCode: this.zipCode.trim(),
      addressLine1: '12 rue de la Gare', garageType: this.garageType
    };
  }

  /** Une façade par mot tapé, pas une par lettre. */
  redrawSoon(): void {
    clearTimeout(this.timer);
    this.timer = setTimeout(() => (this.garage = this.typed()), 250);
  }

  choose(type: string): void {
    this.garageType = type;
    this.garage = this.typed();
  }

  keep(): void {
    this.router.navigate(['/inscription'], { queryParams: { nom: this.name.trim() || null, type: this.garageType } });
  }
}
