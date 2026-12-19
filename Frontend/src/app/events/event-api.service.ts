import { HttpClient } from '@angular/common/http';
import { Injectable, inject } from '@angular/core';
import { Observable } from 'rxjs';
import { EventCreateRequest, EventResponse } from './event-contracts';

@Injectable({ providedIn: 'root' })
export class EventApiService {
  private readonly http = inject(HttpClient);

  createEvent(request: EventCreateRequest): Observable<EventResponse> {
    return this.http.post<EventResponse>('/api/events', request);
  }
}
