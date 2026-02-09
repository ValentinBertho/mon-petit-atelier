import { Component, OnInit, inject } from '@angular/core';
import { CommonModule } from '@angular/common';
import { FormsModule } from '@angular/forms';
import { ClientPortalService } from '../../../core/services/client-portal.service';

@Component({
  selector: 'app-portal-profile',
  standalone: true,
  imports: [CommonModule, FormsModule],
  templateUrl: './portal-profile.component.html',
  styleUrl: './portal-profile.component.scss'
})
export class PortalProfileComponent implements OnInit {
  private portalService = inject(ClientPortalService);
  profile: any = null;
  loading = true;
  editing = false;
  saving = false;

  editData = { phone: '', addressLine1: '', zipCode: '', city: '' };

  ngOnInit(): void {
    this.portalService.getProfile().subscribe({
      next: (p) => {
        this.profile = p;
        this.editData = {
          phone: p.phone || '',
          addressLine1: p.addressLine1 || '',
          zipCode: p.zipCode || '',
          city: p.city || ''
        };
        this.loading = false;
      },
      error: () => { this.loading = false; }
    });
  }

  startEdit(): void { this.editing = true; }
  cancelEdit(): void { this.editing = false; }

  saveProfile(): void {
    this.saving = true;
    this.portalService.updateProfile(this.editData).subscribe({
      next: (p) => {
        this.profile = p;
        this.editing = false;
        this.saving = false;
      },
      error: () => { this.saving = false; }
    });
  }
}
