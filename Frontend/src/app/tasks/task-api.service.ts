import { HttpClient } from '@angular/common/http';
import { Injectable, inject } from '@angular/core';
import { Observable } from 'rxjs';
import { TaskCreateRequest, TaskResponse } from './task-create-request';

@Injectable({ providedIn: 'root' })
export class TaskApiService {
    private readonly http = inject(HttpClient);

    getTags(): Observable<string[]> {
        return this.http.get<string[]>('/api/tasks/tags');
    }

    createTask(request: TaskCreateRequest): Observable<TaskResponse> {
        return this.http.post<TaskResponse>('/api/tasks', request);
    }

    getTask(taskId: string): Observable<TaskResponse> {
        return this.http.get<TaskResponse>(`/api/tasks/${taskId}`);
    }

    updateTask(taskId: string, request: TaskCreateRequest): Observable<TaskResponse> {
        return this.http.put<TaskResponse>(`/api/tasks/${taskId}`, request);
    }
}
