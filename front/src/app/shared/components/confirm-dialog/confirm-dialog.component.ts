import { Component, inject } from '@angular/core';
import { ConfirmDialogService } from '../../services/confirm-dialog.service';

@Component({
  selector: 'app-confirm-dialog',
  standalone: true,
  template: `
    @if (svc.state()) {
      <div class="confirm-backdrop" (click)="cancel()">
        <div class="confirm-modal" (click)="$event.stopPropagation()" role="dialog"
             [attr.aria-label]="svc.state()!.title || 'Confirmation'">
          @if (svc.state()!.title) {
            <div class="confirm-header">{{ svc.state()!.title }}</div>
          }
          <p class="confirm-message">{{ svc.state()!.message }}</p>
          <div class="confirm-actions">
            <button class="btn btn-ghost btn-sm" (click)="cancel()" type="button">
              {{ svc.state()!.cancelLabel || 'Annuler' }}
            </button>
            <button class="btn btn-sm" [class.btn-danger]="svc.state()!.danger"
              [class.btn-primary]="!svc.state()!.danger"
              (click)="ok()" type="button">
              {{ svc.state()!.confirmLabel || 'Confirmer' }}
            </button>
          </div>
        </div>
      </div>
    }
  `,
  styles: [`
    .confirm-backdrop {
      position: fixed; inset: 0; z-index: 9000;
      background: rgba(20, 17, 14, 0.48);
      display: flex; align-items: center; justify-content: center;
      padding: 24px;
      animation: fade-in .15s ease;
    }
    .confirm-modal {
      background: var(--paper-2);
      border: 1.5px solid var(--line);
      border-radius: var(--radius-xl);
      padding: 24px;
      max-width: 400px;
      width: 100%;
      box-shadow: 0 20px 60px rgba(0,0,0,.18);
      animation: slide-up .2s ease;
    }
    .confirm-header {
      font-weight: 700; font-size: var(--text-md);
      color: var(--ink); margin-bottom: 10px;
    }
    .confirm-message {
      font-size: var(--text-sm); color: var(--ink-2);
      line-height: 1.55; margin: 0 0 20px;
    }
    .confirm-actions {
      display: flex; gap: 8px; justify-content: flex-end;
    }
    .btn-danger {
      background: var(--danger, #c0392b); color: #fff; border: none;
      &:hover { background: #a93226; }
    }
    @keyframes fade-in  { from { opacity: 0; } to { opacity: 1; } }
    @keyframes slide-up { from { transform: translateY(12px); opacity: 0; } to { transform: none; opacity: 1; } }
  `]
})
export class ConfirmDialogComponent {
  readonly svc = inject(ConfirmDialogService);
  ok()     { this.svc.resolve(true);  }
  cancel() { this.svc.resolve(false); }
}
