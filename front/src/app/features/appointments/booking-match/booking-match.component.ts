import { Component, EventEmitter, Input, OnInit, Output, inject } from '@angular/core';
import { RouterLink } from '@angular/router';
import { Observable } from 'rxjs';
import { Appointment, BookingMatch } from '../../../core/models/appointment.model';
import { AppointmentService } from '../../../core/services/appointment.service';
import { AuthService } from '../../../core/services/auth.service';
import { ToastService } from '../../../shared/components/toast/toast.service';
import { ConfirmDialogService } from '../../../shared/services/confirm-dialog.service';

/**
 * Rendez-vous pris en ligne par quelqu'un que l'atelier connaît peut-être déjà : même véhicule ou même
 * téléphone, mais une autre fiche (client importé sans e-mail, conjoint, véhicule racheté). Le gérant
 * tranche ; ne rien faire laisse les deux fiches et le rendez-vous comme ils sont.
 */
@Component({
  selector: 'app-booking-match',
  standalone: true,
  imports: [RouterLink],
  templateUrl: './booking-match.component.html',
  styleUrl: './booking-match.component.scss'
})
export class BookingMatchComponent implements OnInit {
  @Input({ required: true }) appointment!: Appointment;
  /** Les fiches ont changé : le rendez-vous est à recharger. */
  @Output() settled = new EventEmitter<void>();

  private appointmentService = inject(AppointmentService);
  private authService = inject(AuthService);
  private confirmService = inject(ConfirmDialogService);
  private toastService = inject(ToastService);

  readonly canDecide = this.authService.isGarageOwner();
  private readonly garageId = this.authService.getGarageId() ?? '';

  match: BookingMatch | null = null;
  saving = false;

  ngOnInit(): void {
    this.appointmentService.getBookingMatch(this.garageId, this.appointment.id).subscribe({
      next: match => this.match = match,
      error: () => {}
    });
  }

  async merge(match: BookingMatch): Promise<void> {
    const doubt = match.clientPhone ? `Un doute ? Appelez d'abord le ${match.clientPhone}, le numéro de cette fiche. ` : '';
    const confirmed = await this.confirmService.confirm({
      title: 'Réunir les deux fiches ?',
      message: `La personne qui a réservé verra, dans son espace client, les devis et les factures de la fiche de ${match.clientName}. ${doubt}Les fiches ne pourront plus être séparées.`,
      confirmLabel: 'Réunir les fiches'
    });
    if (confirmed) {
      this.settle(this.appointmentService.mergeBookingMatch(this.garageId, this.appointment.id, match.clientId),
        'Les deux fiches sont réunies.');
    }
  }

  async transferVehicle(match: BookingMatch): Promise<void> {
    const confirmed = await this.confirmService.confirm({
      title: 'Changer le véhicule de fiche ?',
      message: `Il passe sur la fiche de ${this.appointment.clientFullName}. Les devis, factures et réparations passés restent sur celle de ${match.clientName}.`,
      confirmLabel: 'Changer de fiche'
    });
    if (confirmed) {
      this.settle(this.appointmentService.transferMatchedVehicle(this.garageId, this.appointment.id, match.clientId),
        `Le véhicule est sur la fiche de ${this.appointment.clientFullName}.`);
    }
  }

  private settle(call: Observable<void>, done: string): void {
    this.saving = true;
    call.subscribe({
      next: () => {
        this.toastService.success(done);
        this.settled.emit();
      },
      error: err => {
        this.saving = false;
        this.toastService.error(err?.error?.message || 'La modification n\'a pas pu être enregistrée.');
      }
    });
  }
}
