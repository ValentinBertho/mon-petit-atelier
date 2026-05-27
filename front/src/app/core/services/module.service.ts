import { Injectable, inject } from '@angular/core';
import { BehaviorSubject, Observable } from 'rxjs';
import { AuthService } from './auth.service';
import { GarageService } from './garage.service';

export type GarageModule = 'BOOKING' | 'COMMERCIAL';

@Injectable({ providedIn: 'root' })
export class ModuleService {
  private authService = inject(AuthService);
  private garageService = inject(GarageService);

  private modulesSubject = new BehaviorSubject<string[]>([]);
  modules$ = this.modulesSubject.asObservable();

  constructor() {
    this.authService.currentUser$.subscribe(user => {
      if (user?.activeModules) {
        this.modulesSubject.next(user.activeModules);
      } else if (user?.garageId) {
        this.refreshModules();
      } else {
        this.modulesSubject.next([]);
      }
    });
  }

  get modules(): string[] {
    return this.modulesSubject.value;
  }

  hasModule(module: GarageModule): boolean {
    return this.modulesSubject.value.includes(module);
  }

  get hasBooking(): boolean {
    return this.hasModule('BOOKING');
  }

  get hasCommercial(): boolean {
    return this.hasModule('COMMERCIAL');
  }

  refreshModules(): void {
    const garageId = this.authService.getGarageId();
    if (!garageId) return;
    this.garageService.getGarage(garageId).subscribe({
      next: (garage) => {
        this.modulesSubject.next(garage.activeModules || []);
      },
      error: () => {}
    });
  }
}
