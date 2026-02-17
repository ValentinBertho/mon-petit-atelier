import { Component, HostListener, inject, OnInit } from '@angular/core';
import { CommonModule } from '@angular/common';
import { RouterOutlet, RouterLink, RouterLinkActive, Router } from '@angular/router';
import { AuthService } from './core/services/auth.service';
import { NotificationService } from './core/services/notification.service';
import { AuthResponse } from './core/models/user.model';
import { ToastContainerComponent } from './shared/components/toast/toast.component';
import { CookieBannerComponent } from './shared/components/cookie-banner/cookie-banner.component';
import { PwaInstallBannerComponent } from './shared/components/pwa-install-banner/pwa-install-banner.component';

@Component({
  selector: 'app-root',
  standalone: true,
  imports: [CommonModule, RouterOutlet, RouterLink, RouterLinkActive, ToastContainerComponent, CookieBannerComponent, PwaInstallBannerComponent],
  templateUrl: './app.component.html',
  styleUrl: './app.component.scss'
})
export class AppComponent implements OnInit {
  authService = inject(AuthService);
  private router = inject(Router);
  private notificationService = inject(NotificationService);

  mobileSidebarOpen = false;
  userDropdownOpen = false;
  unreadCount = 0;

  get isLoggedIn(): boolean {
    return this.authService.isLoggedIn();
  }

  get isPublicRoute(): boolean {
    return this.router.url.startsWith('/garage/') ||
           this.router.url.startsWith('/mon-espace') ||
           this.router.url === '/login' ||
           this.router.url === '/register';
  }

  get currentUser(): AuthResponse | null {
    return this.authService.getCurrentUser();
  }

  get userInitials(): string {
    const user = this.currentUser;
    if (!user) return '';
    const first = user.firstName?.charAt(0) ?? '';
    const last = user.lastName?.charAt(0) ?? '';
    return (first + last).toUpperCase();
  }

  ngOnInit(): void {
    if (this.isLoggedIn) {
      this.loadUnreadCount();
    }

    this.authService.currentUser$.subscribe(user => {
      if (user) {
        this.loadUnreadCount();
      } else {
        this.unreadCount = 0;
      }
    });
  }

  toggleMobileSidebar(): void {
    this.mobileSidebarOpen = !this.mobileSidebarOpen;
  }

  closeMobileSidebar(): void {
    this.mobileSidebarOpen = false;
  }

  toggleUserDropdown(): void {
    this.userDropdownOpen = !this.userDropdownOpen;
  }

  @HostListener('document:click', ['$event'])
  onDocumentClick(event: MouseEvent): void {
    const target = event.target as HTMLElement;
    if (!target.closest('.header-user-wrapper')) {
      this.userDropdownOpen = false;
    }
  }

  logout(): void {
    this.userDropdownOpen = false;
    this.authService.logout();
    this.router.navigate(['/login']);
  }

  private loadUnreadCount(): void {
    this.notificationService.getUnreadCount().subscribe({
      next: (count) => this.unreadCount = count,
      error: () => this.unreadCount = 0
    });
  }
}
