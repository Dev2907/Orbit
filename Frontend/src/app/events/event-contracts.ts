export interface EventCreateRequest {
    name: string;
    details: string;
    startsAt: string;
    endsAt: string;
    remindBeforeMinutes: number | null;
    tags: string[];
    links: EventLinkRequest[];
    prepTasks: EventPreparationTaskRequest[];
}

export interface EventLinkRequest {
    label: string;
    url: string;
}

export interface EventPreparationTaskRequest {
    id?: string | null;
    name: string;
    completed: boolean;
}

export interface EventResponse {
    id: string;
    calendarId: string;
    name: string;
    details: string | null;
    startsAt: string;
    endsAt: string;
    remindBeforeMinutes: number | null;
    tags: string[];
    links: EventLinkResponse[];
    prepTasks: EventPreparationTaskResponse[];
    createdAt: string;
    updatedAt: string;
}

export interface EventLinkResponse {
    id: string;
    label: string;
    url: string;
}

export interface EventPreparationTaskResponse {
    id: string;
    name: string;
    completed: boolean;
}
