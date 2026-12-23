import { Component, computed, inject, signal } from '@angular/core';
import { takeUntilDestroyed, toObservable } from '@angular/core/rxjs-interop';
import { RouterLink } from '@angular/router';
import { ListItemMenu } from '../../shared/list-item-menu/list-item-menu';
import {
    catchError,
    debounceTime,
    distinctUntilChanged,
    finalize,
    of,
    Subject,
    switchMap,
} from 'rxjs';
import {
    CalendarDateRange,
    CalendarSelectorComponent,
} from '../../shared/calendar-selector/calendar-selector';
import { EventApiService, EventListResponse } from '../event-api.service';

@Component({
    selector: 'orbit-event-list',
    imports: [RouterLink, CalendarSelectorComponent, ListItemMenu],
    templateUrl: './event-list.html',
    styleUrl: './event-list.css',
})
export class EventListPage {
    private readonly eventApi = inject(EventApiService);
    private readonly searchTerms = new Subject<string>();
    protected readonly search = signal('');
    private readonly query = signal('');
    protected readonly status = signal<'all' | 'upcoming' | 'past'>('all');
    protected readonly pageSize = signal(10);
    protected readonly sort = signal<'upcoming' | 'recent'>('upcoming');
    protected readonly dateFrom = signal('');
    protected readonly dateTo = signal('');
    protected readonly page = signal(1);
    protected readonly loading = signal(false);
    protected readonly error = signal(false);
    protected readonly archiveError = signal(false);
    protected readonly restoreError = signal(false);
    private readonly reload = signal(0);
    protected readonly result = signal<EventListResponse | null>(null);
    protected readonly events = computed(() => this.result()?.events ?? []);
    protected readonly total = computed(() => this.result()?.total ?? 0);
    protected readonly totalPages = computed(() =>
        Math.max(1, Math.ceil(this.total() / this.pageSize())),
    );
    protected readonly pageNumbers = computed(() =>
        Array.from({ length: this.totalPages() }, (_, i) => i + 1),
    );
    protected readonly pageStart = computed(() =>
        this.total() ? (this.page() - 1) * this.pageSize() + 1 : 0,
    );
    protected readonly pageEnd = computed(() =>
        Math.min(this.page() * this.pageSize(), this.total()),
    );
    private readonly request = computed(() => ({
        query: this.query(),
        status: this.status(),
        page: this.page(),
        size: this.pageSize(),
        sort: this.sort(),
        dateFrom: this.dateFrom(),
        dateTo: this.dateTo(),
        reload: this.reload(),
    }));

    constructor() {
        this.searchTerms
            .pipe(debounceTime(250), distinctUntilChanged(), takeUntilDestroyed())
            .subscribe((query) => this.query.set(query));
        // Cancel the previous request when the filters or page change.
        toObservable(this.request)
            .pipe(
                switchMap(({ query, status, page, size, sort, dateFrom, dateTo }) => {
                    this.loading.set(true);
                    this.error.set(false);
                    return this.eventApi
                        .listEvents(query, status, page - 1, size, sort, dateFrom, dateTo)
                        .pipe(
                            catchError(() => {
                                this.error.set(true);
                                return of(null);
                            }),
                            finalize(() => this.loading.set(false)),
                        );
                }),
                takeUntilDestroyed(),
            )
            .subscribe((result) => {
                this.result.set(result);
                if (result && this.page() > this.totalPages()) this.page.set(this.totalPages());
            });
    }

    protected setStatus(status: 'all' | 'upcoming' | 'past'): void {
        this.status.set(status);
        this.page.set(1);
    }
    protected changePageSize(event: Event): void {
        this.pageSize.set(Number((event.target as HTMLSelectElement).value));
        this.page.set(1);
    }
    protected changeSort(event: Event): void {
        this.sort.set((event.target as HTMLSelectElement).value as 'upcoming' | 'recent');
        this.page.set(1);
    }
    protected changeDateRange(range: CalendarDateRange): void {
        this.dateFrom.set(range.start);
        this.dateTo.set(range.end);
        this.page.set(1);
    }
    protected clearDateRange(): void {
        this.changeDateRange({ start: '', end: '' });
    }
    protected goToPage(page: number): void {
        if (page >= 1 && page <= this.totalPages()) this.page.set(page);
    }
    protected updateSearch(event: Event): void {
        const value = (event.target as HTMLInputElement).value;
        this.search.set(value);
        this.page.set(1);
        this.searchTerms.next(value.trim());
    }
    protected retry(): void {
        this.reload.update((value) => value + 1);
    }
    protected archiveEvent(id: string): void {
        this.archiveError.set(false);
        this.eventApi.archiveEvent(id).subscribe({
            next: () => this.retry(),
            error: () => this.archiveError.set(true),
        });
    }
    protected restoreEvent(id: string): void {
        this.restoreError.set(false);
        this.eventApi.restoreEvent(id).subscribe({
            next: () => this.retry(),
            error: () => this.restoreError.set(true),
        });
    }
    protected deleteEvent(id: string): void {
        if (!confirm('Delete this event? Linked tasks will be kept.')) return;
        this.eventApi.deleteEvent(id).subscribe({
            next: () => this.retry(),
            error: () => this.error.set(true),
        });
    }
    protected formatDate(value: string): string {
        return new Intl.DateTimeFormat(undefined, {
            month: 'short',
            day: 'numeric',
            year: 'numeric',
        }).format(new Date(value));
    }
    protected formatTime(value: string): string {
        return new Intl.DateTimeFormat(undefined, { hour: 'numeric', minute: '2-digit' }).format(
            new Date(value),
        );
    }
}
