import { Component, OnInit, inject } from '@angular/core';
import { ActivatedRoute, Router } from '@angular/router';
import { AuthService } from '../../../core/services/auth.service';
import { CommonModule } from '@angular/common';

@Component({
  selector: 'app-magic-link-handler',
  standalone: true,
  imports: [CommonModule],
  templateUrl: './magic-link-handler.component.html',
})
export class MagicLinkHandlerComponent implements OnInit {
  private route = inject(ActivatedRoute);
  private router = inject(Router);
  private authService = inject(AuthService);

  status: 'loading' | 'error' | 'expired' = 'loading';

  ngOnInit(): void {
    const token = this.route.snapshot.queryParamMap.get('token');

    if (!token) {
      this.status = 'error';
      return;
    }

    this.authService.loginWithMagicLink(token).subscribe({
      next: (response) => {
        const redirectUrl = response.redirectUrl ?? '/mon-espace';
        this.router.navigateByUrl(redirectUrl);
      },
      error: (err) => {
        if (err.status === 410) {
          this.status = 'expired';
        } else {
          this.status = 'error';
        }
      },
    });
  }
}
