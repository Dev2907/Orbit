import { Component, computed, inject, signal } from '@angular/core';
import { toSignal } from '@angular/core/rxjs-interop';
import { HttpErrorResponse } from '@angular/common/http';
import {
    FormArray,
    FormBuilder,
    FormControl,
    FormGroup,
    ReactiveFormsModule,
    Validators,
} from '@angular/forms';
import { ActivatedRoute, Router, RouterLink } from '@angular/router';
import { EventApiService } from '../event-api.service';
import { EventCreateRequest, EventResponse } from '../event-contracts';
import {
    CalendarDateRange,
    CalendarSelectorComponent,
} from '../../shared/calendar-selector/calendar-selector';

interface PrepTaskDraft {
    id?: string;
    name: string;
    completed: boolean;
}

type EventLinkGroup = FormGroup<{
    label: FormControl<string>;
    url: FormControl<string>;
}>;

@Component({
    selector: 'orbit-event-form',
    imports: [ReactiveFormsModule, RouterLink, CalendarSelectorComponent],
    styleUrl: './event-form.css',
    templateUrl: './event-form.html',
})
export class EventFormPage {
    private readonly formBuilder = inject(FormBuilder);
    private readonly router = inject(Router);
    private readonly route = inject(ActivatedRoute);
    private readonly eventApi = inject(EventApiService);
    private lastTimedValues = { startsAt: '09:00', endsAt: '10:00' };
    protected readonly saving = signal(false);
    protected readonly saveError = signal('');
    protected readonly rangeError = signal('');
    protected readonly createdEvent = signal<EventResponse | null>(null);
    protected readonly deleting = signal(false);

    protected deleteEvent(): void {
        const event = this.createdEvent();
        if (!event || this.deleting() || !confirm('Delete this event? Linked tasks will be kept.'))
            return;
        this.deleting.set(true);
        this.eventApi.deleteEvent(event.id).subscribe({
            next: () => {
                void this.router.navigate(['/events']);
            },
            error: () => {
                this.deleting.set(false);
                this.saveError.set('Could not delete the event. Please try again.');
            },
        });
    }
    private readonly savedSnapshot = signal<string | null>(null);
    protected readonly tags = signal<string[]>([]);
    protected readonly tagDraft = signal('');
    protected readonly prepTasks = signal<PrepTaskDraft[]>([]);
    protected readonly prepTaskDraft = signal('');
    protected readonly addingPrepTask = signal(false);
    protected readonly form = this.formBuilder.group({
        name: this.formBuilder.nonNullable.control('', [
            Validators.required,
            Validators.maxLength(120),
        ]),
        startsAt: this.formBuilder.nonNullable.control('', Validators.required),
        endsAt: this.formBuilder.nonNullable.control('', Validators.required),
        allDay: this.formBuilder.nonNullable.control(false),
        details: this.formBuilder.nonNullable.control('', Validators.maxLength(2000)),
        remindBeforeMinutes: this.formBuilder.control<number | null>(30),
        links: this.formBuilder.array([this.createLinkGroup()]),
    });
    private readonly formChanges = toSignal(this.form.valueChanges, { initialValue: null });
    protected readonly isDirty = computed(() => {
        this.formChanges();
        return this.savedSnapshot() === null || this.savedSnapshot() !== this.draftSnapshot();
    });
    protected readonly canSave = computed(() => {
        this.formChanges();
        return (
            !this.saving() &&
            this.form.valid &&
            Boolean(this.form.controls.name.value.trim()) &&
            this.isDirty()
        );
    });
    protected readonly saveStatus = computed(() => {
        if (this.saving()) return 'Saving to cloud…';
        if (this.savedSnapshot() === null) return 'Not saved yet';
        return this.isDirty() ? 'Unsaved changes' : 'Saved to cloud';
    });
    protected readonly isSaved = computed(() => this.savedSnapshot() !== null && !this.isDirty());

    constructor() {
        const eventId = this.route.snapshot.paramMap.get('eventId');
        if (eventId) this.loadEvent(eventId);
        else {
            const name = this.route.snapshot.queryParamMap?.get('name')?.trim().slice(0, 120);
            if (name) this.form.controls.name.setValue(name);
        }
    }

    protected get links(): FormArray<EventLinkGroup> {
        return this.form.controls.links;
    }
    /** Apply the selected date range to the event start and end. */
    protected onDateRangeSelected(range: CalendarDateRange): void {
        const { startsAt, endsAt, allDay } = this.form.controls;
        const withTime = (date: string, current: string, fallback: string) =>
            allDay.value ? date : `${date}T${current.slice(11, 16) || fallback}`;
        startsAt.setValue(withTime(range.start, startsAt.value, this.lastTimedValues.startsAt));
        endsAt.setValue(withTime(range.end, endsAt.value, this.lastTimedValues.endsAt));
        this.rangeError.set('');
    }
    protected setTime(key: 'startsAt' | 'endsAt', event: Event): void {
        const time = (event.target as HTMLInputElement).value;
        this.lastTimedValues[key] = time;
        const control = this.form.controls[key];
        if (control.value) control.setValue(`${control.value.slice(0, 10)}T${time}`);
    }
    protected timeValue(key: 'startsAt' | 'endsAt'): string {
        return this.form.controls[key].value.slice(11, 16) || this.lastTimedValues[key];
    }
    protected get canAddLink(): boolean {
        return this.links.length < 3;
    }
    protected get openPrepTaskCount(): number {
        return this.prepTasks().filter((task) => !task.completed).length;
    }
    protected get previewDate(): string {
        const startsAt = this.form.controls.startsAt.value;
        const endsAt = this.form.controls.endsAt.value;
        const start = startsAt.slice(0, 10);
        const end = endsAt.slice(0, 10);
        if (!start) return 'Choose an event date';
        const startLabel = this.formatDate(start, {
            weekday: 'long',
            month: 'long',
            day: 'numeric',
        });
        if (!end || start === end) return startLabel;
        return `${startLabel} – ${this.formatDate(end, { month: 'long', day: 'numeric' })}`;
    }
    protected get previewTime(): string {
        if (this.form.controls.allDay.value) return 'All day';
        const startsAt = this.form.controls.startsAt.value;
        const endsAt = this.form.controls.endsAt.value;
        if (!startsAt || !endsAt) return 'Set event time';
        return `${this.formatTime(startsAt.slice(11, 16))} – ${this.formatTime(endsAt.slice(11, 16))}`;
    }
    protected get previewReminder(): string {
        const minutes = this.form.controls.remindBeforeMinutes.value;
        if (minutes === null) return 'No reminder';
        if (minutes < 60) return `${minutes} minutes before`;
        if (minutes === 60) return '1 hour before';
        if (minutes === 1440) return '1 day before';
        if (minutes === 10080) return '1 week before';
        return `${minutes / 60} hours before`;
    }

    protected addLink(): void {
        if (this.canAddLink) this.links.push(this.createLinkGroup());
    }

    protected removeLink(index: number): void {
        this.links.removeAt(index);
    }

    protected updateTagDraft(event: Event): void {
        this.tagDraft.set((event.target as HTMLInputElement).value);
    }

    protected addTags(): void {
        const requested = this.tagDraft()
            .split(',')
            .map((tag) => tag.trim())
            .filter(Boolean);
        this.tags.update((current) => {
            const seen = new Set(current.map((tag) => tag.toLocaleLowerCase()));
            return [
                ...current,
                ...requested.filter((tag) => {
                    const key = tag.toLocaleLowerCase();
                    if (seen.has(key)) return false;
                    seen.add(key);
                    return true;
                }),
            ];
        });
        this.tagDraft.set('');
    }

    protected removeTag(tagToRemove: string): void {
        this.tags.update((current) => current.filter((tag) => tag !== tagToRemove));
    }

    protected showPrepTaskInput(): void {
        this.addingPrepTask.set(true);
    }

    protected updatePrepTaskDraft(event: Event): void {
        this.prepTaskDraft.set((event.target as HTMLInputElement).value);
    }

    protected addPrepTask(): void {
        const name = this.prepTaskDraft().trim();
        if (!name) return;
        this.prepTasks.update((tasks) => [...tasks, { name, completed: false }]);
        this.cancelPrepTask();
    }

    protected cancelPrepTask(): void {
        this.prepTaskDraft.set('');
        this.addingPrepTask.set(false);
    }

    protected togglePrepTask(index: number): void {
        this.prepTasks.update((tasks) =>
            tasks.map((task, taskIndex) =>
                taskIndex === index ? { ...task, completed: !task.completed } : task,
            ),
        );
    }

    /** Switch between date-only and timed event inputs. */
    protected setAllDay(event: Event): void {
        const allDay = (event.target as HTMLInputElement).checked;
        for (const [key, defaultTime] of [
            ['startsAt', '09:00'],
            ['endsAt', '10:00'],
        ] as const) {
            const control = this.form.controls[key];
            const currentValue = control.value;
            if (!currentValue) continue;

            if (allDay) {
                if (currentValue.length > 10)
                    this.lastTimedValues[key] = currentValue.slice(11, 16) || defaultTime;
                control.setValue(currentValue.slice(0, 10));
            } else if (currentValue.length === 10) {
                control.setValue(`${currentValue}T${this.lastTimedValues[key] || defaultTime}`);
            }
        }
        this.form.controls.allDay.setValue(allDay);
    }

    protected cancel(): void {
        void this.router.navigateByUrl('/calendar');
    }

    /** Create or update the event after validating the form. */
    protected saveEvent(): void {
        if (this.saving()) return;
        this.form.markAllAsTouched();
        this.rangeError.set('');
        this.saveError.set('');
        this.form.controls.name.setValue(this.form.controls.name.value.trim());

        if (this.form.invalid) return;

        const value = this.form.getRawValue();
        if (this.hasIncompleteLinks()) return;

        let startsAt: Date;
        let endsAt: Date;
        if (value.allDay) {
            startsAt = this.toLocalDateTime(value.startsAt.slice(0, 10), '00:00');
            endsAt = this.toLocalDateTime(value.endsAt.slice(0, 10), '23:59:59.999');
        } else {
            startsAt = new Date(value.startsAt);
            endsAt = new Date(value.endsAt);
        }
        if (endsAt.getTime() <= startsAt.getTime()) {
            this.rangeError.set('The end of the event must be after it starts.');
            return;
        }

        const request: EventCreateRequest = {
            name: value.name,
            details: value.details.trim(),
            startsAt: startsAt.toISOString(),
            endsAt: endsAt.toISOString(),
            remindBeforeMinutes: value.remindBeforeMinutes,
            tags: this.tags(),
            prepTasks: this.prepTasks(),
            links: value.links
                .map(({ label, url }) => ({ label: label.trim(), url: url.trim() }))
                .filter((link) => link.url),
        };

        const draftSnapshot = this.draftSnapshot();
        const submittedPrepTasks = this.prepTasks();
        const savedEvent = this.createdEvent();
        this.saving.set(true);
        const save = savedEvent
            ? this.eventApi.updateEvent(savedEvent.id, request)
            : this.eventApi.createEvent(request);
        save.subscribe({
            next: (event) => {
                this.saving.set(false);
                this.createdEvent.set(event);
                this.prepTasks.update((current) =>
                    current.map((task, index) =>
                        index < submittedPrepTasks.length && !task.id
                            ? { ...task, id: event.prepTasks[index]?.id }
                            : task,
                    ),
                );
                const savedPrepTasks = submittedPrepTasks.map((task, index) => ({
                    ...task,
                    id: task.id ?? event.prepTasks[index]?.id,
                }));
                this.savedSnapshot.set(
                    this.snapshotOf(
                        JSON.parse(draftSnapshot) as {
                            form: unknown;
                            tags: string[];
                            prepTasks: PrepTaskDraft[];
                        },
                        savedPrepTasks,
                    ),
                );
                if (!savedEvent)
                    void this.router.navigate(['/events', event.id]).catch(() => undefined);
            },
            error: (error: unknown) => {
                this.saving.set(false);
                if (
                    error instanceof HttpErrorResponse &&
                    error.status === 400 &&
                    error.error?.code === 'INVALID_EVENT_TIME_RANGE'
                ) {
                    this.rangeError.set(
                        error.error.message || 'The end of the event must be after it starts.',
                    );
                    return;
                }
                this.saveError.set(this.getSaveError(error));
            },
        });
    }

    private loadEvent(eventId: string): void {
        this.eventApi.getEvent(eventId).subscribe({
            next: (event) => this.populateEvent(event),
            error: (error: unknown) => this.saveError.set(this.getSaveError(error)),
        });
    }

    /** Populate the form from the saved event. */
    private populateEvent(event: EventResponse): void {
        const startsAt = this.toDateTimeLocal(event.startsAt);
        const endsAt = this.toDateTimeLocal(event.endsAt);
        const allDay = startsAt.endsWith('T00:00') && endsAt.endsWith('T23:59');
        this.form.patchValue({
            name: event.name,
            details: event.details ?? '',
            startsAt: allDay ? startsAt.slice(0, 10) : startsAt,
            endsAt: allDay ? endsAt.slice(0, 10) : endsAt,
            allDay,
            remindBeforeMinutes: event.remindBeforeMinutes,
        });
        this.tags.set(event.tags ?? []);
        this.prepTasks.set(
            (event.prepTasks ?? []).map((task) => ({
                id: task.id,
                name: task.name,
                completed: task.completed,
            })),
        );
        this.links.clear();
        for (const link of event.links ?? []) {
            this.links.push(
                this.formBuilder.group({
                    label: this.formBuilder.nonNullable.control(link.label ?? ''),
                    url: this.formBuilder.nonNullable.control(
                        link.url ?? '',
                        Validators.pattern(/^https?:\/\/\S+$/),
                    ),
                }),
            );
        }
        if (this.links.length === 0) this.links.push(this.createLinkGroup());
        this.createdEvent.set(event);
        this.savedSnapshot.set(this.draftSnapshot());
    }

    private toDateTimeLocal(value: string): string {
        const date = new Date(value);
        if (!Number.isFinite(date.getTime())) return '';
        const pad = (part: number) => String(part).padStart(2, '0');
        return `${date.getFullYear()}-${pad(date.getMonth() + 1)}-${pad(date.getDate())}T${pad(date.getHours())}:${pad(date.getMinutes())}`;
    }

    private getSaveError(error: unknown): string {
        if (error instanceof HttpErrorResponse && error.status === 0) {
            return 'Could not reach the server. Check your connection and try again.';
        }
        if (error instanceof HttpErrorResponse && error.status === 401) {
            return 'Your sign-in may have expired. Sign in again and retry.';
        }
        if (error instanceof HttpErrorResponse && error.status === 400) {
            const body = error.error as { message?: string; fieldErrors?: Record<string, string> };
            const fieldMessages = Object.values(body.fieldErrors ?? {}).filter(Boolean);
            return (
                fieldMessages.join(' ') ||
                body.message ||
                'Some event details are invalid. Review the form and try again.'
            );
        }
        return 'Could not save the event. Please try again.';
    }

    private toLocalDateTime(date: string, time: string): Date {
        return new Date(`${date}T${time || '00:00'}`);
    }

    private formatDate(value: string, options: Intl.DateTimeFormatOptions): string {
        const [year, month, day] = value.split('-').map(Number);
        return new Intl.DateTimeFormat(undefined, options).format(new Date(year, month - 1, day));
    }

    private formatTime(value: string): string {
        const [hours, minutes] = value.split(':').map(Number);
        return new Intl.DateTimeFormat(undefined, { hour: 'numeric', minute: '2-digit' }).format(
            new Date(2000, 0, 1, hours, minutes),
        );
    }

    private createLinkGroup() {
        return this.formBuilder.group({
            label: this.formBuilder.nonNullable.control(''),
            url: this.formBuilder.nonNullable.control('', Validators.pattern(/^https?:\/\/\S+$/)),
        });
    }

    protected hasIncompleteLinks(): boolean {
        return this.links.controls.some(
            ({ controls }) =>
                Boolean(controls.label.value.trim()) !== Boolean(controls.url.value.trim()),
        );
    }

    /** Serialize the draft to detect unsaved changes. */
    private draftSnapshot(): string {
        return this.snapshotOf(
            {
                form: this.form.getRawValue(),
                tags: this.tags(),
                prepTasks: this.prepTasks(),
            },
            this.prepTasks(),
        );
    }

    /** Serialize form values, tags, and related tasks for comparison. */
    private snapshotOf(
        draft: { form: unknown; tags: string[]; prepTasks: PrepTaskDraft[] },
        prepTasks: PrepTaskDraft[],
    ): string {
        return JSON.stringify({ ...draft, prepTasks });
    }
}
