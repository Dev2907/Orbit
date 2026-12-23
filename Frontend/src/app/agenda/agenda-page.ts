import { Component, computed, DestroyRef, inject, signal } from '@angular/core';
import { NgTemplateOutlet } from '@angular/common';
import { takeUntilDestroyed, toObservable, toSignal } from '@angular/core/rxjs-interop';
import { ActivatedRoute, Router, RouterLink } from '@angular/router';
import { EMPTY, Subject, catchError, finalize, map, startWith, switchMap, tap } from 'rxjs';
import { AgendaApiService } from './agenda-api.service';
import { EventListItem } from '../events/event-api.service';
import { TaskApiService, TaskListItem } from '../tasks/task-api.service';
import { dateKey, parseDateKey, shiftDate } from '../shared/calendar-date';

type AgendaFilter = 'all' | 'tasks' | 'events';
type AgendaItem =
    | { type: 'task'; time: string; task: TaskListItem }
    | { type: 'event'; time: string; event: EventListItem };

@Component({
    selector: 'orbit-agenda-page',
    imports: [RouterLink, NgTemplateOutlet],
    templateUrl: './agenda-page.html',
    styleUrl: './agenda-page.css',
})
export class AgendaPage {
    private readonly route = inject(ActivatedRoute);
    private readonly router = inject(Router);
    private readonly taskApi = inject(TaskApiService);
    private readonly agendaApi = inject(AgendaApiService);
    private readonly loadNext = new Subject<void>();
    private readonly revision = signal(0);
    protected readonly today = dateKey(new Date());
    protected readonly date = toSignal(
        this.route.queryParamMap.pipe(
            map((params) => {
                const value = params.get('date');
                return parseDateKey(value) ? value! : this.today;
            }),
        ),
        { initialValue: this.today },
    );
    protected readonly filter = signal<AgendaFilter>('all');
    protected readonly loading = signal(false);
    protected readonly error = signal(false);
    protected readonly actionError = signal(false);
    protected readonly pendingTask = signal<string | null>(null);
    protected readonly tasks = signal<TaskListItem[]>([]);
    protected readonly events = signal<EventListItem[]>([]);
    private readonly relatedTasks = signal<TaskListItem[]>([]);
    protected readonly tasksByEvent = computed(() => {
        const grouped = new Map<string, TaskListItem[]>();
        for (const task of this.relatedTasks()) {
            if (task.eventId)
                grouped.set(task.eventId, [...(grouped.get(task.eventId) ?? []), task]);
        }
        return grouped;
    });
    protected readonly taskTotal = signal(0);
    protected readonly completed = signal(0);
    protected readonly eventTotal = signal(0);
    protected readonly hasMore = signal(false);
    protected readonly heading = computed(() =>
        new Intl.DateTimeFormat(undefined, {
            weekday: 'long',
            month: 'long',
            day: 'numeric',
        }).format(parseDateKey(this.date())!),
    );
    protected readonly mobileHeading = computed(() =>
        new Intl.DateTimeFormat(undefined, {
            weekday: 'long',
            month: 'short',
            day: 'numeric',
        }).format(parseDateKey(this.date())!),
    );
    protected readonly items = computed<AgendaItem[]>(() => {
        const tasks: AgendaItem[] = this.tasks()
            .filter((task) => !!task.deadline)
            .map((task) => ({ type: 'task', time: task.deadline!, task }));
        const events: AgendaItem[] = this.events().map((event) => ({
            type: 'event',
            time: event.startsAt,
            event,
        }));
        return [...tasks, ...events].sort(
            (a, b) => Date.parse(a.time) - Date.parse(b.time) || a.type.localeCompare(b.type),
        );
    });
    protected readonly visibleItems = computed(() => {
        const filter = this.filter();
        if (filter !== 'all') {
            return this.items().filter(
                (item) => item.type === (filter === 'tasks' ? 'task' : 'event'),
            );
        }
        // Linked tasks appear under their event in the combined view.
        const eventIds = new Set(this.events().map((event) => event.id));
        return this.items().filter(
            (item) => item.type === 'event' || !eventIds.has(item.task.eventId ?? ''),
        );
    });
    protected readonly progress = computed(() =>
        this.taskTotal() ? Math.round((this.completed() * 100) / this.taskTotal()) : 0,
    );
    protected readonly reminder = computed(() => {
        const reminders = this.items().flatMap((item) => {
            const minutes =
                item.type === 'task'
                    ? item.task.remindBeforeMinutes
                    : item.event.remindBeforeMinutes;
            if (minutes == null) return [];
            const at = new Date(Date.parse(item.time) - minutes * 60_000);
            const name = item.type === 'task' ? item.task.name : item.event.name;
            return [{ at, name, minutes }];
        });
        return reminders.sort((a, b) => a.at.getTime() - b.at.getTime())[0] ?? null;
    });

    constructor() {
        toObservable(computed(() => ({ date: this.date(), revision: this.revision() })))
            .pipe(
                switchMap(({ date }) => {
                    this.resetAgenda();
                    let page = 0;
                    return this.loadNext.pipe(
                        startWith(undefined),
                        switchMap(() => {
                            this.loading.set(true);
                            this.error.set(false);
                            return this.agendaApi.getDay(date, page).pipe(
                                tap((result) => {
                                    this.tasks.update((tasks) => [...tasks, ...result.tasks]);
                                    this.events.update((events) => [...events, ...result.events]);
                                    this.relatedTasks.update((tasks) => [
                                        ...tasks,
                                        ...result.relatedTasks,
                                    ]);
                                    this.taskTotal.set(result.taskTotal);
                                    this.completed.set(result.completed);
                                    this.eventTotal.set(result.eventTotal);
                                    this.hasMore.set(result.hasMore);
                                    page++;
                                }),
                                catchError(() => {
                                    this.error.set(true);
                                    return EMPTY;
                                }),
                                finalize(() => this.loading.set(false)),
                            );
                        }),
                    );
                }),
                takeUntilDestroyed(),
            )
            .subscribe();
    }

    /** Clear the loaded agenda before fetching a date or retrying. */
    private resetAgenda(): void {
        this.tasks.set([]);
        this.events.set([]);
        this.relatedTasks.set([]);
        this.taskTotal.set(0);
        this.completed.set(0);
        this.eventTotal.set(0);
        this.hasMore.set(false);
        this.error.set(false);
    }

    protected changeDay(offset: number): void {
        void this.router.navigate(['/agenda'], {
            queryParams: { date: shiftDate(this.date(), offset) },
        });
    }

    protected goToday(): void {
        void this.router.navigate(['/agenda']);
    }

    protected selectDate(event: Event): void {
        const value = (event.target as HTMLInputElement).value;
        if (parseDateKey(value)) {
            void this.router.navigate(['/agenda'], { queryParams: { date: value } });
        }
    }

    protected more(): void {
        if (!this.loading()) this.loadNext.next();
    }
    protected retry(): void {
        this.revision.update((value) => value + 1);
    }

    /** Update task completion and restore the previous state if the request fails. */
    protected toggleTask(task: TaskListItem, event: Event): void {
        const checkbox = event.target as HTMLInputElement;
        this.pendingTask.set(task.id);
        this.actionError.set(false);
        this.taskApi
            .setCompletion(task.id, checkbox.checked)
            .pipe(
                finalize(() => this.pendingTask.set(null)),
                takeUntilDestroyed(this.destroyRef),
            )
            .subscribe({
                next: () => this.retry(),
                error: () => {
                    checkbox.checked = task.status === 'COMPLETED';
                    this.actionError.set(true);
                },
            });
    }

    private readonly destroyRef = inject(DestroyRef);

    /** Format the time or continuation label for an agenda entry. */
    protected timeLabel(item: AgendaItem): string {
        const date = new Date(item.time);
        if (item.type === 'event' && date.getHours() === 0 && date.getMinutes() === 0) {
            const end = new Date(item.event.endsAt);
            if (
                dateKey(date) === this.date() &&
                dateKey(end) === this.date() &&
                end.getHours() === 23 &&
                end.getMinutes() === 59
            )
                return 'All day';
        }
        if (item.type === 'event' && dateKey(date) < this.date()) return 'Continues';
        return new Intl.DateTimeFormat(undefined, {
            hour: '2-digit',
            minute: '2-digit',
            hourCycle: 'h23',
        }).format(date);
    }

    protected priorityLabel(priority: number): string {
        return ({ 1: 'Low', 2: 'Medium', 3: 'High' } as Record<number, string>)[priority] ?? '';
    }

    protected reminderLabel(at: Date): string {
        return new Intl.DateTimeFormat(undefined, {
            month: 'short',
            day: 'numeric',
            hour: 'numeric',
            minute: '2-digit',
        }).format(at);
    }

    protected eventEndLabel(value: string): string {
        return this.reminderLabel(new Date(value));
    }
}
