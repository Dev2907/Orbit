import { Routes } from '@angular/router';
import { authChildGuard, authGuard } from './auth/auth.guard';
import { WorkspaceShell } from './layout/workspace-shell/workspace-shell';

export const routes: Routes = [
    {
        path: 'signin',
        loadComponent: () => import('./auth/signin/signin-page').then((m) => m.SigninPage),
    },
    {
        path: 'signup',
        loadComponent: () => import('./auth/signup/signup-page').then((m) => m.SignupPage),
    },
    {
        path: '',
        component: WorkspaceShell,
        canActivate: [authGuard],
        canActivateChild: [authChildGuard],
        children: [
            { path: '', pathMatch: 'full', redirectTo: 'calendar' },
            {
                path: 'calendar',
                loadComponent: () => import('./calendar/calendar-page').then((m) => m.CalendarPage),
            },
            {
                path: 'agenda',
                loadComponent: () => import('./agenda/agenda-page').then((m) => m.AgendaPage),
            },
            {
                path: 'tasks',
                pathMatch: 'full',
                loadComponent: () =>
                    import('./tasks/task-list/task-list').then((m) => m.TaskListPage),
            },
            {
                path: 'tasks/new',
                loadComponent: () =>
                    import('./tasks/task-form/task-form').then((m) => m.TaskFormPage),
            },
            {
                path: 'tasks/:taskId',
                loadComponent: () =>
                    import('./tasks/task-form/task-form').then((m) => m.TaskFormPage),
            },
            {
                path: 'events/new',
                loadComponent: () =>
                    import('./events/event-form/event-form').then((m) => m.EventFormPage),
            },
            {
                path: 'events',
                pathMatch: 'full',
                loadComponent: () =>
                    import('./events/event-list/event-list').then((m) => m.EventListPage),
            },
            {
                path: 'events/:eventId',
                loadComponent: () =>
                    import('./events/event-form/event-form').then((m) => m.EventFormPage),
            },
            { path: '**', redirectTo: 'calendar' },
        ],
    },
];
