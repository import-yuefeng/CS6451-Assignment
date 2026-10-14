import { Baby, Navigation, UserPlus, type LucideIcon } from 'lucide-react'

/** Icons for the add-ons the catalog returns. An id that isn't listed here gets the caller's fallback. */
export const ADDON_ICON: Record<string, LucideIcon | undefined> = { gps: Navigation, child_seat: Baby, extra_driver: UserPlus }
