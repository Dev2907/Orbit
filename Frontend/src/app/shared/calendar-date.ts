/** Format a date using local calendar fields as YYYY-MM-DD. */
export function dateKey(date: Date): string {
    return [
        date.getFullYear(),
        String(date.getMonth() + 1).padStart(2, '0'),
        String(date.getDate()).padStart(2, '0'),
    ].join('-');
}

/** Parse a valid local YYYY-MM-DD date, or return null for invalid input. */
export function parseDateKey(value: string | null): Date | null {
    if (!value || !/^\d{4}-\d{2}-\d{2}$/.test(value)) return null;
    const [year, month, day] = value.split('-').map(Number);
    const date = new Date(year, month - 1, day);
    return dateKey(date) === value ? date : null;
}

/** Move a date by calendar days without assuming a fixed day length. */
export function shiftDate(value: string, days: number): string {
    const date = parseDateKey(value)!;
    date.setDate(date.getDate() + days);
    return dateKey(date);
}
