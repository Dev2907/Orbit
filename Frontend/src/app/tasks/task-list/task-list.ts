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
import { TaskApiService, TaskListResponse } from '../task-api.service';
import { TaskPriority } from '../task-create-request';
import {
    CalendarDateRange,
    CalendarSelectorComponent,
} from '../../shared/calendar-selector/calendar-selector';

@Component({
    selector: 'orbit-task-list',
    imports: [RouterLink, CalendarSelectorComponent, ListItemMenu],
    templateUrl: './task-list.html',
    styleUrl: './task-list.css',
})
export class TaskListPage {
    private readonly taskApi = inject(TaskApiService);
    private readonly searchTerms = new Subject<string>();
    protected readonly search = signal('');
    private readonly query = signal('');
    protected readonly status = signal<'all' | 'open' | 'completed'>('all');
    protected readonly pageSize = signal(10);
    protected readonly sort = signal<'created' | 'deadline' | 'priority'>('created');
    protected readonly deadlineFrom = signal('');
    protected readonly deadlineTo = signal('');
    protected readonly page = signal(1);
    private readonly reload = signal(0);
    protected readonly loading = signal(false);
    protected readonly error = signal(false);
    protected readonly archiveError = signal(false);
    protected readonly restoreError = signal(false);
    protected readonly result = signal<TaskListResponse | null>(null);
    protected readonly tasks = computed(() => this.result()?.tasks ?? []);
    protected readonly openCount = computed(() => this.result()?.openCount ?? 0);
    protected readonly doneCount = computed(() => this.result()?.completedCount ?? 0);
    protected readonly allCount = computed(() => this.result()?.allCount ?? 0);
    protected readonly total = computed(() => this.result()?.total ?? 0);
    protected readonly totalPages = computed(() =>
        Math.max(1, Math.ceil(this.total() / this.pageSize())),
    );
    protected readonly pageNumbers = computed(() =>
        Array.from({ length: this.totalPages() }, (_, index) => index + 1),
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
        deadlineFrom: this.deadlineFrom(),
        deadlineTo: this.deadlineTo(),
        reload: this.reload(),
    }));

    constructor() {
        this.searchTerms
            .pipe(debounceTime(250), distinctUntilChanged(), takeUntilDestroyed())
            .subscribe((query) => this.query.set(query));
        // Cancel the previous request when the filters or page change.
        toObservable(this.request)
            .pipe(
                switchMap(({ query, status, page, size, sort, deadlineFrom, deadlineTo }) => {
                    this.loading.set(true);
                    this.error.set(false);
                    return this.taskApi
                        .listTasks(query, status, page - 1, size, sort, deadlineFrom, deadlineTo)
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

    protected setStatus(status: 'all' | 'open' | 'completed'): void {
        this.status.set(status);
        this.page.set(1);
    }

    protected changePageSize(event: Event): void {
        this.pageSize.set(Number((event.target as HTMLSelectElement).value));
        this.page.set(1);
    }

    protected changeSort(event: Event): void {
        this.sort.set(
            (event.target as HTMLSelectElement).value as 'created' | 'deadline' | 'priority',
        );
        this.page.set(1);
    }

    protected changeDeadline(range: CalendarDateRange): void {
        this.deadlineFrom.set(range.start);
        this.deadlineTo.set(range.end);
        this.page.set(1);
    }

    protected clearDeadline(): void {
        this.changeDeadline({ start: '', end: '' });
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

    protected toggleTask(id: string, completed: boolean, event: Event): void {
        this.taskApi.setCompletion(id, completed).subscribe({
            next: () => this.reload.update((value) => value + 1),
            error: () => {
                this.error.set(true);
                (event.target as HTMLInputElement).checked = !completed;
            },
        });
    }

    protected retry(): void {
        this.reload.update((value) => value + 1);
    }

    protected archiveTask(id: string): void {
        this.archiveError.set(false);
        this.taskApi.archiveTask(id).subscribe({
            next: () => this.retry(),
            error: () => this.archiveError.set(true),
        });
    }

    protected restoreTask(id: string): void {
        this.restoreError.set(false);
        this.taskApi.restoreTask(id).subscribe({
            next: () => this.retry(),
            error: () => this.restoreError.set(true),
        });
    }

    protected deleteTask(id: string): void {
        if (!confirm('Delete this task? This cannot be undone.')) return;
        this.taskApi.deleteTask(id).subscribe({
            next: () => this.retry(),
            error: () => this.error.set(true),
        });
    }

    protected priorityLabel(priority: TaskPriority): string {
        return { 1: 'Low', 2: 'Medium', 3: 'High' }[priority];
    }

    protected formatDeadline(deadline: string | null): string {
        if (!deadline) return 'No deadline';
        return new Intl.DateTimeFormat(undefined, {
            month: 'short',
            day: 'numeric',
            year: 'numeric',
        }).format(new Date(deadline));
    }
}
