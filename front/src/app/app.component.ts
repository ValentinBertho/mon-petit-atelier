import { Component, inject } from '@angular/core';
import { CommonModule } from '@angular/common';
import { RouterOutlet, RouterLink, RouterLinkActive, Router } from '@angular/router';
import { AuthService } from './core/services/auth.service';

@Component({
  selector: 'app-root',
  standalone: true,
  imports: [CommonModule, RouterOutlet, RouterLink, RouterLinkActive],
  templateUrl: './app.component.html',
  styleUrl: './app.component.scss'
})
export class AppComponent {
  authService = inject(AuthService);
  router = inject(Router);
  sidebarOpen = true;

  get isLoggedIn(): boolean { return this.authService.isLoggedIn(); }
  get isPublicRoute(): boolean {
    return this.router.url.startsWith('/garage/') || this.router.url === '/login' || this.router.url === '/register';
  }

  toggleSidebar(): void { this.sidebarOpen = !this.sidebarOpen; }

  logout(): void {
    this.authService.logout();
    this.router.navigate(['/login']);
  }
}
