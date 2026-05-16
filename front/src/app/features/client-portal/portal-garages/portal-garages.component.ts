import { Component, OnInit, inject } from '@angular/core';
import { CommonModule } from '@angular/common';
import { FormsModule } from '@angular/forms';
import { Router } from '@angular/router';
import { ClientPortalService } from '../../../core/services/client-portal.service';
import { VehicleLabelService, GarageType } from '../../../core/services/vehicle-label.service';
import { SpinnerComponent } from '../../../shared/components/spinner/spinner.component';

@Component({
  selector: 'app-portal-garages',
  standalone: true,
  imports: [CommonModule, FormsModule, SpinnerComponent],
  templateUrl: './portal-garages.component.html',
  styleUrl: './portal-garages.component.scss'
})
export class PortalGaragesComponent implements OnInit {
  private portalService = inject(ClientPortalService);
  private router = inject(Router);
  labelService = inject(VehicleLabelService);

  profile: any = null;
  myGarages: any[] = [];
  searchResults: any[] = [];
  loading = true;
  searching = false;
  showSearch = false;

  searchQuery = '';
  searchCity = '';
  searchType = '';

  ngOnInit(): void {
    this.loadProfile();
  }

  loadProfile(): void {
    this.loading = true;
    this.portalService.getProfile().subscribe({
      next: (data) => {
        this.profile = data;
        this.myGarages = data.garages || [];
        this.loading = false;
      },
      error: () => {
        this.loading = false;
      }
    });
  }

  toggleSearch(): void {
    this.showSearch = !this.showSearch;
    if (!this.showSearch) {
      this.clearSearch();
    }
  }

  searchGarages(): void {
    if (!this.searchQuery && !this.searchCity && !this.searchType) {
      this.searchResults = [];
      return;
    }

    this.searching = true;
    this.portalService.searchGarages(
      this.searchQuery || undefined,
      this.searchCity || undefined,
      this.searchType || undefined
    ).subscribe({
      next: (results) => {
        // Filter out garages already associated
        const myGarageIds = this.myGarages.map(g => g.id);
        this.searchResults = results.filter(g => !myGarageIds.includes(g.id));
        this.searching = false;
      },
      error: () => {
        this.searching = false;
      }
    });
  }

  clearSearch(): void {
    this.searchQuery = '';
    this.searchCity = '';
    this.searchType = '';
    this.searchResults = [];
  }

  viewGarage(slug: string): void {
    window.open(`/garage/${slug}`, '_blank');
  }

  bookAppointment(slug: string): void {
    window.open(`/garage/${slug}/book`, '_blank');
  }

  getGarageTypeLabel(type: string): string {
    return this.labelService.getGarageTypeLabel(type as GarageType);
  }

  getGarageTypeIcon(type: string): string {
    return this.labelService.getGarageIcon(type as GarageType);
  }
}
