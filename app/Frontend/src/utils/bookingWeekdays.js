// Keep the existing backend spelling WES for Wednesday.
export const DAY_TO_ENUM = { 0: 'SUN', 1: 'MON', 2: 'TUE', 3: 'WES', 4: 'THU', 5: 'FRI', 6: 'SAT' };
export const DAY_LABELS = { MON: 'T2', TUE: 'T3', WES: 'T4', THU: 'T5', FRI: 'T6', SAT: 'T7', SUN: 'CN' };
export function dayNumbers(days = []) {
  return Object.entries(DAY_TO_ENUM).filter(([, name]) => days.includes(name)).map(([id]) => Number(id));
}
export function recurringPayload({ courtId, startTime, endTime, daysOfWeek, startDate, endDate }) {
  return { courtId: Number(courtId), startTime: `${startTime.slice(0, 5)}:00`, endTime: `${endTime.slice(0, 5)}:00`, daysOfWeek, startDate, endDate };
}
