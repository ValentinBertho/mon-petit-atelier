import { Component, OnInit, OnDestroy, HostListener, inject } from '@angular/core';
import { CommonModule } from '@angular/common';
import { FormsModule } from '@angular/forms';
import { Router, RouterLink } from '@angular/router';
import { Subject } from 'rxjs';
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

  selectedVehicle: Vehicle | null = null;
  isDesktop        = false;
  activeFilter: FilterKey = 'all';
  sortBy: SortKey         = 'name';
  showSortDropdown        = false;

  readonly filterKeys: FilterKey[] = ['all', 'mot_overdue', 'service_soon', 'new_this_year'];
  readonly sortKeys:   SortKey[]   = ['name', 'brand', 'mot_date'];

  readonly filterLabels: Record<FilterKey, string> = {
    all:           'Tous',
    mot_overdue:   'CT dépassé',
    service_soon:  'Entretien proche',
    new_this_year: 'Cette année',
  };

  readonly sortLabels: Record<SortKey, string> = {
    name:     'Immatriculation',
    brand:    'Marque',
    mot_date: 'Prochain CT',
  };

  ngOnInit(): void {
    this.checkViewport();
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

    if (this.searchQuery.trim()) {
      const q = this.searchQuery.toLowerCase().trim();
      list = list.filter(v =>
        v.registrationNumber?.toLowerCase().includes(q) ||
        v.brand?.toLowerCase().includes(q) ||
        v.model?.toLowerCase().includes(q) ||
        v.clientFullName?.toLowerCase().includes(q) ||
        v.vin?.toLowerCase().includes(q)
      );
    }

    switch (this.activeFilter) {
      case 'mot_overdue':   list = list.filter(v => v.nextMotDate     && new Date(v.nextMotDate)     < now);         break;
      case 'service_soon':  list = list.filter(v => v.nextServiceDate && new Date(v.nextServiceDate) <= in60Days);   break;
      case 'new_this_year': list = list.filter(v => v.year === thisYear);                                            break;
    }

    switch (this.sortBy) {
      case 'brand':    list.sort((a, b) => (a.brand || '').localeCompare(b.brand || ''));                                                                                         break;
      case 'mot_date': list.sort((a, b) => { if (!a.nextMotDate) return 1; if (!b.nextMotDate) return -1; return new Date(a.nextMotDate).getTime() - new Date(b.nextMotDate).getTime(); }); break;
      default:         list.sort((a, b) => (a.registrationNumber || '').localeCompare(b.registrationNumber || ''));
    }
    return list;
  }

  getFilterCount(key: FilterKey): number {
    const now      = new Date();
    const in60Days = new Date(now.getTime() + 60 * 24 * 60 * 60 * 1000);
    const thisYear = now.getFullYear();
    switch (key) {
      case 'mot_overdue':   return this.allVehicles.filter(v => v.nextMotDate     && new Date(v.nextMotDate)     < now).length;
      case 'service_soon':  return this.allVehicles.filter(v => v.nextServiceDate && new Date(v.nextServiceDate) <= in60Days).length;
      case 'new_this_year': return this.allVehicles.filter(v => v.year === thisYear).length;
      default:              return this.allVehicles.length;
    }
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
    const p = (v.registrationNumber || '').replace(/[^A-Z0-9]/gi, '');
    return p.substring(0, 2).toUpperCase() || '??';
  }

  loadVehicles(): void {
    const garageId = this.authService.getGarageId();
    if (!garageId) { this.error = 'Aucun garage associé.'; this.loading = false; return; }
    this.loading = true;
    this.error = '';
    this.vehicleService.getVehicles(garageId).subscribe({
      next: data  => { this.allVehicles = data || []; this.loading = false; },
      error: ()   => { this.error = 'Impossible de charger la liste des véhicules.'; this.loading = false; }
    });
  }

  onSearchInput(): void { this.selectedVehicle = null; }
  clearSearch():   void { this.searchQuery = ''; this.selectedVehicle = null; }

  getVehicleIcon(vehicleType?: string): string {
    const icons: Record<string, string> = { AUTO: '🚗', MOTO: '🏍️', TRUCK: '🚚', VAN: '🚐' };
    return icons[vehicleType || 'AUTO'] || '🚗';
  }

  async archiveVehicle(vehicle: Vehicle): Promise<void> {
    const label = `${vehicle.registrationNumber} (${vehicle.brand || ''} ${vehicle.model || ''})`.trim();
    if (!await this.confirmService.confirm(`Archiver le véhicule "${label}" ?`)) return;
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
