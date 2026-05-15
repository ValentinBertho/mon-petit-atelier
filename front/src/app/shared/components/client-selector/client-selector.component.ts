import { Component, EventEmitter, Input, OnChanges, OnInit, Output, SimpleChanges, inject } from '@angular/core';
import { CommonModule } from '@angular/common';
import { ReactiveFormsModule, FormBuilder, FormGroup, Validators, FormsModule } from '@angular/forms';
import { ClientService } from '../../../core/services/client.service';
import { Client } from '../../../core/models/client.model';
import { SearchableSelectComponent, SelectOption } from '../searchable-select/searchable-select.component';

export interface ClientSelection {
  mode: 'existing';
  clientId: string;
  client: Client;
}

export interface NewClientSelection {
  mode: 'new';
  formValue: {
    firstName: string;
    lastName: string;
    phone: string;
    email: string;
  };
}

export type ClientSelectionEvent = ClientSelection | NewClientSelection | null;

@Component({
  selector: 'app-client-selector',
  standalone: true,
  imports: [CommonModule, ReactiveFormsModule, FormsModule, SearchableSelectComponent],
  templateUrl: './client-selector.component.html',
  styleUrl: './client-selector.component.scss'
})
export class ClientSelectorComponent implements OnInit, OnChanges {
  @Input() garageId!: string;
  @Input() selectedClientId: string | null = null;
  @Input() allowNew = true;
  @Input() isEditMode = false;

  @Output() clientSelected = new EventEmitter<ClientSelectionEvent>();
  @Output() newClientFormChange = new EventEmitter<FormGroup>();

  private fb = inject(FormBuilder);
  private clientService = inject(ClientService);

  clients: Client[] = [];
  mode: 'existing' | 'new' = 'existing';

  newClientForm!: FormGroup;

  get clientOptions(): SelectOption[] {
    return this.clients.map(c => ({ id: c.id, label: `${c.firstName} ${c.lastName}` }));
  }

  get selectedClient(): Client | undefined {
    return this.clients.find(c => c.id === this.selectedClientId);
  }

  ngOnInit(): void {
    this.newClientForm = this.fb.group({
      firstName: ['', [Validators.required, Validators.minLength(2)]],
      lastName:  ['', [Validators.required, Validators.minLength(2)]],
      phone: [''],
      email: ['', Validators.email]
    });
    this.newClientFormChange.emit(this.newClientForm);

    if (this.garageId) {
      this.loadClients();
    }
  }

  ngOnChanges(changes: SimpleChanges): void {
    if (changes['garageId'] && !changes['garageId'].firstChange && this.garageId) {
      this.loadClients();
    }
  }

  private loadClients(): void {
    this.clientService.getClients(this.garageId, 0, 1000).subscribe({
      next: (data) => { this.clients = data.content || []; }
    });
  }

  setMode(m: 'existing' | 'new'): void {
    this.mode = m;
    if (m === 'new') {
      this.newClientForm.reset();
      this.clientSelected.emit(null);
    } else {
      this.clientSelected.emit(null);
    }
  }

  onClientChosen(clientId: string): void {
    const client = this.clients.find(c => c.id === clientId);
    if (client) {
      this.clientSelected.emit({ mode: 'existing', clientId, client });
    }
  }

  clearClient(): void {
    this.clientSelected.emit(null);
  }

  /** Called by parent before submit to validate and get new client form value */
  getNewClientFormGroup(): FormGroup {
    return this.newClientForm;
  }

  trackById = (i: number, item: any) => item?.id ?? i;
}
