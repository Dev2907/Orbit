import { Component, HostListener, inject, signal } from '@angular/core';
import { toSignal } from '@angular/core/rxjs-interop';
import { NavigationEnd, Router, RouterLink, RouterLinkActive } from '@angular/router';
import { filter, map } from 'rxjs';

function isCreateRoute(url: string): boolean {
  return /^\/(tasks|events)\/new\/?$/.test(url.split(/[?#]/)[0]);
}

@Component({
  imports: [RouterLink, RouterLinkActive],
  selector: 'orbit-sidebar',
  templateUrl: './sidebar.html',
  styleUrl: './sidebar.css',
})
export class Sidebar {
  private readonly router = inject(Router);
  protected readonly mobileMenuOpen = signal(false);
  protected readonly tasksRouteActive = toSignal(
    this.router.events.pipe(
      filter((event): event is NavigationEnd => event instanceof NavigationEnd),
      map((event) => isCreateRoute(event.urlAfterRedirects)),
    ),
    { initialValue: isCreateRoute(this.router.url) },
  );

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
