import { z } from 'zod'

// Mirrors the backend's validation so most mistakes are caught before sending.
export const newPassword = z
  .string()
  .min(8, 'Password must be 8 to 100 characters')
  .max(100, 'Password must be 8 to 100 characters')

export const mismatch = { message: 'Passwords do not match', path: ['confirm'] }
