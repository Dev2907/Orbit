export type TaskPriority = 1 | 2 | 3;

export interface TaskLinkRequest {
  label: string;
  url: string;
}

export interface TaskCreateRequest {
  name: string;
  description: string;
  deadline: string;
  remindBeforeMinutes: number | null;
  priority: TaskPriority;
  tags: string[];
  links: TaskLinkRequest[];
}
