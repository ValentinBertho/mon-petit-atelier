import { Component, Input, OnInit, inject } from '@angular/core';
import { CommonModule } from '@angular/common';
import { FormsModule } from '@angular/forms';
import { InternalNoteService, InternalNote } from '../../../core/services/internal-note.service';
import { AuthService } from '../../../core/services/auth.service';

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

  private noteService = inject(InternalNoteService);
  private authService = inject(AuthService);

  notes: InternalNote[] = [];
  newNote = '';
  loading = false;
  saving = false;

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
      },
      error: () => {
        this.loading = false;
      }
    });
  }

  addNote(): void {
    const garageId = this.authService.getGarageId();
    if (!garageId || !this.newNote.trim()) return;

    this.saving = true;
    this.noteService.createNote(garageId, this.entityType, this.entityId, this.newNote.trim()).subscribe({
      next: (note) => {
        this.notes.unshift(note);
        this.newNote = '';
        this.saving = false;
      },
      error: () => {
        this.saving = false;
      }
    });
  }

  deleteNote(noteId: string): void {
    const garageId = this.authService.getGarageId();
    if (!garageId) return;

    this.noteService.deleteNote(garageId, noteId).subscribe({
      next: () => {
        this.notes = this.notes.filter(n => n.id !== noteId);
      }
    });
  }
}
