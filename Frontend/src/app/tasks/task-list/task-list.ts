import { Component, computed, signal } from '@angular/core';
import { TaskPriority } from '../task-create-request';

interface ListTask {
  id: string;
  name: string;
  deadline: string | null;
  priority: TaskPriority;
  tags: string[];
  completed: boolean;
}

@Component({
  selector: 'orbit-task-list',
  templateUrl: './task-list.html',
  styleUrl: './task-list.css',
})
export class TaskListPage {
  protected readonly pageSize = signal(10);
  // Sample data for the frontend preview until the list API is connected.
  protected readonly tasks = signal<ListTask[]>([
    { id: '1', name: 'Finish NLP lecture notes', deadline: '2026-12-23', priority: 3, tags: ['NLP', 'Study'], completed: false },
    { id: '2', name: 'Review system design notes', deadline: '2026-12-16', priority: 2, tags: ['Study', 'Systems'], completed: false },
    { id: '3', name: 'Submit database assignment', deadline: '2026-12-18', priority: 3, tags: ['College', 'Deadline'], completed: false },
    { id: '4', name: 'Prepare viva questions', deadline: '2026-12-23', priority: 2, tags: ['Viva', 'College'], completed: true },
    { id: '5', name: 'Review database schema', deadline: null, priority: 1, tags: ['Project'], completed: false },
  ]);
  protected readonly status = signal<'all' | 'open' | 'done'>('all');
  protected readonly openCount = computed(() => this.tasks().filter(task => !task.completed).length);
  protected readonly doneCount = computed(() => this.tasks().length - this.openCount());
  protected setStatus(status: 'all' | 'open' | 'done'): void {
    this.status.set(status);
    this.page.set(1);
  }
  protected readonly search = signal('');
  protected readonly visibleTasks = computed(() => {
    const query = this.search().trim().toLocaleLowerCase();
    return this.tasks().filter((task) =>
      (this.status() === 'all' || (this.status() === 'done') === task.completed)
      && task.name.toLocaleLowerCase().includes(query));
  });
  protected readonly page = signal(1);
  protected readonly totalPages = computed(() => Math.max(1, Math.ceil(this.visibleTasks().length / this.pageSize())));
  protected readonly currentPage = computed(() => Math.min(this.page(), this.totalPages()));
  protected readonly pageNumbers = computed(() =>
    Array.from({ length: this.totalPages() }, (_, index) => index + 1));
  protected readonly pageTasks = computed(() => {
    const start = (this.currentPage() - 1) * this.pageSize();
    return this.visibleTasks().slice(start, start + this.pageSize());
  });
  protected readonly pageStart = computed(() =>
    this.visibleTasks().length ? (this.currentPage() - 1) * this.pageSize() + 1 : 0);
  protected readonly pageEnd = computed(() => Math.min(this.currentPage() * this.pageSize(), this.visibleTasks().length));

  protected changePageSize(event: Event): void {
    this.pageSize.set(Number((event.target as HTMLSelectElement).value));
    this.page.set(1);
  }

  protected goToPage(page: number): void {
    if (page >= 1 && page <= this.totalPages()) this.page.set(page);
  }

  protected updateSearch(event: Event): void {
    this.search.set((event.target as HTMLInputElement).value);
    this.page.set(1);
  }

  protected toggleTask(id: string): void {
    this.tasks.update((tasks) => tasks.map((task) => task.id === id ? { ...task, completed: !task.completed } : task));
  }

  protected priorityLabel(priority: TaskPriority): string {
    return { 1: 'Low', 2: 'Medium', 3: 'High' }[priority];
  }

  protected formatDeadline(deadline: string | null): string {
    if (!deadline) return 'No deadline';
    const [year, month, day] = deadline.split('-').map(Number);
    return new Intl.DateTimeFormat(undefined, { month: 'short', day: 'numeric', year: 'numeric' })
      .format(new Date(year, month - 1, day));
  }
}
