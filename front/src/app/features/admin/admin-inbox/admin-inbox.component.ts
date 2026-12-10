import { Component, ElementRef, OnDestroy, OnInit, ViewChild, inject } from '@angular/core';
import { CommonModule } from '@angular/common';
import { FormsModule } from '@angular/forms';
import { ActivatedRoute, Router, RouterLink } from '@angular/router';
import { Subject, Subscription, debounceTime, distinctUntilChanged, interval, of, switchMap } from 'rxjs';
import {
  AdminContactSuggestion, AdminContactType, AdminConversation, AdminInboxService, AdminInboxStatus,
  AdminMessage, CONTACT_TYPE_LABELS
} from '../../../core/services/admin-inbox.service';
import { ToastService } from '../../../shared/components/toast/toast.service';
import { ConfirmDialogService } from '../../../shared/services/confirm-dialog.service';
import { SpinnerComponent } from '../../../shared/components/spinner/spinner.component';

type Filter = 'inbox' | 'unread' | 'archived';

/** Destinataire choisi dans « Nouveau message ». */
interface Recipient {
  type: AdminContactType;
  label: string;
  detail?: string;
  email: string;
  firstName?: string;
  workshopRequestId?: string;
  garageId?: string;
  userId?: string;
}

@Component({
  selector: 'app-admin-inbox',
  standalone: true,
  imports: [CommonModule, FormsModule, RouterLink, SpinnerComponent],
  templateUrl: './admin-inbox.component.html',
  styleUrl: './admin-inbox.component.scss'
})
export class AdminInboxComponent implements OnInit, OnDestroy {
  private inbox = inject(AdminInboxService);
  private route = inject(ActivatedRoute);
  private router = inject(Router);
  private toast = inject(ToastService);
  private confirm = inject(ConfirmDialogService);

  @ViewChild('thread') threadEl?: ElementRef<HTMLElement>;

  readonly typeLabels = CONTACT_TYPE_LABELS;
  readonly inboxUnread = this.inbox.unread;

  status: AdminInboxStatus | null = null;
  filter: Filter = 'inbox';
  search = '';
  conversations: AdminConversation[] = [];
  loadingList = true;

  selected: AdminConversation | null = null;
  loadingThread = false;
  replyText = '';
  sending = false;

  // Nouveau message
  composing = false;
  recipient: Recipient | null = null;
  recipientQuery = '';
  suggestions: AdminContactSuggestion[] = [];
  existingForRecipient: AdminConversation[] = [];
  newSubject = '';
  newBody = '';

  private search$ = new Subject<string>();
  private contactSearch$ = new Subject<string>();
  private subs: Subscription[] = [];

  ngOnInit(): void {
    this.inbox.status().subscribe({ next: s => this.status = s, error: () => {} });
    this.loadList();

    this.subs.push(this.search$.pipe(debounceTime(250), distinctUntilChanged()).subscribe(() => this.loadList()));
    this.subs.push(this.contactSearch$.pipe(
      debounceTime(250),
      distinctUntilChanged(),
      switchMap(q => q.trim().length >= 2 ? this.inbox.searchContacts(q) : of([]))
    ).subscribe({ next: list => this.suggestions = list, error: () => this.suggestions = [] }));

    this.subs.push(this.route.paramMap.subscribe(params => {
      const id = params.get('id');
      if (id) {
        this.composing = false;
        this.openConversation(id);
      } else {
        this.selected = null;
      }
    }));

    this.subs.push(this.route.queryParamMap.subscribe(q => {
      if (q.get('demande') || q.get('atelier') || q.get('utilisateur') || q.get('email') || q.get('nouveau')) {
        this.startCompose({
          type: (q.get('type') as AdminContactType) || (q.get('demande') ? 'WORKSHOP_REQUEST' : q.get('atelier') ? 'GARAGE' : 'OTHER'),
          label: q.get('nom') || q.get('email') || '',
          detail: q.get('detail') || undefined,
          email: q.get('email') || '',
          firstName: q.get('prenom') || undefined,
          workshopRequestId: q.get('demande') || undefined,
          garageId: q.get('atelier') || undefined,
          userId: q.get('utilisateur') || undefined
        }, q.get('nouveau') === '1');
      }
    }));

    // Les réponses arrivent pendant que l'écran est ouvert.
    this.subs.push(interval(30000).subscribe(() => {
      this.loadList(true);
      if (this.selected && !this.sending && !this.replyText) this.openConversation(this.selected.id, true);
    }));
  }

  ngOnDestroy(): void {
    this.subs.forEach(s => s.unsubscribe());
  }

  // ── Liste ──────────────────────────────────────────────────────────────

  setFilter(filter: Filter): void {
    this.filter = filter;
    this.loadList();
  }

  onSearch(value: string): void {
    this.search$.next(value);
  }

  loadList(silent = false): void {
    if (!silent) this.loadingList = true;
    this.inbox.list(this.filter, this.search).subscribe({
      next: list => { this.conversations = list; this.loadingList = false; },
      error: () => {
        this.loadingList = false;
        if (!silent) this.toast.error('Impossible de charger la messagerie.');
      }
    });
    this.inbox.refreshUnread();
  }

  select(c: AdminConversation): void {
    this.router.navigate(['/admin/messagerie', c.id]);
  }

  // ── Conversation ───────────────────────────────────────────────────────

  private openConversation(id: string, silent = false): void {
    if (!silent) this.loadingThread = true;
    this.inbox.get(id).subscribe({
      next: c => {
        const grew = (c.messages?.length || 0) !== (this.selected?.id === c.id ? this.selected?.messages?.length : -1);
        this.selected = c;
        this.loadingThread = false;
        const inList = this.conversations.find(x => x.id === c.id);
        if (inList) inList.unreadCount = 0;
        this.inbox.refreshUnread();
        if (grew) this.scrollToBottom();
      },
      error: () => {
        this.loadingThread = false;
        if (!silent) {
          this.toast.error('Conversation introuvable.');
          this.router.navigate(['/admin/messagerie']);
        }
      }
    });
  }

  back(): void {
    this.composing = false;
    this.router.navigate(['/admin/messagerie']);
  }

  sendReply(): void {
    if (!this.selected || !this.replyText.trim() || this.sending) return;
    this.sending = true;
    const conversation = this.selected;
    this.inbox.reply(conversation.id, this.replyText).subscribe({
      next: message => {
        this.sending = false;
        conversation.messages = [...(conversation.messages || []), message];
        if (message.status === 'FAILED') {
          this.toast.error('Le message n\'est pas parti. Il reste dans la conversation, vous pouvez le renvoyer.');
        } else {
          this.toast.success('Message envoyé à ' + conversation.contactEmail);
          this.replyText = '';
        }
        this.scrollToBottom();
        this.loadList(true);
      },
      error: err => {
        this.sending = false;
        this.toast.error(err?.error?.message || 'Envoi impossible.');
      }
    });
  }

  onReplyKey(event: KeyboardEvent): void {
    if (event.key === 'Enter' && (event.ctrlKey || event.metaKey)) {
      event.preventDefault();
      this.sendReply();
    }
  }

  retry(message: AdminMessage): void {
    this.replyText = message.body;
  }

  toggleArchive(): void {
    if (!this.selected) return;
    const archived = !this.selected.archived;
    this.inbox.update(this.selected.id, { archived }).subscribe({
      next: () => {
        this.toast.success(archived ? 'Conversation archivée' : 'Conversation remise dans la boîte de réception');
        if (archived) this.back();
        else if (this.selected) this.selected.archived = false;
        this.loadList(true);
      },
      error: () => this.toast.error('Action impossible.')
    });
  }

  markUnread(): void {
    if (!this.selected) return;
    this.inbox.update(this.selected.id, { unread: true }).subscribe({
      next: () => { this.toast.success('Marquée comme non lue'); this.back(); this.loadList(true); },
      error: () => this.toast.error('Action impossible.')
    });
  }

  async deleteConversation(): Promise<void> {
    if (!this.selected) return;
    const ok = await this.confirm.confirm({
      title: 'Supprimer la conversation ?',
      message: `Tous les messages échangés avec ${this.selected.contactEmail} seront effacés. Les e-mails déjà envoyés restent chez le destinataire.`,
      confirmLabel: 'Supprimer',
      danger: true
    });
    if (!ok) return;
    this.inbox.delete(this.selected.id).subscribe({
      next: () => { this.toast.success('Conversation supprimée'); this.back(); this.loadList(true); },
      error: () => this.toast.error('Suppression impossible.')
    });
  }

  contactLink(c: AdminConversation): string[] | null {
    if (c.garageId) return ['/admin/garages', c.garageId];
    if (c.workshopRequestId) return ['/admin/workshop-requests'];
    if (c.userId) return ['/admin/users', c.userId, 'edit'];
    return null;
  }

  contactLinkLabel(c: AdminConversation): string {
    if (c.garageId) return 'Voir l\'atelier';
    if (c.workshopRequestId) return 'Voir les demandes';
    return 'Voir le compte';
  }

  // ── Nouveau message ────────────────────────────────────────────────────

  newMessage(): void {
    this.startCompose(null, true);
  }

  private startCompose(recipient: Recipient | null, fresh: boolean): void {
    this.composing = true;
    this.selected = null;
    this.recipientQuery = '';
    this.suggestions = [];
    this.newSubject = '';
    this.newBody = '';
    this.existingForRecipient = [];
    if (recipient && (recipient.email || recipient.workshopRequestId || recipient.garageId || recipient.userId)) {
      this.chooseRecipient(recipient, fresh);
    } else {
      this.recipient = null;
    }
  }

  onRecipientQuery(value: string): void {
    this.contactSearch$.next(value);
  }

  pickSuggestion(s: AdminContactSuggestion): void {
    this.chooseRecipient({
      type: s.type, label: s.label, detail: s.detail, email: s.email,
      firstName: s.type === 'WORKSHOP_REQUEST' ? s.detail?.split(' ')[0] : undefined,
      workshopRequestId: s.workshopRequestId, garageId: s.garageId, userId: s.userId
    }, true);
  }

  /** L'adresse saisie ne correspond à aucune fiche : on écrit quand même. */
  useTypedAddress(): void {
    const email = this.recipientQuery.trim();
    if (!this.isEmail(email)) {
      this.toast.error('Saisissez une adresse e-mail complète.');
      return;
    }
    this.chooseRecipient({ type: 'OTHER', label: email, email }, true);
  }

  clearRecipient(): void {
    this.recipient = null;
    this.existingForRecipient = [];
  }

  private chooseRecipient(r: Recipient, fresh: boolean): void {
    this.recipient = r;
    this.suggestions = [];
    this.recipientQuery = '';
    if (!this.newSubject && r.type === 'WORKSHOP_REQUEST') {
      this.newSubject = 'Votre demande d\'ouverture d\'atelier' + (r.label ? ' : ' + r.label : '');
    }
    if (!this.newBody) {
      this.newBody = `Bonjour${r.firstName ? ' ' + r.firstName : ''},\n\n`;
    }
    this.inbox.findForContact({ email: r.email, workshopRequestId: r.workshopRequestId, garageId: r.garageId }).subscribe({
      next: list => {
        this.existingForRecipient = list;
        // Depuis une fiche, on reprend la conversation en cours plutôt que d'en ouvrir une seconde.
        const open = list.find(c => !c.archived);
        if (!fresh && open) {
          this.router.navigate(['/admin/messagerie', open.id], { replaceUrl: true });
        }
      },
      error: () => this.existingForRecipient = []
    });
  }

  get canSendNew(): boolean {
    return !!this.recipient && !!this.newSubject.trim() && this.newBody.trim().length > 0 && !this.sending;
  }

  sendNew(): void {
    if (!this.canSendNew || !this.recipient) return;
    this.sending = true;
    const r = this.recipient;
    this.inbox.start({
      contactType: r.type,
      email: r.email,
      name: r.type === 'OTHER' && r.label !== r.email ? r.label : undefined,
      workshopRequestId: r.workshopRequestId,
      garageId: r.garageId,
      userId: r.userId,
      subject: this.newSubject.trim(),
      body: this.newBody
    }).subscribe({
      next: c => {
        this.sending = false;
        const failed = c.messages?.some(m => m.status === 'FAILED');
        if (failed) this.toast.error('La conversation est créée mais l\'e-mail n\'est pas parti. Renvoyez-le depuis la conversation.');
        else this.toast.success('Message envoyé à ' + c.contactEmail);
        this.composing = false;
        this.filter = 'inbox';
        this.loadList(true);
        this.router.navigate(['/admin/messagerie', c.id]);
      },
      error: err => {
        this.sending = false;
        this.toast.error(err?.error?.message || 'Envoi impossible.');
      }
    });
  }

  onNewKey(event: KeyboardEvent): void {
    if (event.key === 'Enter' && (event.ctrlKey || event.metaKey)) {
      event.preventDefault();
      this.sendNew();
    }
  }

  cancelCompose(): void {
    this.composing = false;
    this.router.navigate(['/admin/messagerie']);
  }

  // ── Affichage ──────────────────────────────────────────────────────────

  displayName(c: AdminConversation): string {
    return c.contactName || c.contactEmail;
  }

  initials(text: string): string {
    const words = (text || '?').replace(/[^\p{L}\s]/gu, ' ').trim().split(/\s+/).filter(Boolean);
    return ((words[0]?.[0] || '?') + (words[1]?.[0] || '')).toUpperCase();
  }

  shortDate(iso?: string): string {
    if (!iso) return '';
    const d = new Date(iso);
    const now = new Date();
    if (d.toDateString() === now.toDateString()) {
      return d.toLocaleTimeString('fr-FR', { hour: '2-digit', minute: '2-digit' });
    }
    const yesterday = new Date(now);
    yesterday.setDate(now.getDate() - 1);
    if (d.toDateString() === yesterday.toDateString()) return 'Hier';
    return d.toLocaleDateString('fr-FR', { day: 'numeric', month: 'short', year: d.getFullYear() === now.getFullYear() ? undefined : 'numeric' });
  }

  fullDate(iso: string): string {
    return new Date(iso).toLocaleString('fr-FR', { weekday: 'short', day: 'numeric', month: 'short', hour: '2-digit', minute: '2-digit' });
  }

  private isEmail(value: string): boolean {
    return /^[^@\s]+@[^@\s]+\.[^@\s]+$/.test(value);
  }

  private scrollToBottom(): void {
    setTimeout(() => {
      const el = this.threadEl?.nativeElement;
      if (el) el.scrollTop = el.scrollHeight;
    });
  }
}
