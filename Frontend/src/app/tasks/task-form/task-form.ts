import { Component, computed, inject, signal } from '@angular/core';
import { takeUntilDestroyed, toSignal } from '@angular/core/rxjs-interop';
import { HttpErrorResponse } from '@angular/common/http';
import { FormBuilder, ReactiveFormsModule, Validators } from '@angular/forms';
import { ActivatedRoute, Router } from '@angular/router';
import { RouterLink } from '@angular/router';
import { TaskCreateRequest, TaskPriority, TaskResponse } from '../task-create-request';
import { TaskApiService } from '../task-api.service';
import { EventApiService } from '../../events/event-api.service';
import { EventOption } from '../../events/event-option';
import { TaskSchedulePreview } from './task-schedule-preview/task-schedule-preview';
import {
    catchError,
    distinctUntilChanged,
    finalize,
    map,
    of,
    Subject,
    switchMap,
    timer,
} from 'rxjs';

@Component({
    selector: 'orbit-task-form',
    imports: [ReactiveFormsModule, RouterLink, TaskSchedulePreview],
    styleUrl: './task-form.css',
    templateUrl: './task-form.html',
})
export class TaskFormPage {
    private readonly formBuilder = inject(FormBuilder);
    private readonly router = inject(Router);
    private readonly route = inject(ActivatedRoute);
    private readonly taskApi = inject(TaskApiService);
    private readonly eventApi = inject(EventApiService);
    protected readonly saving = signal(false);
    private readonly taskLoading = signal(false);
    private readonly taskLoadFailed = signal(false);
    protected readonly saveError = signal('');
    protected readonly createdTask = signal<TaskResponse | null>(null);
    protected readonly deleting = signal(false);

    protected deleteTask(): void {
        const task = this.createdTask();
        if (!task || this.deleting() || !confirm('Delete this task? This cannot be undone.'))
            return;
        this.deleting.set(true);
        this.taskApi.deleteTask(task.id).subscribe({
            next: () => {
                void this.router.navigate(['/tasks']);
            },
            error: () => {
                this.deleting.set(false);
                this.saveError.set('Could not delete the task. Please try again.');
            },
        });
    }
    private readonly savedSnapshot = signal<string | null>(null);
    protected readonly tags = signal<string[]>([]);
    protected readonly tagDraft = signal('');
    protected readonly availableTags = signal<string[]>([]);
    protected readonly availableEvents = signal<EventOption[]>([]);
    protected readonly eventLoadError = signal(false);
    protected readonly eventLoading = signal(false);
    protected readonly eventDraft = signal('');
    protected readonly selectedEvent = signal<EventOption | null>(null);
    private readonly eventSearchTerms = new Subject<string>();
    protected readonly eventSuggestions = computed(() => {
        const query = this.eventDraft().trim().toLocaleLowerCase();
        if (!query || this.selectedEvent()) return [];
        return this.availableEvents().slice(0, 6);
    });
    protected readonly tagSuggestions = computed(() => {
        const query = this.tagDraft().trim().toLocaleLowerCase();
        if (!query) return [];
        const selected = new Set(this.tags().map((tag) => tag.toLocaleLowerCase()));
        return this.availableTags()
            .filter(
                (tag) =>
                    tag.toLocaleLowerCase().includes(query) &&
                    !selected.has(tag.toLocaleLowerCase()),
            )
            .slice(0, 6);
    });
    protected readonly form = this.formBuilder.group({
        name: this.formBuilder.nonNullable.control('', [
            Validators.required,
            Validators.maxLength(120),
        ]),
        description: this.formBuilder.nonNullable.control('', Validators.maxLength(2000)),
        deadline: this.formBuilder.nonNullable.control(''),
        remindBeforeMinutes: this.formBuilder.control<number | null>(30),
        priority: this.formBuilder.nonNullable.control<TaskPriority>(2),
        completed: this.formBuilder.nonNullable.control(false),
        tags: this.formBuilder.nonNullable.control(''),
        links: this.formBuilder.array([this.createLinkGroup()]),
    });
    private readonly deadlineValue = toSignal(this.form.controls.deadline.valueChanges, {
        initialValue: this.form.controls.deadline.value,
    });
    private readonly formChanges = toSignal(this.form.valueChanges, { initialValue: null });
    protected readonly isDirty = computed(() => {
        this.formChanges();
        const saved = this.savedSnapshot();
        return saved === null || saved !== this.draftSnapshot();
    });
    protected readonly canSave = computed(() => {
        this.formChanges();
        return (
            !this.saving() &&
            !this.taskLoading() &&
            !this.taskLoadFailed() &&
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
    protected readonly timeUntilDeadline = computed(() =>
        this.formatTimeUntilDeadline(this.deadlineValue()),
    );

    constructor() {
        this.taskApi.getTags().subscribe({
            next: (tags) => this.availableTags.set(tags),
            error: () => this.availableTags.set([]),
        });
        this.eventSearchTerms
            .pipe(
                distinctUntilChanged(),
                switchMap((query) => {
                    if (!query) {
                        this.eventLoading.set(false);
                        return of([] as EventOption[]);
                    }
                    this.eventLoading.set(true);
                    this.eventLoadError.set(false);
                    return timer(250).pipe(
                        switchMap(() => this.eventApi.searchSelectableEvents(query)),
                        catchError(() => {
                            this.eventLoadError.set(true);
                            return of([] as EventOption[]);
                        }),
                        finalize(() => this.eventLoading.set(false)),
                    );
                }),
                takeUntilDestroyed(),
            )
            .subscribe((events) => this.availableEvents.set(events));

        this.route.paramMap
            .pipe(
                map((params) => params.get('taskId')),
                distinctUntilChanged(),
                switchMap((taskId) => {
                    if (!taskId) return of(null);
                    this.taskLoading.set(true);
                    this.taskLoadFailed.set(false);
                    this.saveError.set('');
                    this.createdTask.set(null);
                    return this.taskApi.getTask(taskId).pipe(
                        catchError(() => {
                            this.taskLoadFailed.set(true);
                            this.saveError.set('Could not load this task. Please try again.');
                            return of(null);
                        }),
                        finalize(() => this.taskLoading.set(false)),
                    );
                }),
                takeUntilDestroyed(),
            )
            .subscribe((task) => {
                if (task) this.populateTask(task);
            });
        if (!this.route.snapshot.paramMap.get('taskId')) {
            const name = this.route.snapshot.queryParamMap?.get('name')?.trim().slice(0, 120);
            if (name) this.form.controls.name.setValue(name);
        }
    }

    protected get links() {
        return this.form.controls.links;
    }

    protected addLink(): void {
        if (!this.canAddLink) return;
        this.links.push(this.createLinkGroup());
    }

    protected get canAddLink(): boolean {
        return this.links.length < 3;
    }

    protected removeLink(index: number): void {
        this.links.removeAt(index);
    }

    protected updateTagDraft(event: Event): void {
        this.tagDraft.set((event.target as HTMLInputElement).value);
    }

    protected selectTag(tag: string): void {
        this.tags.update((tags) =>
            tags.some((item) => item.toLocaleLowerCase() === tag.toLocaleLowerCase())
                ? tags
                : [...tags, tag],
        );
        this.tagDraft.set('');
    }

    /** Add normalized tags without duplicates. */
    protected addTags(): void {
        const newTags = this.tagDraft()
            .split(',')
            .map((tag) => tag.trim())
            .filter(Boolean);
        this.tags.update((tags) => {
            const selected = new Set(tags.map((tag) => tag.toLocaleLowerCase()));
            return [
                ...tags,
                ...newTags.filter((tag) => {
                    const key = tag.toLocaleLowerCase();
                    if (selected.has(key)) return false;
                    selected.add(key);
                    return true;
                }),
            ];
        });
        this.tagDraft.set('');
    }

    protected removeTag(tagToRemove: string): void {
        this.tags.update((tags) => tags.filter((tag) => tag !== tagToRemove));
    }

    protected updateEventDraft(event: Event): void {
        const value = (event.target as HTMLInputElement).value;
        this.eventDraft.set(value);
        if (this.selectedEvent()?.name !== value) this.selectedEvent.set(null);
        this.availableEvents.set([]);
        this.eventLoadError.set(false);
        this.eventSearchTerms.next(value.trim());
    }

    protected selectEvent(event: EventOption): void {
        this.selectedEvent.set(event);
        this.eventDraft.set(event.name);
    }

    protected selectFirstEventSuggestion(keyboardEvent: Event): void {
        const firstSuggestion = this.eventSuggestions()[0];
        if (!firstSuggestion) return;
        keyboardEvent.preventDefault();
        this.selectEvent(firstSuggestion);
    }

    protected clearSelectedEvent(): void {
        this.selectedEvent.set(null);
        this.eventDraft.set('');
        this.availableEvents.set([]);
        this.eventSearchTerms.next('');
    }

    protected formatEventDate(value: string): string {
        return new Intl.DateTimeFormat(undefined, {
            month: 'short',
            day: 'numeric',
            year: 'numeric',
        }).format(new Date(value));
    }

    protected get reminderTime(): string {
        const deadline = this.form.controls.deadline.value;
        const minutes = this.form.controls.remindBeforeMinutes.value;
        if (!deadline || minutes === null) return 'No reminder set';
        const reminderDate = new Date(
            this.deadlineDateValue(deadline).getTime() - minutes * 60_000,
        );
        return new Intl.DateTimeFormat(undefined, {
            weekday: 'short',
            hour: 'numeric',
            minute: '2-digit',
        }).format(reminderDate);
    }

    protected get reminderLead(): string {
        const minutes = this.form.controls.remindBeforeMinutes.value;
        if (!this.form.controls.deadline.value) return 'Choose a deadline to set a reminder.';
        if (minutes === null) return 'Reminders are turned off for this task.';
        if (minutes < 60) return `${minutes} minutes before the deadline`;
        if (minutes === 60) return '1 hour before the deadline';
        if (minutes === 1440) return '1 day before the deadline';
        if (minutes === 10080) return '1 week before the deadline';
        return `${minutes / 60} hours before the deadline`;
    }

    private formatTimeUntilDeadline(deadline: string): string {
        if (!deadline) return 'No deadline';

        const remainingMs = this.deadlineDateValue(deadline).getTime() - Date.now();
        if (!Number.isFinite(remainingMs)) return 'Choose a valid deadline.';
        const overdue = remainingMs < 0;
        const totalMinutes = Math.floor(Math.abs(remainingMs) / 60_000);
        const days = Math.floor(totalMinutes / 1440);
        const hours = Math.floor((totalMinutes % 1440) / 60);
        const minutes = totalMinutes % 60;
        const duration =
            days > 0
                ? `${days}d ${hours}h`
                : hours > 0
                  ? `${hours}h ${minutes}m`
                  : minutes > 0
                    ? `${minutes}m`
                    : 'less than a minute';

        return overdue ? `Overdue by ${duration}` : duration;
    }

    protected async cancel(): Promise<void> {
        await this.router.navigateByUrl('/calendar');
    }

    /** Create or update the task after validating the form. */
    protected saveTask(): void {
        if (this.saving() || this.taskLoading() || this.taskLoadFailed()) return;
        this.form.markAllAsTouched();
        this.form.controls.name.setValue(this.form.controls.name.value.trim());
        if (this.form.invalid || !this.isDirty()) return;

        if (this.hasIncompleteLinks()) return;

        const request = this.createRequest();
        const snapshot = this.draftSnapshot();
        const savedTask = this.createdTask();

        this.saveError.set('');
        this.saving.set(true);
        const save = savedTask
            ? this.taskApi.updateTask(savedTask.id, request)
            : this.taskApi.createTask(request);
        save.subscribe({
            next: (task) => {
                this.saving.set(false);
                this.createdTask.set(task);
                this.savedSnapshot.set(snapshot);
                if (!savedTask)
                    void this.router.navigate(['/tasks', task.id]).catch(() => undefined);
            },
            error: (error: unknown) => {
                this.saving.set(false);
                this.saveError.set(this.getSaveError(error));
            },
        });
    }

    /** Populate the form and save a snapshot of the loaded task. */
    private populateTask(task: TaskResponse): void {
        this.form.patchValue({
            name: task.name,
            description: task.description ?? '',
            deadline: task.deadline ? this.toDateTimeLocal(task.deadline) : '',
            remindBeforeMinutes: task.remindBeforeMinutes,
            priority: task.priority,
            completed: task.status === 'COMPLETED',
        });
        this.tags.set(task.tags ?? []);
        this.links.clear();
        for (const link of task.links ?? []) {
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
        this.selectedEvent.set(
            task.eventId && task.eventName
                ? { id: task.eventId, name: task.eventName, startsAt: '', endsAt: '' }
                : null,
        );
        this.eventDraft.set(task.eventName ?? '');
        this.createdTask.set(task);
        this.savedSnapshot.set(this.draftSnapshot());
    }

    private toDateTimeLocal(value: string): string {
        const date = new Date(value);
        if (!Number.isFinite(date.getTime())) return '';
        const pad = (part: number) => String(part).padStart(2, '0');
        const day = `${date.getFullYear()}-${pad(date.getMonth() + 1)}-${pad(date.getDate())}`;
        if (
            date.getHours() === 23 &&
            date.getMinutes() === 59 &&
            date.getSeconds() === 59 &&
            date.getMilliseconds() === 999
        )
            return day;
        return `${day}T${pad(date.getHours())}:${pad(date.getMinutes())}`;
    }

    protected get deadlineDate(): string {
        return this.form.controls.deadline.value.split('T')[0];
    }

    protected get deadlineTime(): string {
        return this.form.controls.deadline.value.split('T')[1] ?? '';
    }

    protected setDeadlineDate(event: Event): void {
        const day = (event.target as HTMLInputElement).value;
        this.form.controls.deadline.setValue(
            day && this.deadlineTime ? `${day}T${this.deadlineTime}` : day,
        );
        this.form.controls.deadline.markAsDirty();
    }

    protected setDeadlineTime(event: Event): void {
        const time = (event.target as HTMLInputElement).value;
        if (!this.deadlineDate) return;
        this.form.controls.deadline.setValue(
            time ? `${this.deadlineDate}T${time}` : this.deadlineDate,
        );
        this.form.controls.deadline.markAsDirty();
    }

    /** Convert the selected date into the deadline used by the form. */
    private deadlineDateValue(value: string): Date {
        return new Date(value.includes('T') ? value : `${value}T23:59:59.999`);
    }

    private getSaveError(error: unknown): string {
        if (error instanceof HttpErrorResponse && error.status === 0) {
            return 'Could not reach the server. Check your connection and try again.';
        }
        if (error instanceof HttpErrorResponse && error.status === 400) {
            return 'Some task details are invalid. Review the form and try again.';
        }
        return 'Could not save the task. Please try again.';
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

    /** Build the API request from the current form values. */
    private createRequest(): TaskCreateRequest {
        const value = this.form.getRawValue();
        return {
            name: value.name.trim(),
            description: value.description.trim(),
            eventId: this.selectedEvent()?.id ?? null,
            deadline: value.deadline ? this.deadlineDateValue(value.deadline).toISOString() : null,
            remindBeforeMinutes: value.deadline ? value.remindBeforeMinutes : null,
            priority: value.priority,
            completed: value.completed,
            tags: this.tags(),
            links: value.links
                .map((link) => ({ label: link.label.trim(), url: link.url.trim() }))
                .filter((link) => link.label && link.url),
        };
    }

    /** Serialize the draft to detect unsaved changes. */
    private draftSnapshot(): string {
        return JSON.stringify({
            form: this.form.getRawValue(),
            tags: this.tags(),
            eventId: this.selectedEvent()?.id ?? null,
        });
    }
}
