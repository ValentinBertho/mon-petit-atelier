import { Component, ElementRef, Input, OnInit, ViewChild, inject } from '@angular/core';
import { CommonModule } from '@angular/common';
import { FormsModule } from '@angular/forms';
import { InternalNoteService, InternalNote } from '../../../core/services/internal-note.service';
import { AuthService } from '../../../core/services/auth.service';
import { ToastService } from '../toast/toast.service';

@Component({
  selector: 'app-internal-notes',
  standalone: true,
  imports: [CommonModule, FormsModule],
  templateUrl: './internal-notes.component.html',
  styleUrl: './internal-notes.component.scss'
})
export class InternalNotesComponent implements OnInit {
  @Input() entityType!: string;
  @Input() entityId!: string;
  @ViewChild('detailsEl') detailsEl?: ElementRef<HTMLDetailsElement>;

  private noteService = inject(InternalNoteService);
  private authService = inject(AuthService);
  private toastService = inject(ToastService);

  notes: InternalNote[] = [];
  newNote = '';
  newNoteImportant = false;
  loading = false;
  saving = false;

  editingNoteId: string | null = null;
  editContent = '';
  editImportant = false;

  ngOnInit(): void {
    this.loadNotes();
  }

  loadNotes(): void {
    const garageId = this.authService.getGarageId();
    if (!garageId || !this.entityId) return;

    this.loading = true;
    this.noteService.getNotes(garageId, this.entityType, this.entityId).subscribe({
      next: (notes) => {
        this.notes = notes;
        this.loading = false;
        if (notes.length > 0) {
          setTimeout(() => { if (this.detailsEl) this.detailsEl.nativeElement.open = true; });
        }
      },
      error: () => { this.loading = false; }
    });
  }

  addNote(): void {
    const garageId = this.authService.getGarageId();
    if (!garageId || !this.newNote.trim()) return;

    this.saving = true;
    this.noteService.createNote(garageId, this.entityType, this.entityId, this.newNote.trim(), this.newNoteImportant).subscribe({
      next: (note) => {
        this.notes.unshift(note);
        this.sortNotes();
        this.newNote = '';
        this.newNoteImportant = false;
        this.saving = false;
        this.toastService.success('Note ajoutée.');
      },
      error: () => { this.saving = false; }
    });
  }

  startEdit(note: InternalNote): void {
    this.editingNoteId = note.id;
    this.editContent = note.content;
    this.editImportant = note.important;
  }

  cancelEdit(): void {
    this.editingNoteId = null;
    this.editContent = '';
    this.editImportant = false;
  }

  saveEdit(note: InternalNote): void {
    const garageId = this.authService.getGarageId();
    if (!garageId || !this.editContent.trim()) return;

    this.noteService.updateNote(garageId, note.id, this.editContent.trim(), this.editImportant).subscribe({
      next: (updated) => {
        const idx = this.notes.findIndex(n => n.id === note.id);
        if (idx !== -1) this.notes[idx] = updated;
        this.sortNotes();
        this.cancelEdit();
        this.toastService.success('Note modifiée.');
      }
    });
  }

  toggleImportant(note: InternalNote): void {
    const garageId = this.authService.getGarageId();
    if (!garageId) return;

    this.noteService.updateNote(garageId, note.id, note.content, !note.important).subscribe({
      next: (updated) => {
        const idx = this.notes.findIndex(n => n.id === note.id);
        if (idx !== -1) this.notes[idx] = updated;
        this.sortNotes();
      }
    });
  }

  deleteNote(noteId: string): void {
    const garageId = this.authService.getGarageId();
    if (!garageId || !confirm('Supprimer cette note ?')) return;

    this.noteService.deleteNote(garageId, noteId).subscribe({
      next: () => {
        this.notes = this.notes.filter(n => n.id !== noteId);
        this.toastService.success('Note supprimée.');
      }
    });
  }

  private sortNotes(): void {
    this.notes.sort((a, b) => {
      if (a.important !== b.important) return a.important ? -1 : 1;
      return new Date(b.createdAt).getTime() - new Date(a.createdAt).getTime();
    });
  }
}
