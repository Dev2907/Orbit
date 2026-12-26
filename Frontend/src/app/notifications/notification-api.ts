import { HttpClient } from '@angular/common/http';
import { inject, Injectable } from '@angular/core';
import { Observable } from 'rxjs';

export interface OrbitNotification {
    id: string;
    taskId: string | null;
    eventId: string | null;
    message: string;
    createdAt: string;
}

export interface NotificationList {
    items: OrbitNotification[];
    notificationCount: number;
}

@Injectable({ providedIn: 'root' })
export class NotificationApi {
    private readonly http = inject(HttpClient);

    list(): Observable<NotificationList> {
        return this.http.get<NotificationList>('/api/notifications');
    }

    delete(id: string): Observable<void> {
        return this.http.delete<void>(`/api/notifications/${id}`);
    }

    clear(): Observable<void> {
        return this.http.delete<void>('/api/notifications');
    }
}
