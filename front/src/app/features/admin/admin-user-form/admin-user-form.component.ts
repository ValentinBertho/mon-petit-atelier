import { Component, OnInit, inject } from '@angular/core';
import { CommonModule } from '@angular/common';
import { ReactiveFormsModule, FormBuilder, FormGroup, Validators } from '@angular/forms';
import { ActivatedRoute, Router, RouterLink } from '@angular/router';
import { AdminService } from '../../../core/services/admin.service';

@Component({
  selector: 'app-admin-user-form',
  standalone: true,
  imports: [CommonModule, ReactiveFormsModule, RouterLink],
  templateUrl: './admin-user-form.component.html',
  styleUrl: './admin-user-form.component.scss'
})
export class AdminUserFormComponent implements OnInit {
  private fb = inject(FormBuilder);
  private adminService = inject(AdminService);
  private route = inject(ActivatedRoute);
  private router = inject(Router);

  form!: FormGroup;
  isEdit = false;
  userId = '';
  loading = false;
  saving = false;
  error = '';
  garages: any[] = [];

  ngOnInit(): void {
    this.form = this.fb.group({
      email: ['', [Validators.required, Validators.email]],
      password: [''],
      firstName: ['', Validators.required],
      lastName: ['', Validators.required],
      phone: [''],
      role: ['GARAGE_OWNER', Validators.required],
      garageId: ['']
    });

    this.adminService.getGarages().subscribe({
      next: (garages) => this.garages = garages
    });

    this.userId = this.route.snapshot.paramMap.get('id') || '';
    if (this.userId) {
      this.isEdit = true;
      this.loadUser();
    } else {
      this.form.get('password')?.setValidators([Validators.required, Validators.minLength(6)]);
    }
  }

  private loadUser(): void {
    this.loading = true;
    this.adminService.getUser(this.userId).subscribe({
      next: (user) => {
        this.form.patchValue(user);
        this.loading = false;
      },
      error: () => {
        this.error = 'Impossible de charger l\'utilisateur.';
        this.loading = false;
      }
    });
  }

  onSubmit(): void {
    if (this.form.invalid) {
      this.form.markAllAsTouched();
      return;
    }
    this.saving = true;
    this.error = '';
    const data = this.form.value;

    const obs = this.isEdit
      ? this.adminService.updateUser(this.userId, data)
      : this.adminService.createUser(data);

    obs.subscribe({
      next: () => {
        this.router.navigate(['/admin/users']);
      },
      error: (err: any) => {
        this.saving = false;
        this.error = err.error?.message || 'Erreur lors de l\'enregistrement.';
      }
    });
  }
}
