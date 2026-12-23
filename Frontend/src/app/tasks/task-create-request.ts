export type TaskPriority = 1 | 2 | 3;

export interface TaskLinkRequest {
    label: string;
    url: string;
}

export interface TaskCreateRequest {
    name: string;
    description: string;
    eventId: string | null;
    deadline: string | null;
    remindBeforeMinutes: number | null;
    priority: TaskPriority;
    completed: boolean;
    tags: string[];
    links: TaskLinkRequest[];
}

export interface TaskLinkResponse {
    id: string;
    label: string;
    url: string;
}

export interface TaskResponse {
    id: string;
    calendarId: string;
    eventId: string | null;
    eventName?: string | null;
    name: string;
    description: string;
    deadline: string | null;
    remindBeforeMinutes: number | null;
    priority: TaskPriority;
    status: string;
    tags: string[];
    links: TaskLinkResponse[];
    createdAt: string;
    updatedAt: string;
}
