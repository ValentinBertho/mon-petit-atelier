import { Component, OnInit, inject } from '@angular/core';
import { CommonModule } from '@angular/common';
import { RouterLink } from '@angular/router';
import { AppointmentService } from '../../../core/services/appointment.service';
import { QuoteService } from '../../../core/services/quote.service';
import { AuthService } from '../../../core/services/auth.service';
import { Appointment } from '../../../core/models/appointment.model';
import { Quote } from '../../../core/models/quote.model';
import { SpinnerComponent } from '../../../shared/components/spinner/spinner.component';
import { BadgeComponent } from '../../../shared/components/badge/badge.component';

@Component({
  selector: 'app-pending-requests',
  standalone: true,
  imports: [CommonModule, RouterLink, SpinnerComponent, BadgeComponent],
  templateUrl: './pending-requests.component.html',
  styleUrl: './pending-requests.component.scss'
})
export class PendingRequestsComponent implements OnInit {
  private appointmentService = inject(AppointmentService);
  private quoteService = inject(QuoteService);
  private authService = inject(AuthService);

  loading = true;
  pendingAppointments: Appointment[] = [];
  clientQuoteRequests: Quote[] = [];

  ngOnInit(): void {
    const garageId = this.authService.getGarageId();
    if (!garageId) {
      this.loading = false;
      return;
    }

    this.appointmentService.getAppointments(garageId, '').subscribe({
      next: (appointments) => {
        this.pendingAppointments = (appointments || []).filter(a => a.status === 'PENDING');
      }
    });

    this.quoteService.getQuotes(garageId, 0, 100).subscribe({
      next: (result) => {
        const quotes: Quote[] = result.content || [];
        this.clientQuoteRequests = quotes.filter(q => q.status === 'DRAFT' && q.requestedByClient);
        this.loading = false;
      },
      error: () => {
        this.loading = false;
      }
    });
  }
}
