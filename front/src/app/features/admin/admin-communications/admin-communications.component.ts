import { Component, OnInit, inject } from '@angular/core';
import { CommonModule } from '@angular/common';
import { FormsModule } from '@angular/forms';
import { HttpClient } from '@angular/common/http';
import { RouterLink } from '@angular/router';
import { SpinnerComponent } from '../../../shared/components/spinner/spinner.component';
import { environment } from '../../../../environments/environment';

@Component({
  selector: 'app-admin-communications',
  standalone: true,
  imports: [CommonModule, FormsModule, RouterLink, SpinnerComponent],
  templateUrl: './admin-communications.component.html',
  styleUrl: './admin-communications.component.scss'
})
export class AdminCommunicationsComponent implements OnInit {
  private http = inject(HttpClient);

  activeTab: 'email' | 'sms' = 'email';

  emailLog: any[] = [];
  emailStats: any[] = [];
  loadingLog = true;
  loadingStats = true;

  // Filters
  filterGarage = '';
  filterStatus = '';

  ngOnInit(): void {
    this.loadEmailLog();
    this.loadEmailStats();
  }

  loadEmailLog(): void {
    this.loadingLog = true;
    this.http.get<any[]>(`${environment.apiUrl}/admin/email-log`).subscribe({
      next: (data) => { this.emailLog = data; this.loadingLog = false; },
      error: () => { this.loadingLog = false; }
    });
  }

  loadEmailStats(): void {
    this.loadingStats = true;
    this.http.get<any[]>(`${environment.apiUrl}/admin/email-stats`).subscribe({
      next: (data) => { this.emailStats = data; this.loadingStats = false; },
      error: () => { this.loadingStats = false; }
    });
  }

  get filteredLog(): any[] {
    return this.emailLog.filter(e =>
      (!this.filterGarage || e.garageName?.toLowerCase().includes(this.filterGarage.toLowerCase()) ||
                             e.recipient?.toLowerCase().includes(this.filterGarage.toLowerCase())) &&
      (!this.filterStatus || e.status === this.filterStatus)
    );
  }

  get totalEmailsThisMonth(): number {
    const now = new Date();
    const key = `${now.getFullYear()}-${String(now.getMonth() + 1).padStart(2, '0')}`;
    return this.emailStats.reduce((sum, g) => sum + (g.perMonth?.[key] || 0), 0);
  }

  get totalEmailsSent(): number {
    return this.emailStats.reduce((sum, g) => sum + (g.sent || 0), 0);
  }

  get garageMonths(): string[] {
    const months = new Set<string>();
    this.emailStats.forEach(g => Object.keys(g.perMonth || {}).forEach(m => months.add(m)));
    return Array.from(months).sort().reverse().slice(0, 6);
  }

  getStatusClass(status: string): string {
    const map: Record<string, string> = { SENT: 'badge-COMPLETED', FAILED: 'badge-CANCELLED', PENDING: 'badge-PENDING' };
    return 'badge ' + (map[status] || 'badge-secondary');
  }

  getStatusLabel(status: string): string {
    const map: Record<string, string> = { SENT: 'Envoyé', FAILED: 'Échec', PENDING: 'En attente' };
    return map[status] || status;
  }

  formatDate(d: string): string {
    if (!d) return '—';
    return new Date(d).toLocaleString('fr-FR', { day: '2-digit', month: '2-digit', year: '2-digit', hour: '2-digit', minute: '2-digit' });
  }
}
