import { Component, computed, HostListener, inject, signal } from '@angular/core';
import { RouterLink, RouterLinkActive } from '@angular/router';
import { AuthStateService } from '../../auth/auth-state.service';

@Component({
  imports: [RouterLink, RouterLinkActive],
  selector: 'orbit-sidebar',
  templateUrl: './sidebar.html',
  styleUrl: './sidebar.css',
})
export class Sidebar {
  private readonly authState = inject(AuthStateService);
  protected readonly mobileMenuOpen = signal(false);
  protected readonly user = this.authState.user;
  protected readonly userInitials = computed(() => this.user()?.username.slice(0, 2).toUpperCase() ?? '??');

  protected toggleMobileMenu(): void {
    this.mobileMenuOpen.update((open) => !open);
  }

  protected closeMobileMenu(): void {
    this.mobileMenuOpen.set(false);
  }

  @HostListener('document:keydown.escape')
  protected closeOnEscape(): void {
    this.closeMobileMenu();
  }
}
