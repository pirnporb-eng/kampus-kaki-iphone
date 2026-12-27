// Vercel starts this every 15 minutes. It has no public address.
import { handleSchedule } from '@vercel/schedules';
import { sendDueReminders } from '../lib/send.js';

export const POST = handleSchedule(async () => {
  console.log('sent', await sendDueReminders(Date.now()));
});
