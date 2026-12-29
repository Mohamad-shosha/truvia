/* Line icons for the admin console (1.6px stroke, 24px grid), drawn to match the design. */
const s = { viewBox: '0 0 24 24', fill: 'none', stroke: 'currentColor', strokeWidth: 1.6, strokeLinecap: 'round', strokeLinejoin: 'round', 'aria-hidden': true };
const I = (paths) => (p) => (
  <svg width="20" height="20" {...s} {...p}>
    {paths}
  </svg>
);

export const DashboardIcon = I(<><rect x="4" y="4" width="16" height="17" rx="2" /><path d="M8 2.5v3M16 2.5v3M7.5 10h9M7.5 14h5M7.5 17.5h7" /></>);
export const UsersIcon = I(<><circle cx="9" cy="7.5" r="3.5" /><path d="M2.5 20.5c.8-3.8 3.6-6 6.5-6s5.7 2.2 6.5 6" /><circle cx="17" cy="9" r="2.6" /><path d="M16.5 14.6c2.5.2 4.4 2 5 4.9" /></>);
export const AddUserIcon = I(<><circle cx="10" cy="7.5" r="3.8" /><path d="M3 21c.6-4.2 3.6-6.6 7-6.6 1.2 0 2.3.3 3.3.8" /><circle cx="17.5" cy="17.5" r="3.5" /><path d="M17.5 16v3M16 17.5h3" /></>);
export const ShieldIcon = I(<><path d="M12 3l7.5 3v5.5c0 4.5-3.2 8.2-7.5 9.5-4.3-1.3-7.5-5-7.5-9.5V6L12 3z" /><path d="M8.8 12.2l2.2 2.2 4.2-4.4" /></>);
export const RoleIcon = I(<><circle cx="10" cy="7.5" r="3.8" /><path d="M3 21c.6-4.2 3.6-6.6 7-6.6" /><circle cx="17.5" cy="17.5" r="3.5" /><path d="M16 17.6l1.1 1.1 2-2.1" /></>);
export const SparkIcon = I(<><path d="M12 4l1.5 4.5L18 10l-4.5 1.5L12 16l-1.5-4.5L6 10l4.5-1.5L12 4z" /><path d="M18 15l.7 1.8 1.8.7-1.8.7L18 20l-.7-1.8-1.8-.7 1.8-.7L18 15zM6 15l.5 1.2 1.2.5-1.2.5L6 18.4l-.5-1.2-1.2-.5 1.2-.5L6 15z" /></>);
export const SettingsIcon = I(<><circle cx="12" cy="12" r="3" /><path d="M19.4 15a1.7 1.7 0 00.3 1.8l.1.1a2 2 0 11-2.8 2.8l-.1-.1a1.7 1.7 0 00-1.8-.3 1.7 1.7 0 00-1 1.5V21a2 2 0 11-4 0v-.1a1.7 1.7 0 00-1.1-1.5 1.7 1.7 0 00-1.8.3l-.1.1a2 2 0 11-2.8-2.8l.1-.1a1.7 1.7 0 00.3-1.8 1.7 1.7 0 00-1.5-1H3a2 2 0 110-4h.1a1.7 1.7 0 001.5-1.1 1.7 1.7 0 00-.3-1.8l-.1-.1a2 2 0 112.8-2.8l.1.1a1.7 1.7 0 001.8.3H9a1.7 1.7 0 001-1.5V3a2 2 0 114 0v.1a1.7 1.7 0 001 1.5 1.7 1.7 0 001.8-.3l.1-.1a2 2 0 112.8 2.8l-.1.1a1.7 1.7 0 00-.3 1.8V9a1.7 1.7 0 001.5 1H21a2 2 0 110 4h-.1a1.7 1.7 0 00-1.5 1z" /></>);
export const SupportIcon = I(<><rect x="3" y="3.5" width="18" height="17" rx="3.5" /><path d="M7.5 10v4M10 8.5v7M12.5 7v10M15 9v6M17.5 10.5v3" /></>);
export const SignOutIcon = I(<><path d="M10 4H6.5A2.5 2.5 0 004 6.5v11A2.5 2.5 0 006.5 20H10" /><path d="M15 8l4 4-4 4M19 12H9" /></>);
export const SearchIcon = I(<><circle cx="11" cy="11" r="6.5" /><path d="M16 16l4.5 4.5" /></>);
export const MoonIcon = I(<path d="M20.5 13.2A8.5 8.5 0 1110.8 3.5a6.6 6.6 0 009.7 9.7z" />);
export const SunIcon = I(<><circle cx="12" cy="12" r="4" /><path d="M12 2v2M12 20v2M4.9 4.9l1.4 1.4M17.7 17.7l1.4 1.4M2 12h2M20 12h2M4.9 19.1l1.4-1.4M17.7 6.3l1.4-1.4" /></>);
export const GlobeIcon = I(<><circle cx="12" cy="12" r="9" /><path d="M3 12h18M12 3c2.5 2.6 3.8 5.6 3.8 9s-1.3 6.4-3.8 9c-2.5-2.6-3.8-5.6-3.8-9S9.5 5.6 12 3z" /></>);
export const BellIcon = I(<><path d="M6 16V11a6 6 0 0112 0v5l1.5 2h-15L6 16z" /><path d="M10 20.5a2 2 0 004 0" /></>);
export const CalendarIcon = I(<><rect x="3.5" y="5" width="17" height="15.5" rx="2.5" /><path d="M8 3v4M16 3v4M3.5 10h17M7.5 13.5h1M11.5 13.5h1M15.5 13.5h1M7.5 17h1M11.5 17h1M15.5 17h1" /></>);
export const ChevronDownIcon = I(<path d="M5 9l7 7 7-7" />);
export const ExportIcon = I(<><path d="M12 15V3.5M7.5 8L12 3.5 16.5 8" /><path d="M5 12v6.5A2.5 2.5 0 007.5 21h9a2.5 2.5 0 002.5-2.5V12" /></>);
export const RefreshIcon = I(<><path d="M20 11a8 8 0 00-14.5-4.5L4 8" /><path d="M4 3.5V8h4.5" /><path d="M4 13a8 8 0 0014.5 4.5L20 16" /><path d="M20 20.5V16h-4.5" /></>);
export const TrendUpIcon = I(<><path d="M3 17l6-6 4 4 8-8" /><path d="M15 7h6v6" /></>);
export const CheckCircleIcon = I(<><circle cx="12" cy="12" r="9" /><path d="M8 12.5l3 3 5-6" /></>);
export const TimerAlertIcon = I(<><circle cx="12" cy="13" r="8" /><path d="M12 9v4l2.5 1.5M9.5 2.5h5" /><path d="M12 13h.01" /></>);
export const ShieldBadgeIcon = I(<><path d="M12 3l7.5 3v5.5c0 4.5-3.2 8.2-7.5 9.5-4.3-1.3-7.5-5-7.5-9.5V6L12 3z" /><path d="M9 12l2 2 4-4" /></>);
export const ArrowRightIcon = I(<path d="M4 12h16M14 6l6 6-6 6" />);
export const ArrowLeftIcon = I(<path d="M20 12H4M10 6l-6 6 6 6" />);
export const PlusIcon = I(<path d="M12 5v14M5 12h14" />);
export const ResetIcon = I(<><path d="M4 6h14l-5 6v6l-3 2v-8L4 6z" /><circle cx="17.5" cy="16.5" r="3.5" /><path d="M16.3 15.3l2.4 2.4M18.7 15.3l-2.4 2.4" /></>);
export const EyeIcon = I(<><path d="M2.5 12S6 5.5 12 5.5 21.5 12 21.5 12 18 18.5 12 18.5 2.5 12 2.5 12z" /><circle cx="12" cy="12" r="3" /></>);
export const EyeOffIcon = I(<><path d="M2.5 12S6 5.5 12 5.5c1.6 0 3 .4 4.2 1M21.5 12S18 18.5 12 18.5c-1.6 0-3-.4-4.2-1" /><circle cx="12" cy="12" r="3" /><path d="M4 20L20 4" /></>);
export const PrevIcon = I(<path d="M16 4.5L7 12l9 7.5V4.5z" />);
export const NextIcon = I(<path d="M8 4.5L17 12l-9 7.5V4.5z" />);
export const PencilIcon = I(<><path d="M4 20l1-4L16.5 4.5a2.1 2.1 0 013 3L8 19l-4 1z" /><path d="M14.5 6.5l3 3" /></>);
export const TrashIcon = I(<><path d="M4 7h16M9.5 7V4.5h5V7M6 7l1 13h10l1-13" /><path d="M10 11v5M14 11v5" /></>);
export const StopwatchIcon = I(<><circle cx="12" cy="13.5" r="7.5" /><path d="M12 9.5v4l2.5 1.5M9.5 2.5h5M18.5 6.5l1.2-1.2" /></>);
export const BarsIcon = I(<path d="M6 20v-7M12 20V5M18 20v-10" />);
export const LaptopIcon = I(<><rect x="4" y="5" width="16" height="11" rx="1.5" /><path d="M2 19.5h20" /></>);
export const UserPlusSmallIcon = AddUserIcon;
export const DeleteUserIcon = I(<><circle cx="10" cy="7.5" r="3.8" /><path d="M3 21c.6-4.2 3.6-6.6 7-6.6" /><circle cx="17.5" cy="17.5" r="3.5" /><path d="M16 17.5h3" /></>);
export const ClockIcon = I(<><circle cx="12" cy="12" r="9" /><path d="M12 7v5l3 2" /></>);
export const BoltIcon = I(<path d="M13 2.5L4.5 13.5H12L11 21.5l8.5-11H12l1-8z" />);
export const ServerIcon = I(<><rect x="3.5" y="4" width="17" height="7" rx="2" /><rect x="3.5" y="13" width="17" height="7" rx="2" /><path d="M7 7.5h3M7 16.5h3" /></>);
export const CodeIcon = I(<><rect x="3" y="3" width="18" height="18" rx="4" /><path d="M10 9l-3 3 3 3M14 9l3 3-3 3" /></>);
export const BuildingIcon = I(<><rect x="5.5" y="3" width="13" height="18" rx="2" /><path d="M9 7h1M14 7h1M9 11h1M14 11h1M9 15h1M14 15h1M11 21v-3h2v3" /></>);
export const TrendBoxIcon = I(<><rect x="3.5" y="3.5" width="17" height="17" rx="3" /><path d="M7.5 15l3.5-3.5 2.5 2.5 3.5-4M14 10h3v3" /></>);
export const VerifiedIcon = I(<><circle cx="12" cy="12" r="9" /><path d="M8 12.5l3 3 5-6" /></>);
export const FolderChartIcon = I(<><path d="M3.5 7.5A2.5 2.5 0 016 5h3l2 2.5h7A2.5 2.5 0 0120.5 10v6.5a2.5 2.5 0 01-2.5 2.5H6a2.5 2.5 0 01-2.5-2.5v-9z" /><path d="M7.5 15l3-3 2 2 3.5-3.5M13.5 10.5H16V13" /></>);
export const WarningTriangleIcon = I(<><path d="M12 4.5L21 20H3L12 4.5z" /><path d="M12 10v4.5M12 17.2h.01" /></>);
export const PersonIcon = (p) => (
  <svg viewBox="0 0 24 24" fill="currentColor" aria-hidden="true" {...p}>
    <circle cx="12" cy="8.2" r="4.2" />
    <path d="M3.8 21c.7-4.4 4.1-7.2 8.2-7.2s7.5 2.8 8.2 7.2H3.8z" />
  </svg>
);
