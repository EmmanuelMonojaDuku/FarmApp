import { LayoutDashboard, Sprout, Bird, Wrench, Wallet, Users, Store, CalendarCheck, Sparkles, BarChart3, Bell, Settings, type LucideIcon } from 'lucide-react';

const map: Record<string, LucideIcon> = {
  'layout-dashboard': LayoutDashboard, sprout: Sprout, bird: Bird, wrench: Wrench, wallet: Wallet, users: Users, store: Store,
  'calendar-check': CalendarCheck, sparkles: Sparkles, 'bar-chart-3': BarChart3, bell: Bell, settings: Settings,
};
export function ModuleIcon({ name, size = 24 }: { name: string; size?: number }) {
  const I = map[name] ?? LayoutDashboard;
  return <I size={size} aria-hidden />;
}
export const knownIcons = Object.keys(map);
