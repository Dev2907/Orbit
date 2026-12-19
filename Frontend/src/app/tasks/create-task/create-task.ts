import { Component, computed, inject, signal } from '@angular/core';
import { toSignal } from '@angular/core/rxjs-interop';
import { HttpErrorResponse } from '@angular/common/http';
import { FormBuilder, ReactiveFormsModule, Validators } from '@angular/forms';
import { Router } from '@angular/router';
import { RouterLink } from '@angular/router';
import { TaskCreateRequest, TaskPriority, TaskResponse } from '../task-create-request';
import { TaskApiService } from '../task-api.service';

@Component({
  selector: 'orbit-create-task',
  imports: [ReactiveFormsModule, RouterLink],
  styleUrl: './create-task.css',
  templateUrl: './create-task.html',
})
export class CreateTaskPage {
  private readonly formBuilder = inject(FormBuilder);
  private readonly router = inject(Router);
  private readonly taskApi = inject(TaskApiService);
  protected readonly saving = signal(false);
  protected readonly saveError = signal('');
  protected readonly createdTask = signal<TaskResponse | null>(null);
  protected readonly incompleteLink = signal(false);
  protected readonly tags = signal<string[]>([]);
  protected readonly tagDraft = signal('');
  protected readonly availableTags = signal<string[]>([]);
  protected readonly tagSuggestions = computed(() => {
    const query = this.tagDraft().trim().toLocaleLowerCase();
    if (!query) return [];
    const selected = new Set(this.tags().map((tag) => tag.toLocaleLowerCase()));
    return this.availableTags()
      .filter((tag) => tag.toLocaleLowerCase().includes(query) && !selected.has(tag.toLocaleLowerCase()))
      .slice(0, 6);
  });
  protected readonly form = this.formBuilder.group({
    name: this.formBuilder.nonNullable.control('', [Validators.required, Validators.maxLength(120)]),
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
  protected readonly timeUntilDeadline = computed(() => this.formatTimeUntilDeadline(this.deadlineValue()));

  constructor() {
    this.taskApi.getTags().subscribe({
      next: (tags) => this.availableTags.set(tags),
      error: () => this.availableTags.set([]),
    });
  }

  protected get links() { return this.form.controls.links; }

  protected addLink(): void {
    if (!this.canAddLink) return;
    this.links.push(this.createLinkGroup());
  }

  protected get canAddLink(): boolean { return this.links.length < 3; }

  protected removeLink(index: number): void {
    this.links.removeAt(index);
  }

  protected updateTagDraft(event: Event): void {
    this.tagDraft.set((event.target as HTMLInputElement).value);
  }

  protected selectTag(tag: string): void {
    this.tags.update((tags) => tags.some((item) => item.toLocaleLowerCase() === tag.toLocaleLowerCase())
      ? tags
      : [...tags, tag]);
    this.tagDraft.set('');
  }

  protected addTags(): void {
    const newTags = this.tagDraft().split(',').map((tag) => tag.trim()).filter(Boolean);
    this.tags.update((tags) => {
      const selected = new Set(tags.map((tag) => tag.toLocaleLowerCase()));
      return [...tags, ...newTags.filter((tag) => {
        const key = tag.toLocaleLowerCase();
        if (selected.has(key)) return false;
        selected.add(key);
        return true;
      })];
    });
    this.tagDraft.set('');
  }

  protected removeTag(tagToRemove: string): void {
    this.tags.update((tags) => tags.filter((tag) => tag !== tagToRemove));
  }

  protected get deadlineDay(): string {
    const deadline = this.form.controls.deadline.value;
    return deadline
      ? new Intl.DateTimeFormat(undefined, { weekday: 'long', month: 'short', day: 'numeric' }).format(new Date(deadline))
      : 'No deadline set';
  }

  protected get reminderTime(): string {
    const deadline = this.form.controls.deadline.value;
    const minutes = this.form.controls.remindBeforeMinutes.value;
    if (!deadline || minutes === null) return 'No reminder set';
    const reminderDate = new Date(new Date(deadline).getTime() - minutes * 60_000);
    return new Intl.DateTimeFormat(undefined, { weekday: 'short', hour: 'numeric', minute: '2-digit' }).format(reminderDate);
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

    const remainingMs = new Date(deadline).getTime() - Date.now();
    if (!Number.isFinite(remainingMs)) return 'Choose a valid deadline.';
    const overdue = remainingMs < 0;
    const totalMinutes = Math.floor(Math.abs(remainingMs) / 60_000);
    const days = Math.floor(totalMinutes / 1440);
    const hours = Math.floor((totalMinutes % 1440) / 60);
    const minutes = totalMinutes % 60;
    const duration = days > 0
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

  protected saveTask(): void {
    if (this.saving() || this.createdTask()) return;
    this.form.markAllAsTouched();
    if (this.form.invalid) return;

    const value = this.form.getRawValue();
    const hasIncompleteLink = value.links.some(({ label, url }) => Boolean(label.trim()) !== Boolean(url.trim()));
    this.incompleteLink.set(hasIncompleteLink);
    if (hasIncompleteLink) return;

    const request: TaskCreateRequest = {
      name: value.name.trim(),
      description: value.description.trim(),
      deadline: value.deadline ? new Date(value.deadline).toISOString() : null,
      remindBeforeMinutes: value.deadline ? value.remindBeforeMinutes : null,
      priority: value.priority,
      completed: value.completed,
      tags: this.tags(),
      links: value.links
        .map((link) => ({ label: link.label.trim(), url: link.url.trim() }))
        .filter((link) => link.label && link.url),
    };

    this.saveError.set('');
    this.saving.set(true);
    this.taskApi.createTask(request).subscribe({
      next: (task) => {
        this.saving.set(false);
        this.createdTask.set(task);
        this.form.disable();
      },
      error: (error: unknown) => {
        this.saving.set(false);
        this.saveError.set(this.getSaveError(error));
      },
    });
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
}
