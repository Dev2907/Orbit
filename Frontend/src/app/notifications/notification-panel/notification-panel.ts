import { DatePipe } from '@angular/common';
import { Component, computed, input, output } from '@angular/core';
import { OrbitNotification } from '../notification-api';

@Component({
    selector: 'orbit-notification-panel',
    imports: [DatePipe],
    templateUrl: './notification-panel.html',
    styleUrl: './notification-panel.css',
})
export class NotificationPanel {
    readonly items = input.required<OrbitNotification[]>();
    readonly notificationCount = input.required<number>();
    readonly loaded = input(false);
    readonly error = input(false);

    readonly selected = output<OrbitNotification>();
    readonly clearAll = output<void>();
    readonly retry = output<void>();

    protected readonly groups = computed(() => {
        const today = new Date();
        const startToday = new Date(today.getFullYear(), today.getMonth(), today.getDate());
        const startYesterday = new Date(today.getFullYear(), today.getMonth(), today.getDate() - 1);
        const groups = [
            { label: 'Today', items: [] as OrbitNotification[] },
            { label: 'Yesterday', items: [] as OrbitNotification[] },
            { label: 'Earlier', items: [] as OrbitNotification[] },
        ];
        for (const item of this.items()) {
            const date = new Date(item.createdAt);
            groups[date >= startToday ? 0 : date >= startYesterday ? 1 : 2].items.push(item);
        }
        return groups.filter((group) => group.items.length > 0);
    });
}
