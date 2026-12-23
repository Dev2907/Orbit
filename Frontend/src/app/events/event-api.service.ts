import { HttpClient, HttpParams } from '@angular/common/http';
import { Injectable, inject } from '@angular/core';
import { Observable } from 'rxjs';
import { EventCreateRequest, EventResponse } from './event-contracts';
import { EventOption } from './event-option';

export interface EventListItem {
    id: string;
    name: string;
    startsAt: string;
    endsAt: string;
    tags: string[];
    archived: boolean;
    remindBeforeMinutes: number | null;
}

export interface EventListResponse {
    events: EventListItem[];
    total: number;
    allCount: number;
    upcomingCount: number;
    pastCount: number;
    page: number;
    size: number;
}

export interface SidebarCountsResponse {
    taskCount: number;
    eventCount: number;
}

@Injectable({ providedIn: 'root' })
export class EventApiService {
    private readonly http = inject(HttpClient);

    /** Search the server for events available to link to a task. */
    searchSelectableEvents(query: string): Observable<EventOption[]> {
        const params = new HttpParams().set('query', query);
        return this.http.get<EventOption[]>('/api/events/selectable', { params });
    }

    createEvent(request: EventCreateRequest): Observable<EventResponse> {
        return this.http.post<EventResponse>('/api/events', request);
    }

    getEvent(eventId: string): Observable<EventResponse> {
        return this.http.get<EventResponse>(`/api/events/${eventId}`);
    }

    updateEvent(eventId: string, request: EventCreateRequest): Observable<EventResponse> {
        return this.http.put<EventResponse>(`/api/events/${eventId}`, request);
    }

    deleteEvent(eventId: string): Observable<void> {
        return this.http.delete<void>(`/api/events/${eventId}`);
    }

    archiveEvent(eventId: string): Observable<void> {
        return this.http.patch<void>(`/api/events/${eventId}/archive`, {});
    }

    restoreEvent(eventId: string): Observable<void> {
        return this.http.patch<void>(`/api/events/${eventId}/restore`, {});
    }

    /** Request a filtered and sorted page of events from the server. */
    listEvents(
        query: string,
        status: 'all' | 'upcoming' | 'past',
        page: number,
        size: number,
        sort: 'upcoming' | 'recent',
        dateFrom: string,
        dateTo: string,
    ): Observable<EventListResponse> {
        const params = new HttpParams()
            .set('query', query)
            .set('status', status)
            .set('page', page)
            .set('size', size)
            .set('sort', sort)
            .set('dateFrom', dateFrom)
            .set('dateTo', dateTo);
        return this.http.get<EventListResponse>('/api/events', { params });
    }

    getSidebarCounts(): Observable<SidebarCountsResponse> {
        return this.http.get<SidebarCountsResponse>('/api/events/sidebar-counts');
    }
}
