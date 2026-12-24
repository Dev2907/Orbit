import { Component, computed, inject, signal } from '@angular/core';
import { takeUntilDestroyed, toObservable, toSignal } from '@angular/core/rxjs-interop';
import { ActivatedRoute, Router, RouterLink } from '@angular/router';
import { catchError, EMPTY, finalize, map, switchMap } from 'rxjs';
import { dateKey, parseDateKey, shiftDate } from '../shared/calendar-date';
import {
    CalendarApiService,
    CalendarDay,
    CalendarSpan,
    CalendarSummary,
    CalendarUpcoming,
} from './calendar-api.service';

@Component({
    selector: 'orbit-calendar-page',
    imports: [RouterLink],
    templateUrl: './calendar-page.html',
    styleUrl: './calendar-page.css',
})
export class CalendarPage {
    private readonly route = inject(ActivatedRoute);
    private readonly router = inject(Router);
    private readonly api = inject(CalendarApiService);
    private readonly revision = signal(0);
    protected readonly today = dateKey(new Date());
    protected readonly month = toSignal(
        this.route.queryParamMap.pipe(
            map((params) => {
                const requested = params.get('month');
                return requested && parseDateKey(`${requested}-01`)
                    ? `${requested}-01`
                    : `${this.today.slice(0, 7)}-01`;
            }),
        ),
        { initialValue: `${this.today.slice(0, 7)}-01` },
    );
    protected readonly weekdays = ['Mon', 'Tue', 'Wed', 'Thu', 'Fri', 'Sat', 'Sun'];
    protected readonly loading = signal(false);
    protected readonly error = signal(false);
    private readonly entries = signal<CalendarDay[]>([]);
    private readonly spans = signal<CalendarSpan[]>([]);
    protected readonly summary = signal<CalendarSummary | null>(null);
    protected readonly captureDraft = signal('');
    protected readonly summaryDate = computed(() => {
        const date = parseDateKey(this.summary()?.date ?? this.today)!;
        return new Intl.DateTimeFormat(undefined, {
            weekday: 'long',
            month: 'short',
            day: 'numeric',
        }).format(date);
    });
    protected readonly shortSummaryDate = computed(() => {
        const date = parseDateKey(this.summary()?.date ?? this.today)!;
        return new Intl.DateTimeFormat(undefined, { weekday: 'short', day: 'numeric' }).format(
            date,
        );
    });
    protected readonly monthLabel = computed(() =>
        new Intl.DateTimeFormat(undefined, { month: 'long', year: 'numeric' }).format(
            parseDateKey(this.month())!,
        ),
    );
    private readonly range = computed(() => {
        const first = parseDateKey(this.month())!;
        const offset = (first.getDay() + 6) % 7;
        const monthLength = new Date(first.getFullYear(), first.getMonth() + 1, 0).getDate();
        return {
            start: shiftDate(this.month(), -offset),
            days: Math.ceil((offset + monthLength) / 7) * 7,
            revision: this.revision(),
        };
    });
    protected readonly days = computed(() => {
        const { start, days } = this.range();
        const entries = new Map(this.entries().map((day) => [day.date, day]));
        const label = new Intl.DateTimeFormat(undefined, { dateStyle: 'full' });
        return Array.from({ length: days }, (_, index) => {
            const date = shiftDate(start, index);
            const entry = entries.get(date);
            return {
                date,
                number: Number(date.slice(-2)),
                label: label.format(parseDateKey(date)!),
                inMonth: date.slice(0, 7) === this.month().slice(0, 7),
                items: entry?.items ?? [],
                total: entry?.total ?? 0,
                spanCount: this.spans().filter((span) => span.start <= date && date <= span.end)
                    .length,
            };
        });
    });
    protected readonly weeks = computed(() => {
        const days = this.days();
        const spans = this.spans();
        return Array.from({ length: days.length / 7 }, (_, index) => {
            const week = days.slice(index * 7, index * 7 + 7);
            const segments = spans
                .flatMap((span) => {
                    const covered = week
                        .map((day, column) => ({ day, column }))
                        .filter(({ day }) => day.date >= span.start && day.date <= span.end);
                    if (!covered.length) return [];
                    const first = covered[0];
                    const last = covered[covered.length - 1];
                    return [
                        {
                            ...span,
                            column: first.column + 1,
                            endColumn: last.column + 2,
                            startsHere: first.day.date === span.start,
                            endsHere: last.day.date === span.end,
                            lane: 0,
                        },
                    ];
                })
                .sort(
                    (a, b) =>
                        a.column - b.column ||
                        b.endColumn - a.endColumn ||
                        a.id.localeCompare(b.id),
                );
            const laneEnds: number[] = [];
            for (const segment of segments) {
                let lane = laneEnds.findIndex((end) => end <= segment.column);
                if (lane === -1) lane = laneEnds.length;
                laneEnds[lane] = segment.endColumn;
                segment.lane = lane;
            }
            return { days: week, segments, lanes: laneEnds.length };
        });
    });

    constructor() {
        toObservable(this.range)
            .pipe(
                switchMap(({ start, days }) => {
                    this.loading.set(true);
                    this.error.set(false);
                    this.entries.set([]);
                    this.spans.set([]);
                    this.summary.set(null);
                    return this.api.getRange(start, days).pipe(
                        catchError(() => {
                            this.error.set(true);
                            return EMPTY;
                        }),
                        finalize(() => this.loading.set(false)),
                    );
                }),
                takeUntilDestroyed(),
            )
            .subscribe((result) => {
                this.entries.set(result.days);
                this.spans.set(result.spans ?? []);
                this.summary.set(result.summary);
            });
    }

    protected changeMonth(offset: number): void {
        const current = parseDateKey(this.month())!;
        const next = new Date(current.getFullYear(), current.getMonth() + offset, 1);
        void this.router.navigate(['/calendar'], {
            queryParams: { month: dateKey(next).slice(0, 7) },
        });
    }

    protected goToday(): void {
        void this.router.navigate(['/calendar']);
    }

    protected retry(): void {
        this.revision.update((value) => value + 1);
    }

    protected updateCapture(event: Event): void {
        this.captureDraft.set((event.target as HTMLInputElement).value);
    }

    protected capture(type: 'task' | 'event', event?: Event): void {
        event?.preventDefault();
        const name = this.captureDraft().trim();
        if (!name) return;
        void this.router.navigate([type === 'task' ? '/tasks/new' : '/events/new'], {
            queryParams: { name },
        });
    }

    protected upcomingLabel(item: CalendarUpcoming): string {
        if (item.ongoing) return 'Event · Ongoing';
        const day =
            item.date === this.summary()?.date
                ? 'Today'
                : new Intl.DateTimeFormat(undefined, { month: 'short', day: 'numeric' }).format(
                      parseDateKey(item.date)!,
                  );
        return item.type === 'task'
            ? `Task · Due ${day} at ${item.time}`
            : `Event · ${day} at ${item.time}`;
    }
}
