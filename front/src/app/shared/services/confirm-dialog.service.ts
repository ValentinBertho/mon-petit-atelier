import { Injectable, signal } from '@angular/core';
import { Subject } from 'rxjs';

export interface ConfirmOptions {
  message: string;
  title?: string;
  confirmLabel?: string;
  cancelLabel?: string;
  danger?: boolean;
}

@Injectable({ providedIn: 'root' })
export class ConfirmDialogService {
  readonly state = signal<ConfirmOptions & { visible: boolean } | null>(null);

  private resolver: ((value: boolean) => void) | null = null;

  confirm(options: string | ConfirmOptions): Promise<boolean> {
    const opts: ConfirmOptions = typeof options === 'string' ? { message: options } : options;
    this.state.set({ ...opts, visible: true });
    return new Promise<boolean>(resolve => {
      this.resolver = resolve;
    });
  }

  resolve(confirmed: boolean): void {
    this.state.set(null);
    if (this.resolver) {
      this.resolver(confirmed);
      this.resolver = null;
    }
  }
}
