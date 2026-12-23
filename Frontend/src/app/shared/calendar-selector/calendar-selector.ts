import { Component, computed, input, output, signal } from '@angular/core';

export interface CalendarDateRange {
    start: string;
    end: string;
}

@Component({
    selector: 'orbit-calendar-selector',
    standalone: true,
    templateUrl: './calendar-selector.html',
    styleUrl: './calendar-selector.css',
})
export class CalendarSelectorComponent {
    readonly startDate = input('');
    readonly endDate = input('');
    readonly ariaLabel = input('Choose date range');
    readonly rangeSelected = output<CalendarDateRange>();

    protected readonly calendarOpen = signal(false);
    protected readonly choosingEnd = signal(false);
    protected readonly calendarMonth = signal(
        new Date(new Date().getFullYear(), new Date().getMonth(), 1),
    );
    protected readonly monthLabel = computed(() =>
        new Intl.DateTimeFormat(undefined, { month: 'long', year: 'numeric' }).format(
            this.calendarMonth(),
        ),
    );
    protected readonly calendarDays = computed(() => {
        const month = this.calendarMonth();
        // Convert Sunday-based weekdays to a Monday-first calendar.
        const offset = (month.getDay() + 6) % 7;
        const count = new Date(month.getFullYear(), month.getMonth() + 1, 0).getDate();
        return Array.from({ length: Math.ceil((offset + count) / 7) * 7 }, (_, index) => {
            const day = index - offset + 1;
            return day > 0 && day <= count
                ? this.dateKey(new Date(month.getFullYear(), month.getMonth(), day))
                : null;
        });
    });

    /** Open the calendar at the selected start month or close it. */
    protected toggleCalendar(): void {
        if (this.calendarOpen()) {
            this.calendarOpen.set(false);
            return;
        }
        const start = this.startDate();
        if (start)
            this.calendarMonth.set(
                new Date(Number(start.slice(0, 4)), Number(start.slice(5, 7)) - 1, 1),
            );
        this.choosingEnd.set(false);
        this.calendarOpen.set(true);
    }

    protected changeMonth(offset: number): void {
        const month = this.calendarMonth();
        this.calendarMonth.set(new Date(month.getFullYear(), month.getMonth() + offset, 1));
    }

    /** Select the start and end dates, emitting an ordered range. */
    protected selectDate(day: string): void {
        if (!this.choosingEnd()) {
            this.choosingEnd.set(true);
            this.rangeSelected.emit({ start: day, end: day });
            return;
        }
        const start = this.startDate() || day;
        const range = day < start ? { start: day, end: start } : { start, end: day };
        this.rangeSelected.emit(range);
        this.choosingEnd.set(false);
        this.calendarOpen.set(false);
    }

    protected dayState(day: string): string {
        const start = this.startDate();
        const end = this.endDate();
        if (day === start || day === end) return 'range-edge';
        return start && end && day > start && day < end ? 'range-between' : '';
    }

    protected dayNumber(day: string): number {
        return Number(day.slice(-2));
    }

    protected isToday(day: string): boolean {
        return day === this.dateKey(new Date());
    }

    protected get dateRangeLabel(): string {
        const start = this.startDate();
        const end = this.endDate();
        if (!start) return 'Choose date range';
        const format = (date: string) =>
            this.formatDate(date, { month: 'short', day: 'numeric', year: 'numeric' });
        return end && end !== start ? `${format(start)} – ${format(end)}` : format(start);
    }

    private dateKey(date: Date): string {
        return `${date.getFullYear()}-${String(date.getMonth() + 1).padStart(2, '0')}-${String(date.getDate()).padStart(2, '0')}`;
    }

    private formatDate(value: string, options: Intl.DateTimeFormatOptions): string {
        const [year, month, day] = value.split('-').map(Number);
        return new Intl.DateTimeFormat(undefined, options).format(new Date(year, month - 1, day));
    }
}
