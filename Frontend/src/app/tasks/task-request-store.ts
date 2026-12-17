import { Injectable, signal } from '@angular/core';
import { TaskCreateRequest } from './task-create-request';

/** Frontend-only receiver for task creation requests until an API is connected. */
@Injectable({ providedIn: 'root' })
export class TaskRequestStore {
  readonly requests = signal<TaskCreateRequest[]>([]);

  submit(request: TaskCreateRequest): void {
    this.requests.update((requests) => [...requests, request]);
  }
}
