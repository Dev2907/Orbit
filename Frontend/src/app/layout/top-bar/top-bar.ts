import { Component, DestroyRef, ElementRef, HostListener, inject, signal } from '@angular/core';
import { takeUntilDestroyed } from '@angular/core/rxjs-interop';
import { Router, RouterLink } from '@angular/router';
import { catchError, merge, of, Subject, switchMap, timer } from 'rxjs';
import { NotificationApi, OrbitNotification } from '../../notifications/notification-api';
import { NotificationPanel } from '../../notifications/notification-panel/notification-panel';

type OpenPopover = 'new' | 'notifications' | null;

@Component({
    imports: [RouterLink, NotificationPanel],
    selector: 'orbit-top-bar',
    templateUrl: './top-bar.html',
    styleUrl: './top-bar.css',
})
export class TopBar {
    private readonly host = inject(ElementRef<HTMLElement>);
    private readonly api = inject(NotificationApi);
    private readonly router = inject(Router);
    private readonly destroyRef = inject(DestroyRef);
    private readonly refresh = new Subject<void>();
    private knownIds: Set<string> | null = null;
    private toastTimer: ReturnType<typeof setTimeout> | undefined;

    protected readonly notifications = signal<OrbitNotification[]>([]);
    protected readonly notificationCount = signal(0);
    protected readonly notificationError = signal(false);
    protected readonly notificationsLoaded = signal(false);
    protected readonly toast = signal<{ item: OrbitNotification; count: number } | null>(null);

    constructor() {
        this.destroyRef.onDestroy(() => clearTimeout(this.toastTimer));
        merge(timer(0, 5_000), this.refresh).pipe(
            switchMap(() => this.api.list().pipe(catchError(() => of(null)))),
            takeUntilDestroyed(),
        ).subscribe((page) => {
            this.notificationsLoaded.set(true);
            this.notificationError.set(page === null);
            if (!page) return;
            const newItems = this.knownIds
                ? page.items.filter((item) => !this.knownIds!.has(item.id))
                : [];
            this.knownIds = new Set(page.items.map((item) => item.id));
            if (newItems.length) {
                this.toast.set({ item: newItems[0], count: newItems.length });
                clearTimeout(this.toastTimer);
                this.toastTimer = setTimeout(() => this.toast.set(null), 8_000);
            }
            this.notificationCount.set(page.notificationCount);
            this.notifications.set(page.items);
        });
    }

    protected retryNotifications(): void {
        this.refresh.next();
    }

    private resetNotifications(): void {
        this.notifications.set([]);
        this.refresh.next();
    }

    protected clearNotifications(): void {
        this.api.clear().pipe(takeUntilDestroyed(this.destroyRef)).subscribe({
            next: () => {
                this.notificationCount.set(0);
                this.resetNotifications();
            },
            error: () => this.notificationError.set(true),
        });
    }

    protected openNotification(item: OrbitNotification): void {
        this.api.delete(item.id).pipe(takeUntilDestroyed(this.destroyRef)).subscribe({
            next: () => {
                if (this.toast()?.item.id === item.id) this.dismissToast();
                this.notificationCount.update((count) => Math.max(0, count - 1));
                this.resetNotifications();
                this.closePopover();
                if (item.taskId) void this.router.navigate(['/tasks', item.taskId]);
                else if (item.eventId) void this.router.navigate(['/events', item.eventId]);
            },
            error: () => this.notificationError.set(true),
        });
    }

    protected dismissToast(): void {
        clearTimeout(this.toastTimer);
        this.toast.set(null);
    }

    protected readonly openPopover = signal<OpenPopover>(null);

    private readonly today = new Date();
    protected readonly fullDate = new Intl.DateTimeFormat(undefined, {
        weekday: 'long',
        month: 'long',
        day: 'numeric',
        year: 'numeric',
    }).format(this.today);
    protected readonly compactDate = new Intl.DateTimeFormat(undefined, {
        weekday: 'short',
        month: 'short',
        day: 'numeric',
    }).format(this.today);
    protected readonly shortDate = new Intl.DateTimeFormat(undefined, {
        month: 'short',
        day: 'numeric',
    }).format(this.today);
    protected readonly isoDate = [
        this.today.getFullYear(),
        String(this.today.getMonth() + 1).padStart(2, '0'),
        String(this.today.getDate()).padStart(2, '0'),
    ].join('-');

    protected togglePopover(popover: Exclude<OpenPopover, null>): void {
        this.openPopover.update((current) => (current === popover ? null : popover));
        if (popover === 'notifications' && this.openPopover() === 'notifications') this.refresh.next();
    }

    protected closePopover(): void {
        this.openPopover.set(null);
    }

    @HostListener('document:click', ['$event'])
    protected closeWhenClickingOutside(event: MouseEvent): void {
        if (!this.host.nativeElement.contains(event.target as Node)) {
            this.openPopover.set(null);
        }
    }

    @HostListener('document:keydown.escape')
    protected closeOnEscape(): void {
        this.closePopover();
    }
}
