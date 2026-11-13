import { Component, OnInit, OnDestroy, HostListener, inject } from '@angular/core';
import { CommonModule } from '@angular/common';
import { FormsModule } from '@angular/forms';
import { Router, RouterLink } from '@angular/router';
import { Subject, of } from 'rxjs';
import { debounceTime, distinctUntilChanged, switchMap, takeUntil } from 'rxjs/operators';
import { VehicleService } from '../../../core/services/vehicle.service';
import { AuthService } from '../../../core/services/auth.service';
import { Vehicle } from '../../../core/models/vehicle.model';
import { CardComponent, SpinnerComponent } from '../../../shared/components';
import { ToastService } from '../../../shared/components/toast/toast.service';
import { CarSideComponent } from '../../../shared/illustrations/car-side.component';
import { ConfirmDialogService } from '../../../shared/services/confirm-dialog.service';

export type FilterKey = 'all' | 'mot_overdue' | 'service_soon' | 'new_this_year';
export type SortKey   = 'name' | 'brand' | 'mot_date';

@Component({
  selector: 'app-vehicle-list',
  standalone: true,
  imports: [CommonModule, FormsModule, RouterLink, CardComponent, SpinnerComponent, CarSideComponent],
  templateUrl: './vehicle-list.component.html',
  styleUrl: './vehicle-list.component.scss'
})
export class VehicleListComponent implements OnInit, OnDestroy {
  private vehicleService = inject(VehicleService);
  private authService    = inject(AuthService);
  private toastService   = inject(ToastService);
  private confirmService = inject(ConfirmDialogService);
  private router         = inject(Router);
  private destroy$       = new Subject<void>();

  allVehicles:      Vehicle[] = [];
  archivedVehicles: Vehicle[] = [];
  showArchived    = false;
  loading         = true;
  loadingArchived = false;
  error           = '';
  searchQuery     = '';
  page            = 0;
  size            = 20;
  totalPages      = 0;
  totalElements   = 0;
  isSearchMode    = false;

  private searchSubject = new Subject<string>();

  selectedVehicle: Vehicle | null = null;
  isDesktop        = false;
  activeFilter: FilterKey = 'all';
  sortBy: SortKey         = 'name';
  showSortDropdown        = false;

  /** Atelier vélo : ni plaque, ni kilométrage, ni contrôle technique. */
  readonly isBikeWorkshop = this.authService.isBikeWorkshop();

  readonly filterKeys: FilterKey[] = this.isBikeWorkshop
    ? ['all', 'service_soon', 'new_this_year']
    : ['all', 'mot_overdue', 'service_soon', 'new_this_year'];
  readonly sortKeys:   SortKey[]   = this.isBikeWorkshop ? ['name', 'brand'] : ['name', 'brand', 'mot_date'];

  readonly filterLabels: Record<FilterKey, string> = {
    all:           'Tous',
    mot_overdue:   'CT dépassé',
    service_soon:  'Entretien proche',
    new_this_year: 'Cette année',
  };

  readonly sortLabels: Record<SortKey, string> = {
    name:     this.isBikeWorkshop ? 'N° de série' : 'Immatriculation',
    brand:    'Marque',
    mot_date: 'Prochain CT',
  };

  ngOnInit(): void {
    this.checkViewport();
    this.setupLiveSearch();
    this.loadVehicles();
  }

  ngOnDestroy(): void {
    this.destroy$.next();
    this.destroy$.complete();
  }

  @HostListener('window:resize')
  checkViewport(): void {
    this.isDesktop = window.innerWidth >= 1024;
  }

  get filteredAndSorted(): Vehicle[] {
    const now      = new Date();
    const in60Days = new Date(now.getTime() + 60 * 24 * 60 * 60 * 1000);
    const thisYear = now.getFullYear();
    let list       = [...this.allVehicles];

    switch (this.activeFilter) {
      case 'mot_overdue':   list = list.filter(v => v.nextMotDate     && new Date(v.nextMotDate)     < now);         break;
      case 'service_soon':  list = list.filter(v => v.nextServiceDate && new Date(v.nextServiceDate) <= in60Days);   break;
      case 'new_this_year': list = list.filter(v => v.year === thisYear);                                            break;
    }

    switch (this.sortBy) {
      case 'brand':    list.sort((a, b) => (a.brand || '').localeCompare(b.brand || ''));                                                                                         break;
      case 'mot_date': list.sort((a, b) => { if (!a.nextMotDate) return 1; if (!b.nextMotDate) return -1; return new Date(a.nextMotDate).getTime() - new Date(b.nextMotDate).getTime(); }); break;
      default:         list.sort((a, b) => this.identifierOf(a).localeCompare(this.identifierOf(b)));
    }
    return list;
  }

  setFilter(key: FilterKey): void { this.activeFilter = key; this.selectedVehicle = null; }
  setSort(key: SortKey):     void { this.sortBy = key; this.showSortDropdown = false; }

  selectVehicle(v: Vehicle): void {
    if (this.isDesktop) {
      this.selectedVehicle = this.selectedVehicle?.id === v.id ? null : v;
    } else {
      this.router.navigate(['/vehicles', v.id]);
    }
  }

  closeRail(): void { this.selectedVehicle = null; }

  getVehicleInitials(v: Vehicle): string {
    const b = (v.brand || '').trim();
    const m = (v.model || '').trim();
    if (b && m) return (b[0] + m[0]).toUpperCase();
    if (b) return b.substring(0, 2).toUpperCase();
    const p = this.identifierOf(v).replace(/[^A-Z0-9]/gi, '');
    return p.substring(0, 2).toUpperCase() || '??';
  }

  loadVehicles(): void {
    const garageId = this.authService.getGarageId();
    if (!garageId) { this.error = 'Aucun garage associé.'; this.loading = false; return; }
    this.loading = true;
    this.error = '';
    this.vehicleService.getVehicles(garageId, this.page, this.size).pipe(takeUntil(this.destroy$)).subscribe({
      next: data => {
        this.allVehicles   = data.content || [];
        this.totalPages    = data.totalPages || 0;
        this.totalElements = data.totalElements || 0;
        this.loading       = false;
      },
      error: () => { this.error = 'Impossible de charger la liste des véhicules.'; this.loading = false; }
    });
  }

  /**
   * La recherche part au serveur : elle porte sur tout le parc, pas sur la page affichée.
   * Immatriculation et VIN étant chiffrés au repos, c'est le back qui filtre après déchiffrement.
   */
  private setupLiveSearch(): void {
    this.searchSubject.pipe(
      debounceTime(300),
      distinctUntilChanged(),
      switchMap(query => {
        const garageId = this.authService.getGarageId();
        if (!garageId) return of(null);

        if (!query.trim()) {
          this.isSearchMode = false;
          this.page = 0;
          this.loadVehicles();
          return of(null);
        }

        this.loading = true;
        this.isSearchMode = true;
        return this.vehicleService.searchVehicles(garageId, query);
      }),
      takeUntil(this.destroy$)
    ).subscribe({
      next: data => {
        if (Array.isArray(data)) {
          this.allVehicles   = data;
          this.totalPages    = 1;
          this.totalElements = data.length;
          this.loading       = false;
        }
      },
      error: () => { this.error = 'Erreur lors de la recherche.'; this.loading = false; }
    });
  }

  onSearchInput(): void { this.selectedVehicle = null; this.searchSubject.next(this.searchQuery); }

  clearSearch(): void {
    this.searchQuery  = '';
    this.isSearchMode = false;
    this.selectedVehicle = null;
    this.page = 0;
    this.loadVehicles();
  }

  goToPage(p: number): void {
    if (p < 0 || p >= this.totalPages) return;
    this.page = p;
    this.selectedVehicle = null;
    this.loadVehicles();
  }

  getPageNumbers(): number[] {
    const pages: number[] = [];
    const maxVisible = 5;
    const start = Math.max(0, Math.min(this.page - Math.floor(maxVisible / 2), this.totalPages - maxVisible));
    const end   = Math.min(this.totalPages, Math.max(start, 0) + maxVisible);

    for (let i = Math.max(start, 0); i < end; i++) pages.push(i);
    return pages;
  }

  /** La plaque d'une auto, le numéro de série d'un vélo. */
  identifierOf(v: Vehicle): string {
    return (v.vehicleType === 'CYCLE' ? v.serialNumber : v.registrationNumber) || '';
  }

  getVehicleIcon(vehicleType?: string): string {
    const icons: Record<string, string> = { AUTO: '🚗', MOTO: '🏍️', TRUCK: '🚚', VAN: '🚐', CYCLE: '🚲' };
    return icons[vehicleType || 'AUTO'] || '🚗';
  }

  async archiveVehicle(vehicle: Vehicle): Promise<void> {
    const label = `${this.identifierOf(vehicle)} (${vehicle.brand || ''} ${vehicle.model || ''})`.trim();
    const noun = vehicle.vehicleType === 'CYCLE' ? 'le vélo' : 'le véhicule';
    if (!await this.confirmService.confirm(`Archiver ${noun} "${label}" ?`)) return;
    const garageId = this.authService.getGarageId();
    if (!garageId) return;
    this.vehicleService.archiveVehicle(garageId, vehicle.id).subscribe({
      next: () => {
        this.toastService.success('Véhicule archivé');
        if (this.selectedVehicle?.id === vehicle.id) this.selectedVehicle = null;
        this.loadVehicles();
      },
      error: () => this.toastService.error('Impossible d\'archiver ce véhicule.')
    });
  }

  toggleArchived(): void {
    this.showArchived = !this.showArchived;
    if (this.showArchived) this.loadArchivedVehicles();
  }

  loadArchivedVehicles(): void {
    const garageId = this.authService.getGarageId();
    if (!garageId) return;
    this.loadingArchived = true;
    this.vehicleService.getArchivedVehicles(garageId).subscribe({
      next: data => { this.archivedVehicles = data || []; this.loadingArchived = false; },
      error: ()  => { this.loadingArchived = false; }
    });
  }

  restoreVehicle(vehicle: Vehicle): void {
    const garageId = this.authService.getGarageId();
    if (!garageId) return;
    this.vehicleService.restoreVehicle(garageId, vehicle.id).subscribe({
      next: () => { this.toastService.success('Véhicule restauré'); this.loadArchivedVehicles(); this.loadVehicles(); },
      error: () => this.toastService.error('Impossible de restaurer ce véhicule.')
    });
  }

  formatDate(dateStr: string): string {
    if (!dateStr) return '—';
    return new Date(dateStr).toLocaleDateString('fr-FR', { day: '2-digit', month: '2-digit', year: 'numeric' });
  }

  isMotOverdue(dateStr: string): boolean   { return !!dateStr && new Date(dateStr) < new Date(); }
  isServiceSoon(dateStr: string): boolean  {
    if (!dateStr) return false;
    return new Date(dateStr) <= new Date(Date.now() + 60 * 24 * 60 * 60 * 1000);
  }

  formatMileage(mileage: number | null): string {
    if (!mileage) return '—';
    return mileage.toLocaleString('fr-FR') + ' km';
  }
}
