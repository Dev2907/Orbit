import { Component, computed, HostListener, inject, signal } from '@angular/core';
import { NavigationEnd, Router, RouterLink, RouterLinkActive } from '@angular/router';
import { takeUntilDestroyed } from '@angular/core/rxjs-interop';
import { AuthStateService } from '../../auth/auth-state.service';
import { EventApiService } from '../../events/event-api.service';
import { catchError, filter, of, startWith, switchMap } from 'rxjs';

@Component({
    imports: [RouterLink, RouterLinkActive],
    selector: 'orbit-sidebar',
    templateUrl: './sidebar.html',
    styleUrl: './sidebar.css',
})
export class Sidebar {
    private readonly authState = inject(AuthStateService);
    private readonly eventApi = inject(EventApiService);
    private readonly router = inject(Router);
    protected readonly mobileMenuOpen = signal(false);
    protected readonly user = this.authState.user;
    protected readonly userInitials = computed(
        () => this.user()?.username.slice(0, 2).toUpperCase() ?? '??',
    );
    protected readonly taskCount = signal<number | null>(null);
    protected readonly eventCount = signal<number | null>(null);

    constructor() {
        this.router.events
            .pipe(
                filter((event) => event instanceof NavigationEnd),
                startWith(null),
                switchMap(() => this.eventApi.getSidebarCounts().pipe(catchError(() => of(null)))),
                takeUntilDestroyed(),
            )
            .subscribe((counts) => {
                this.taskCount.set(counts?.taskCount ?? null);
                this.eventCount.set(counts?.eventCount ?? null);
            });
    }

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
