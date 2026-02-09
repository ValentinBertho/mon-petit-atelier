import { Component, OnInit, inject } from '@angular/core';
import { CommonModule } from '@angular/common';
import { FormsModule } from '@angular/forms';
import { RouterLink } from '@angular/router';
import { ClientService } from '../../../core/services/client.service';
import { AuthService } from '../../../core/services/auth.service';
import { Client } from '../../../core/models/client.model';

@Component({
  selector: 'app-client-list',
  standalone: true,
  imports: [CommonModule, FormsModule, RouterLink],
  templateUrl: './client-list.component.html',
  styleUrl: './client-list.component.scss'
})
export class ClientListComponent implements OnInit {
  private clientService = inject(ClientService);
  private authService = inject(AuthService);

  clients: Client[] = [];
  loading = true;
  searchQuery = '';
  page = 0;
  size = 20;
  totalPages = 0;
  totalElements = 0;

  ngOnInit(): void {
    this.loadClients();
  }

  loadClients(): void {
    const garageId = this.authService.getGarageId();
    if (!garageId) return;

    this.loading = true;
    this.clientService.getClients(garageId, this.page, this.size).subscribe({
      next: (data) => {
        this.clients = data.content || [];
        this.totalPages = data.totalPages || 0;
        this.totalElements = data.totalElements || 0;
        this.loading = false;
      },
      error: () => {
        this.loading = false;
      }
    });
  }

  search(): void {
    const garageId = this.authService.getGarageId();
    if (!garageId) return;

    if (!this.searchQuery.trim()) {
      this.page = 0;
      this.loadClients();
      return;
    }

    this.loading = true;
    this.clientService.searchClients(garageId, this.searchQuery).subscribe({
      next: (data) => {
        this.clients = data;
        this.totalPages = 1;
        this.loading = false;
      },
      error: () => {
        this.loading = false;
      }
    });
  }

  goToPage(p: number): void {
    this.page = p;
    this.loadClients();
  }

  deleteClient(id: string): void {
    if (!confirm('Supprimer ce client ?')) return;
    const garageId = this.authService.getGarageId();
    if (!garageId) return;

    this.clientService.deleteClient(garageId, id).subscribe({
      next: () => this.loadClients()
    });
  }
}
