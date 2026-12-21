import { HttpClient, HttpParams } from '@angular/common/http';
import { Injectable, inject } from '@angular/core';
import { Observable } from 'rxjs';
import { EventCreateRequest, EventResponse } from './event-contracts';
import { EventOption } from './event-option';

@Injectable({ providedIn: 'root' })
export class EventApiService {
  private readonly http = inject(HttpClient);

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
}
