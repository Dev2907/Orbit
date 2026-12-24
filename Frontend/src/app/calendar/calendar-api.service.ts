import { HttpClient, HttpParams } from '@angular/common/http';
import { Injectable, inject } from '@angular/core';
import { Observable } from 'rxjs';

export interface CalendarItem {
    id: string;
    name: string;
    type: 'task' | 'event';
    time: string | null;
    status: string | null;
    priority: number | null;
}

export interface CalendarDay {
    date: string;
    total: number;
    items: CalendarItem[];
}

export interface CalendarUpcoming {
    id: string;
    name: string;
    type: 'task' | 'event';
    date: string;
    time: string;
    ongoing: boolean;
}

export interface CalendarSummary {
    date: string;
    tasks: number;
    events: number;
    dueSoon: number;
    todayItems: CalendarItem[];
    upcoming: CalendarUpcoming[];
}

export interface CalendarResponse {
    days: CalendarDay[];
    spans: CalendarSpan[];
    summary: CalendarSummary;
}

export interface CalendarSpan {
    id: string;
    name: string;
    start: string;
    end: string;
}

export interface CalendarDayPreview {
    date: string;
    total: number;
    items: { id: string; name: string; type: 'task' | 'event'; time: string | null }[];
}

@Injectable({ providedIn: 'root' })
export class CalendarApiService {
    private readonly http = inject(HttpClient);

    getDayPreview(date: string, excludeTaskId: string | null): Observable<CalendarDayPreview> {
        let params = new HttpParams().set('date', date);
        if (excludeTaskId) params = params.set('excludeTaskId', excludeTaskId);
        return this.http.get<CalendarDayPreview>('/api/calendar/day-preview', { params });
    }

    getRange(start: string, days: number): Observable<CalendarResponse> {
        const params = new HttpParams().set('start', start).set('days', days);
        return this.http.get<CalendarResponse>('/api/calendar', { params });
    }
}
