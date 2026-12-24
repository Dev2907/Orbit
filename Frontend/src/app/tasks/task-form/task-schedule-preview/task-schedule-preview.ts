import { Component, computed, inject, input, signal } from '@angular/core';
import { takeUntilDestroyed, toObservable } from '@angular/core/rxjs-interop';
import { RouterLink } from '@angular/router';
import { catchError, distinctUntilChanged, finalize, of, switchMap } from 'rxjs';
import { CalendarApiService, CalendarDayPreview } from '../../../calendar/calendar-api.service';
import { parseDateKey } from '../../../shared/calendar-date';

@Component({
    selector: 'orbit-task-schedule-preview',
    imports: [RouterLink],
    templateUrl: './task-schedule-preview.html',
    styleUrl: './task-schedule-preview.css',
})
export class TaskSchedulePreview {
    readonly deadline = input.required<string>();
    readonly taskId = input<string | null>(null);
    private readonly api = inject(CalendarApiService);
    private readonly revision = signal(0);
    protected readonly date = computed(() => this.deadline().split('T')[0]);
    protected readonly time = computed(() => this.deadline().split('T')[1] ?? '');
    protected readonly dayLabel = computed(() => {
        const date = parseDateKey(this.date());
        return date
            ? new Intl.DateTimeFormat(undefined, {
                  weekday: 'long',
                  month: 'short',
                  day: 'numeric',
              }).format(date)
            : 'No deadline set';
    });
    protected readonly schedulePreview = signal<CalendarDayPreview | null>(null);
    protected readonly rows = computed(() => {
        const items = this.schedulePreview()?.items ?? [];
        const draft = {
            id: 'draft',
            name: 'This task',
            type: 'draft' as const,
            time: this.time() || '23:59',
        };
        return [...items, draft].sort((a, b) => (a.time ?? '').localeCompare(b.time ?? ''));
    });
    protected readonly scheduleLoading = signal(false);
    protected readonly scheduleError = signal(false);

    constructor() {
        toObservable(
            computed(() => ({
                date: this.date(),
                taskId: this.taskId(),
                revision: this.revision(),
            })),
        )
            .pipe(
                distinctUntilChanged(
                    (a, b) =>
                        a.date === b.date && a.taskId === b.taskId && a.revision === b.revision,
                ),
                switchMap(({ date, taskId }) => {
                    this.schedulePreview.set(null);
                    this.scheduleError.set(false);
                    if (!date) {
                        this.scheduleLoading.set(false);
                        return of(null);
                    }
                    this.scheduleLoading.set(true);
                    return this.api.getDayPreview(date, taskId).pipe(
                        catchError(() => {
                            this.scheduleError.set(true);
                            return of(null);
                        }),
                        finalize(() => this.scheduleLoading.set(false)),
                    );
                }),
                takeUntilDestroyed(),
            )
            .subscribe((preview) => this.schedulePreview.set(preview));
    }

    protected retrySchedule(): void {
        this.revision.update((value) => value + 1);
    }
}
