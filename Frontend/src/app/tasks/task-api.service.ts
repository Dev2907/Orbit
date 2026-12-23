import { HttpClient, HttpParams } from '@angular/common/http';
import { Injectable, inject } from '@angular/core';
import { Observable } from 'rxjs';
import { TaskCreateRequest, TaskResponse } from './task-create-request';

export interface TaskListItem {
    id: string;
    name: string;
    eventId: string | null;
    eventName: string | null;
    deadline: string | null;
    priority: 1 | 2 | 3;
    status: 'OPEN' | 'COMPLETED';
    tags: string[];
    archived: boolean;
    remindBeforeMinutes: number | null;
}

export interface TaskListResponse {
    tasks: TaskListItem[];
    total: number;
    allCount: number;
    openCount: number;
    completedCount: number;
    page: number;
    size: number;
}

@Injectable({ providedIn: 'root' })
export class TaskApiService {
    private readonly http = inject(HttpClient);

    getTags(): Observable<string[]> {
        return this.http.get<string[]>('/api/tasks/tags');
    }

    /** Request a filtered and sorted page of tasks from the server. */
    listTasks(
        query: string,
        status: 'all' | 'open' | 'completed',
        page: number,
        size: number,
        sort: 'created' | 'deadline' | 'priority',
        deadlineFrom: string,
        deadlineTo: string,
    ): Observable<TaskListResponse> {
        const params = new HttpParams()
            .set('query', query)
            .set('status', status)
            .set('page', page)
            .set('size', size)
            .set('sort', sort)
            .set('deadlineFrom', deadlineFrom)
            .set('deadlineTo', deadlineTo);
        return this.http.get<TaskListResponse>('/api/tasks', { params });
    }

    setCompletion(taskId: string, completed: boolean): Observable<void> {
        return this.http.patch<void>(`/api/tasks/${taskId}/completion`, { completed });
    }

    deleteTask(taskId: string): Observable<void> {
        return this.http.delete<void>(`/api/tasks/${taskId}`);
    }

    archiveTask(taskId: string): Observable<void> {
        return this.http.patch<void>(`/api/tasks/${taskId}/archive`, {});
    }

    restoreTask(taskId: string): Observable<void> {
        return this.http.patch<void>(`/api/tasks/${taskId}/restore`, {});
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
