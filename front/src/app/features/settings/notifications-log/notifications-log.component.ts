import { Component, OnInit, inject } from '@angular/core';
import { CommonModule } from '@angular/common';
import { HttpClient } from '@angular/common/http';
import { AuthService } from '../../../core/services/auth.service';
import { SpinnerComponent } from '../../../shared/components/spinner/spinner.component';
import { environment } from '../../../../environments/environment';

export interface EmailQueueEntry {
  id: string;
  recipientEmail: string;
  subject: string;
  status: 'PENDING' | 'SENT' | 'FAILED';
  attempts: number;
  lastError?: string;
  sentAt?: string;
  createdAt: string;
}

@Component({
  selector: 'app-notifications-log',
  standalone: true,
  imports: [CommonModule, SpinnerComponent],
  templateUrl: './notifications-log.component.html',
  styleUrl: './notifications-log.component.scss'
})
export class NotificationsLogComponent implements OnInit {
  private http = inject(HttpClient);
  private authService = inject(AuthService);

  entries: EmailQueueEntry[] = [];
  loading = true;

  ngOnInit(): void {
    const garageId = this.authService.getGarageId();
    if (!garageId) return;

    this.http.get<EmailQueueEntry[]>(`${environment.apiUrl}/garages/${garageId}/notification-log`)
      .subscribe({
        next: (data) => {
          this.entries = data;
          this.loading = false;
        },
        error: () => { this.loading = false; }
      });
  }

  getStatusLabel(status: string): string {
    const labels: Record<string, string> = {
      PENDING: 'En attente',
      SENT: 'Envoyé',
      FAILED: 'Échec'
    };
    return labels[status] || status;
  }

  getStatusClass(status: string): string {
    return 'badge badge-' + status;
  }
}
