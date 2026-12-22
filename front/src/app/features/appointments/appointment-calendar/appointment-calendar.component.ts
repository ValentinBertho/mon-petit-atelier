import { Component, inject, OnInit, OnDestroy, HostListener } from '@angular/core';
import { CommonModule } from '@angular/common';
import { FormsModule } from '@angular/forms';
import { Router, RouterLink } from '@angular/router';
import { AppointmentService } from '../../../core/services/appointment.service';
import { RepairOrderService } from '../../../core/services/repair-order.service';
import { AuthService } from '../../../core/services/auth.service';
import { Appointment, isAppointmentToBill } from '../../../core/models/appointment.model';
import { ModuleService } from '../../../core/services/module.service';
import { BadgeComponent, SpinnerComponent } from '../../../shared/components';
import { ToastService } from '../../../shared/components/toast/toast.service';
import { MechanicService } from '../../../core/services/mechanic.service';
import { ConfirmDialogService } from '../../../shared/services/confirm-dialog.service';
import { avatarTone } from '../../../shared/utils/avatar-tone';
import { computeLanes, Lane } from './appointment-lanes';
import { Subject } from 'rxjs';
import { takeUntil } from 'rxjs/operators';

@Component({
  selector: 'app-appointment-calendar',
  standalone: true,
  imports: [CommonModule, FormsModule, RouterLink, BadgeComponent, SpinnerComponent],
  templateUrl: './appointment-calendar.component.html',
  styleUrl: './appointment-calendar.component.scss'
})
export class AppointmentCalendarComponent implements OnInit, OnDestroy {
  private appointmentService = inject(AppointmentService);
  private repairOrderService = inject(RepairOrderService);
  private authService = inject(AuthService);
  private toastService = inject(ToastService);
  private mechanicService = inject(MechanicService);
  private confirmService = inject(ConfirmDialogService);
  private router = inject(Router);
  private moduleService = inject(ModuleService);

  private readonly destroy$ = new Subject<void>();

  currentWeekStart = this.getMonday(new Date());
  appointments: Appointment[] = [];
  loading = true;
  selectedAppointment: Appointment | null = null;
  weekDays: Date[] = [];
  mechanics: any[] = [];
  selectedMechanicId = "";
  selectedNewStartTime = "";

  isDesktopSlideOver = false;
  canDragDrop = false;

  draggingAppointment: Appointment | null = null;
  dragOverDayKey: string | null = null;

  // Active repair orders
  activeRepairOrders: any[] = [];
  showActiveORs = false;

  // Month strip
  monthDays: Date[] = [];

  // Timeline view state
  selectedDay: Date = new Date();
  viewMode: 'jour' | 'sem' | 'liste' = 'liste';

  readonly HOUR_HEIGHT = 60;
  readonly HOURS: number[] = Array.from({ length: 11 }, (_, i) => 8 + i);

  @HostListener('window:resize')
  onResize(): void {
    this.isDesktopSlideOver = window.innerWidth >= 1200;
    this.canDragDrop = window.innerWidth >= 768;
  }

  @HostListener('document:keydown.escape')
  onEscape(): void {
    if (this.selectedAppointment) this.closeSlideover();
  }

  ngOnInit(): void {
    this.isDesktopSlideOver = window.innerWidth >= 1200;
    this.canDragDrop = window.innerWidth >= 768;
    this.buildWeekDays();
    this.buildMonthDays();
    this.loadAppointments();
    this.loadMechanics();
    this.loadActiveRepairOrders();
  }

  ngOnDestroy(): void {
    this.destroy$.next();
    this.destroy$.complete();
  }

  private getMonday(d: Date): Date {
    const date = new Date(d);
    const day = date.getDay();
    const diff = date.getDate() - day + (day === 0 ? -6 : 1);
    date.setDate(diff);
    date.setHours(0, 0, 0, 0);
    return date;
  }

  buildWeekDays(): void {
    this.weekDays = [];
    for (let i = 0; i < 7; i++) {
      const d = new Date(this.currentWeekStart);
      d.setDate(d.getDate() + i);
      this.weekDays.push(d);
    }
  }

  loadMechanics(): void {
    const garageId = this.authService.getGarageId();
    if (!garageId) return;
    this.mechanicService.getMechanics(garageId).pipe(takeUntil(this.destroy$)).subscribe({
      next: (data) => this.mechanics = data || [],
      error: () => this.mechanics = []
    });
  }

  loadAppointments(): void {
    const garageId = this.authService.getGarageId();
    if (!garageId) return;
    this.loading = true;
    const weekStart = this.formatDate(this.currentWeekStart);
    this.appointmentService.getWeekAppointments(garageId, weekStart).pipe(takeUntil(this.destroy$)).subscribe({
      next: (data) => {
        this.appointments = data;
        this.loading = false;
      },
      error: () => { this.loading = false; }
    });
  }

  buildMonthDays(): void {
    const year = this.currentWeekStart.getFullYear();
    const month = this.currentWeekStart.getMonth();
    const firstDay = new Date(year, month, 1);
    const lastDay = new Date(year, month + 1, 0);
    this.monthDays = [];
    for (let d = new Date(firstDay); d <= lastDay; d.setDate(d.getDate() + 1)) {
      this.monthDays.push(new Date(d));
    }
  }

  prevWeek(): void {
    this.currentWeekStart = new Date(this.currentWeekStart.getTime() - 7 * 86400000);
    this.buildWeekDays();
    this.buildMonthDays();
    this.selectedDay = this.weekDays[0];
    this.loadAppointments();
    this.loadMechanics();
  }

  nextWeek(): void {
    this.currentWeekStart = new Date(this.currentWeekStart.getTime() + 7 * 86400000);
    this.buildWeekDays();
    this.buildMonthDays();
    this.selectedDay = this.weekDays[0];
    this.loadAppointments();
    this.loadMechanics();
  }

  goToToday(): void {
    this.currentWeekStart = this.getMonday(new Date());
    this.buildWeekDays();
    this.buildMonthDays();
    this.selectedDay = new Date();
    this.loadAppointments();
    this.loadMechanics();
  }

  jumpToWeekOf(day: Date): void {
    this.currentWeekStart = this.getMonday(day);
    this.buildWeekDays();
    this.buildMonthDays();
    this.loadAppointments();
    this.loadMechanics();
  }

  loadActiveRepairOrders(): void {
    const garageId = this.authService.getGarageId();
    if (!garageId) return;
    this.repairOrderService.getRepairOrders(garageId, 0, 30).pipe(takeUntil(this.destroy$)).subscribe({
      next: (data) => {
        const items = data?.content || (Array.isArray(data) ? data : []);
        this.activeRepairOrders = items.filter((ro: any) =>
          ro.status === 'DRAFT' || ro.status === 'OPEN' || ro.status === 'IN_PROGRESS' || ro.status === 'WAITING_PARTS'
        );
        if (this.activeRepairOrders.length > 0) this.showActiveORs = true;
      },
      error: () => {}
    });
  }

  isInCurrentWeek(day: Date): boolean {
    const weekEnd = new Date(this.currentWeekStart.getTime() + 7 * 86400000 - 1);
    return day >= this.currentWeekStart && day <= weekEnd;
  }

  getORStatusLabel(status: string): string {
    const labels: Record<string, string> = {
      OPEN: 'Ouvert', IN_PROGRESS: 'En cours', WAITING_PARTS: 'Attente pièces',
      COMPLETED: 'Terminé', CANCELLED: 'Annulé', INVOICED: 'Facturé'
    };
    return labels[status] || status;
  }

  formatMonthYear(): string {
    return this.currentWeekStart.toLocaleDateString('fr-FR', { month: 'long', year: 'numeric' });
  }

  private laneCache = new Map<string, Map<string, Lane>>();
  private laneCacheSource: Appointment[] | null = null;

  /** Horizontal position of an appointment among those it overlaps on the same day. */
  laneStyle(appt: Appointment, day: Date): { left: string; width: string; right: string } {
    if (this.laneCacheSource !== this.appointments) {
      this.laneCache.clear();
      this.laneCacheSource = this.appointments;
    }
    const key = this.formatDate(day);
    let lanes = this.laneCache.get(key);
    if (!lanes) {
      lanes = computeLanes(this.getAppointmentsForDay(day));
      this.laneCache.set(key, lanes);
    }
    const { lane, lanes: count } = lanes.get(appt.id) ?? { lane: 0, lanes: 1 };
    const gap = 3;
    return {
      left: `calc(${(lane * 100) / count}% + ${gap}px)`,
      width: `calc(${100 / count}% - ${gap * 2}px)`,
      right: 'auto'
    };
  }

  getAppointmentsForDay(day: Date): Appointment[] {
    const dayStr = this.formatDate(day);
    return this.appointments.filter(a => a.startTime?.startsWith(dayStr))
      .sort((a, b) => a.startTime.localeCompare(b.startTime));
  }

  selectAppointment(a: Appointment): void {
    this.selectedAppointment = this.selectedAppointment?.id === a.id ? null : a;
    if (this.selectedAppointment) {
      this.selectedMechanicId = this.selectedAppointment.mechanicId || "";
      this.selectedNewStartTime = this.toDateTimeLocal(this.selectedAppointment.startTime);
    }
  }

  closeDetail(): void {
    this.selectedAppointment = null;
  }

  closeSlideover(): void {
    this.selectedAppointment = null;
  }

  goToCreateReception(): void {
    const appt = this.selectedAppointment;
    if (!appt?.vehicleId) {
      this.toastService.error('Aucun véhicule associé au RDV.');
      return;
    }
    const queryParams: any = { type: 'ENTRY' };
    if (appt.linkedRepairOrderId) queryParams.repairOrderId = appt.linkedRepairOrderId;
    this.closeSlideover();
    this.router.navigate(['/vehicles', appt.vehicleId, 'reception'], { queryParams });
  }

  canCreateReception(status: string): boolean {
    return status === 'CONFIRMED' || status === 'IN_PROGRESS';
  }

  async updateStatus(id: string, action: string): Promise<void> {
    const garageId = this.authService.getGarageId();
    if (!garageId) return;
    let obs;
    let successMessage = '';

    if (action === 'bill') {
      this.router.navigate(['/appointments', id], { queryParams: { facturer: 1 } });
      return;
    }

    switch (action) {
      case 'confirm':
        obs = this.appointmentService.confirmAppointment(garageId, id);
        successMessage = 'Rendez-vous confirmé !';
        break;
      case 'start':
        obs = this.appointmentService.startAppointment(garageId, id);
        successMessage = 'Rendez-vous démarré !';
        break;
      case 'complete':
        obs = this.appointmentService.completeAppointment(garageId, id);
        successMessage = 'Rendez-vous terminé ! 🎉';
        break;
      case 'cancel':
        if (!await this.confirmService.confirm('Confirmer l\'annulation de ce rendez-vous ?')) return;
        obs = this.appointmentService.cancelAppointment(garageId, id);
        successMessage = 'Rendez-vous annulé';
        break;
      default: return;
    }

    obs.pipe(takeUntil(this.destroy$)).subscribe({
      next: (updated) => {
        this.toastService.success(successMessage);
        // Terminé et rien de facturé : la fiche reste ouverte sur « Facturer ».
        this.selectedAppointment = this.canBill(updated) ? updated : null;
        this.loadAppointments();
      },
      error: () => {
        this.toastService.error('Erreur lors de la mise à jour du statut');
      }
    });
  }

  getStatusLabel(status: string): string {
    const labels: Record<string, string> = {
      'PENDING': 'En attente',
      'CONFIRMED': 'Confirmé',
      'IN_PROGRESS': 'En cours',
      'COMPLETED': 'Terminé',
      'CANCELLED': 'Annulé'
    };
    return labels[status] || status;
  }

  /** Terminé, sans OR ni facture : le gérant peut le facturer tout de suite. */
  canBill(appointment: Appointment): boolean {
    return isAppointmentToBill(appointment) && this.authService.isGarageOwner() && this.moduleService.hasCommercial;
  }

  getAvailableActions(appointment: Appointment): { action: string; label: string; btnClass: string }[] {
    switch (appointment.status) {
      case 'PENDING':
        return [
          { action: 'confirm', label: 'Confirmer', btnClass: 'btn btn-sm btn-primary' },
          { action: 'cancel', label: 'Annuler', btnClass: 'btn btn-sm btn-ghost' }
        ];
      case 'CONFIRMED':
        return [
          { action: 'start', label: 'Démarrer l\'OR', btnClass: 'btn btn-sm btn-primary' },
          { action: 'cancel', label: 'Annuler', btnClass: 'btn btn-sm btn-ghost' }
        ];
      case 'IN_PROGRESS':
        return [
          { action: 'complete', label: 'Terminer', btnClass: 'btn btn-sm btn-primary' }
        ];
      case 'COMPLETED':
        return this.canBill(appointment)
          ? [{ action: 'bill', label: 'Facturer', btnClass: 'btn btn-sm btn-primary' }] : [];
      default:
        return [];
    }
  }

  toDateTimeLocal(iso: string): string {
    if (!iso) return "";
    return iso.slice(0, 16);
  }

  saveNewDateTime(): void {
    if (!this.selectedAppointment || !this.selectedNewStartTime) return;
    const garageId = this.authService.getGarageId();
    if (!garageId) return;

    this.appointmentService.updateAppointment(garageId, this.selectedAppointment.id, {
      startTime: this.selectedNewStartTime,
      serviceId: this.selectedAppointment.serviceId
    }).pipe(takeUntil(this.destroy$)).subscribe({
      next: (updated) => {
        this.selectedAppointment = updated;
        this.toastService.success('Rendez-vous replanifié ✅');
        this.loadAppointments();
      },
      error: () => this.toastService.error('Impossible de changer la date/heure')
    });
  }

  assignSelectedMechanic(): void {
    if (!this.selectedAppointment || !this.selectedMechanicId) return;
    const garageId = this.authService.getGarageId();
    if (!garageId) return;

    this.appointmentService.assignMechanic(garageId, this.selectedAppointment.id, this.selectedMechanicId).pipe(takeUntil(this.destroy$)).subscribe({
      next: (updated) => {
        this.selectedAppointment = updated;
        this.toastService.success('Mécanicien assigné 👨‍🔧');
        this.loadAppointments();
      },
      error: () => this.toastService.error("Impossible d'assigner ce mécanicien")
    });
  }

  formatDate(d: Date): string {
    const year = d.getFullYear();
    const month = String(d.getMonth() + 1).padStart(2, '0');
    const day = String(d.getDate()).padStart(2, '0');
    return `${year}-${month}-${day}`;
  }

  formatTime(dateStr: string): string {
    return new Date(dateStr).toLocaleTimeString('fr-FR', { hour: '2-digit', minute: '2-digit' });
  }

  formatDateTime(dateStr: string): string {
    return new Date(dateStr).toLocaleDateString('fr-FR', {
      day: 'numeric',
      month: 'long',
      year: 'numeric',
      hour: '2-digit',
      minute: '2-digit'
    });
  }

  formatDayName(d: Date): string {
    return d.toLocaleDateString('fr-FR', { weekday: 'short' });
  }

  formatDayNumber(d: Date): string {
    return d.getDate().toString();
  }

  formatMonthLabel(d: Date): string {
    return d.toLocaleDateString('fr-FR', { month: 'short' });
  }

  formatWeekRange(): string {
    const end = new Date(this.currentWeekStart);
    end.setDate(end.getDate() + 6);
    const opts: Intl.DateTimeFormatOptions = { day: 'numeric', month: 'long' };
    return `${this.currentWeekStart.toLocaleDateString('fr-FR', opts)} - ${end.toLocaleDateString('fr-FR', { ...opts, year: 'numeric' })}`;
  }

  isToday(d: Date): boolean {
    const today = new Date();
    return d.getDate() === today.getDate() && d.getMonth() === today.getMonth() && d.getFullYear() === today.getFullYear();
  }

  // ── Timeline helpers ──────────────────────────────────────────────────────

  setViewMode(mode: 'jour' | 'sem' | 'liste'): void {
    this.viewMode = mode;
  }

  isCompactAppt(appt: Appointment): boolean {
    return this.getAppointmentHeight(appt) < 44;
  }

  get weekAppointmentsList(): Appointment[] {
    return this.weekDays
      .flatMap(day => this.getAppointmentsForDay(day))
      .sort((a, b) => a.startTime.localeCompare(b.startTime));
  }

  formatDayShort(isoStr: string): string {
    return new Date(isoStr).toLocaleDateString('fr-FR', { weekday: 'short', day: 'numeric', month: 'short' });
  }

  selectDay(day: Date): void {
    this.selectedDay = day;
    this.viewMode = 'jour';
  }

  isSelectedDay(day: Date): boolean {
    return this.formatDate(day) === this.formatDate(this.selectedDay);
  }

  isOffDay(day: Date): boolean {
    return day.getDay() === 0; // Sunday
  }

  getWeekNumber(): number {
    const d = new Date(this.currentWeekStart);
    d.setHours(0, 0, 0, 0);
    d.setDate(d.getDate() + 4 - (d.getDay() || 7));
    const yearStart = new Date(d.getFullYear(), 0, 1);
    return Math.ceil((((d.getTime() - yearStart.getTime()) / 86400000) + 1) / 7);
  }

  toY(isoStr: string): number {
    if (!isoStr) return 0;
    const d = new Date(isoStr);
    return (d.getHours() - 8) * this.HOUR_HEIGHT + (d.getMinutes() / 60) * this.HOUR_HEIGHT;
  }

  getAppointmentHeight(appt: Appointment): number {
    const start = this.toY(appt.startTime);
    const end = appt.endTime ? this.toY(appt.endTime) : start + this.HOUR_HEIGHT;
    return Math.max(end - start - 2, 28);
  }

  getNowY(): number {
    const now = new Date();
    return (now.getHours() - 8) * this.HOUR_HEIGHT + (now.getMinutes() / 60) * this.HOUR_HEIGHT;
  }

  isNowInRange(): boolean {
    const y = this.getNowY();
    return y >= 0 && y <= this.HOUR_HEIGHT * this.HOURS.length;
  }

  getMechanicInitials(fullName?: string): string {
    if (!fullName) return '?';
    const parts = fullName.trim().split(/\s+/);
    return parts.length >= 2
      ? (parts[0][0] + parts[parts.length - 1][0]).toUpperCase()
      : fullName.substring(0, 2).toUpperCase();
  }

  getMechanicToneClass(appt: Appointment): string {
    const seed = appt.mechanicId || appt.mechanicFullName || '';
    return `avatar-${avatarTone(seed)}`;
  }

  formatDayLabel(d: Date): string {
    return d.toLocaleDateString('fr-FR', { weekday: 'long', day: 'numeric' });
  }

  formatMonthDisplay(): string {
    return this.currentWeekStart.toLocaleDateString('fr-FR', { month: 'long', year: 'numeric' });
  }

  padHour(h: number): string {
    return String(h).padStart(2, '0') + ':00';
  }

  formatCurrentTime(): string {
    const now = new Date();
    return now.toLocaleTimeString('fr-FR', { hour: '2-digit', minute: '2-digit' });
  }

  // ── Drag & drop replanification (desktop only) ───────────────────────────

  isDraggable(appt: Appointment): boolean {
    return this.canDragDrop && (appt.status === 'PENDING' || appt.status === 'CONFIRMED');
  }

  onDragStart(event: DragEvent, appt: Appointment): void {
    if (!this.isDraggable(appt)) {
      event.preventDefault();
      return;
    }
    this.draggingAppointment = appt;
    if (event.dataTransfer) {
      event.dataTransfer.effectAllowed = 'move';
      event.dataTransfer.setData('text/plain', appt.id);
    }
  }

  onDragEnd(): void {
    this.draggingAppointment = null;
    this.dragOverDayKey = null;
  }

  onDragOver(event: DragEvent, dayKey: string): void {
    if (!this.draggingAppointment) return;
    event.preventDefault();
    if (event.dataTransfer) event.dataTransfer.dropEffect = 'move';
    this.dragOverDayKey = dayKey;
  }

  onDragLeave(dayKey: string): void {
    if (this.dragOverDayKey === dayKey) this.dragOverDayKey = null;
  }

  async onDrop(event: DragEvent, day: Date): Promise<void> {
    event.preventDefault();
    const appt = this.draggingAppointment;
    this.dragOverDayKey = null;
    this.draggingAppointment = null;
    if (!appt) return;

    const column = event.currentTarget as HTMLElement;
    const rect = column.getBoundingClientRect();
    const offsetY = event.clientY - rect.top;

    const totalMinutesFromStart = (offsetY / this.HOUR_HEIGHT) * 60;
    const startHour = this.HOURS[0];
    const lastHour = this.HOURS[this.HOURS.length - 1];

    let rawMinutes = Math.max(0, totalMinutesFromStart);
    rawMinutes = Math.round(rawMinutes / 15) * 15;

    let hour = startHour + Math.floor(rawMinutes / 60);
    let minute = rawMinutes % 60;

    if (hour > lastHour) { hour = lastHour; minute = 0; }
    if (hour < startHour) { hour = startHour; minute = 0; }

    const dayStr = this.formatDate(day);
    const hh = String(hour).padStart(2, '0');
    const mm = String(minute).padStart(2, '0');
    const newStartTime = `${dayStr}T${hh}:${mm}:00`;

    const oldDate = new Date(appt.startTime);
    const newDate = new Date(newStartTime);
    if (oldDate.getTime() === newDate.getTime()) return;

    const fmt = (d: Date) => d.toLocaleDateString('fr-FR', {
      weekday: 'short', day: 'numeric', month: 'short', hour: '2-digit', minute: '2-digit'
    });
    const confirmed = await this.confirmService.confirm(
      `Replanifier ce rendez-vous du ${fmt(oldDate)} au ${fmt(newDate)} ?`
    );
    if (!confirmed) return;

    await this.rescheduleAppointment(appt.id, newStartTime, appt.serviceId);
  }

  private async rescheduleAppointment(id: string, newStartTime: string, serviceId?: string): Promise<void> {
    const garageId = this.authService.getGarageId();
    if (!garageId) return;

    const payload: any = { startTime: newStartTime };
    if (serviceId) payload.serviceId = serviceId;

    this.appointmentService.updateAppointment(garageId, id, payload).pipe(takeUntil(this.destroy$)).subscribe({
      next: () => {
        this.toastService.success('Rendez-vous replanifié ✅');
        this.loadAppointments();
      },
      error: () => this.toastService.error('Impossible de replanifier ce rendez-vous')
    });
  }
}
