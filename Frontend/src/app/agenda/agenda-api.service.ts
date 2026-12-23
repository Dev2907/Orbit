import { HttpClient, HttpParams } from '@angular/common/http';
import { Injectable, inject } from '@angular/core';
import { Observable } from 'rxjs';
import { EventListItem } from '../events/event-api.service';
import { TaskListItem } from '../tasks/task-api.service';

export interface AgendaResponse {
    tasks: TaskListItem[];
    events: EventListItem[];
    relatedTasks: TaskListItem[];
    taskTotal: number;
    completed: number;
    eventTotal: number;
    hasMore: boolean;
}

@Injectable({ providedIn: 'root' })
export class AgendaApiService {
    private readonly http = inject(HttpClient);

    /** Fetch one page of the selected day's agenda and its summary. */
    getDay(date: string, page: number): Observable<AgendaResponse> {
        const params = new HttpParams().set('date', date).set('page', page);
        return this.http.get<AgendaResponse>('/api/agenda', { params });
    }
}
