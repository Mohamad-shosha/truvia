/* Line icons for the Settings page and top-bar menus (1.6px stroke, 24px grid), drawn to match the designs. */
const s = { viewBox: '0 0 24 24', fill: 'none', stroke: 'currentColor', strokeWidth: 1.6, strokeLinecap: 'round', strokeLinejoin: 'round', 'aria-hidden': true };
const I = (paths) => (p) => (
  <svg width="20" height="20" {...s} {...p}>
    {paths}
  </svg>
);

export const PencilIcon = I(<><path d="M4 20l1-4.2L15.6 5.2a2 2 0 012.8 0l.4.4a2 2 0 010 2.8L8.2 19 4 20z" /><path d="M13.8 7l3.2 3.2" /></>);
export const ChevronIcon = I(<path d="M5 9l7 7 7-7" />);
export const VerifiedIcon = I(<><circle cx="12" cy="12" r="8.5" /><path d="M8.5 12.2l2.3 2.3 4.7-4.8" /></>);
export const LockIcon = I(<><rect x="5" y="10.5" width="14" height="10" rx="2" /><path d="M8 10.5V7.5a4 4 0 018 0v3" /><path d="M12 14.5v2" /></>);
export const CameraIcon = I(<><rect x="3" y="6.5" width="18" height="13" rx="3" /><path d="M8.5 6.5l1.5-2.5h4l1.5 2.5" /><circle cx="12" cy="13" r="3.3" /></>);
export const EyeIcon = I(<><path d="M2.5 12S6 5.5 12 5.5 21.5 12 21.5 12 18 18.5 12 18.5 2.5 12 2.5 12z" /><circle cx="12" cy="12" r="2.8" /></>);
export const EyeOffIcon = I(<><path d="M3 3l18 18" /><path d="M10.6 5.6A9.8 9.8 0 0112 5.5c6 0 9.5 6.5 9.5 6.5a16 16 0 01-3 3.8M6.5 7.2A16 16 0 002.5 12s3.5 6.5 9.5 6.5a9.6 9.6 0 004.3-1" /><path d="M9.9 9.9a2.8 2.8 0 004 4" /></>);
export const KeyIcon = I(<><circle cx="7" cy="12" r="3.5" /><path d="M10.5 12H21M17.5 12v3M14.5 12v2" /></>);
export const LaptopIcon = I(<><rect x="4.5" y="5" width="15" height="10.5" rx="1.5" /><path d="M2.5 19h19" /></>);
export const CheckCircleIcon = I(<><circle cx="12" cy="12" r="9" /><path d="M8 12.3l2.8 2.8L16 9.8" /></>);
export const WarnIcon = I(<><path d="M12 4l9 16H3l9-16z" /><path d="M12 10v4.5M12 17.5h.01" /></>);
export const DocCheckIcon = I(<><path d="M7 3.5h7l4 4V20a.5.5 0 01-.5.5h-10A.5.5 0 017 20V3.5z" /><path d="M14 3.5v4h4" /><path d="M9.8 14l1.8 1.8 3.2-3.4" /></>);
export const ShieldIcon = I(<><path d="M12 3l7.5 3v5.5c0 4.5-3.2 8.2-7.5 9.5-4.3-1.3-7.5-5-7.5-9.5V6L12 3z" /><path d="M9 12l2 2 4-4" /></>);
export const SparkIcon = I(<><path d="M12 4l1.5 4.5L18 10l-4.5 1.5L12 16l-1.5-4.5L6 10l4.5-1.5L12 4z" /><path d="M18 15l.7 1.8 1.8.7-1.8.7L18 20l-.7-1.8-1.8-.7 1.8-.7L18 15zM6 15l.5 1.2 1.2.5-1.2.5L6 18.4l-.5-1.2-1.2-.5 1.2-.5L6 15z" /></>);
export const SpeakerIcon = I(<><path d="M4 9.5h3.5L12 5.5v13l-4.5-4H4v-5z" /><path d="M15.5 9a4 4 0 010 6M18 6.5a7.5 7.5 0 010 11" /></>);
export const ChatIcon = I(<><path d="M5 4.5h14a1.5 1.5 0 011.5 1.5v9a1.5 1.5 0 01-1.5 1.5H10l-4.5 3.5V16.5H5A1.5 1.5 0 013.5 15V6A1.5 1.5 0 015 4.5z" /></>);
export const MailIcon = I(<><rect x="3.5" y="5.5" width="17" height="13" rx="1.5" /><path d="M4 6.5l8 6 8-6" /></>);
export const BellIcon = I(<><path d="M6 16V11a6 6 0 0112 0v5l1.5 2h-15L6 16z" /><path d="M10 20.5a2 2 0 004 0M12 8v3.5M12 14h.01" /></>);
export const TrendIcon = I(<><path d="M3.5 18l5-5.5 3.5 3 5.5-7" /><path d="M14.5 8.5h3v3" /><path d="M4 7.5l1 1M7 5l.5 1.5M3.5 11l1.5-.3" /></>);
export const BugIcon = I(<><rect x="7.5" y="8" width="9" height="12" rx="4.5" /><path d="M9.5 8V6.5a2.5 2.5 0 015 0V8M4 13h3.5M16.5 13H20M5 8.5l2.8 2M19 8.5l-2.8 2M5 18.5l2.8-2M19 18.5l-2.8-2M12 12v5" /></>);
export const MoonIcon = I(<path d="M20 13.5A8 8 0 1110.5 4a6.3 6.3 0 009.5 9.5z" />);
export const ClockIcon = I(<><circle cx="12" cy="12" r="8.5" /><path d="M12 7.5V12l3 2" /></>);
export const ArrowRightIcon = I(<path d="M5 12h14M13.5 6.5L19 12l-5.5 5.5" />);
export const TerminalIcon = I(<><rect x="3.5" y="5" width="17" height="14" rx="1.5" /><path d="M7.5 10l2.5 2-2.5 2M12 15h4" /></>);
export const DownloadIcon = I(<><path d="M12 4.5v11M7.5 11l4.5 4.5 4.5-4.5" /><path d="M5 19.5h14" /></>);
export const FileIcon = I(<><path d="M7 3.5h7l4 4V20a.5.5 0 01-.5.5h-10A.5.5 0 017 20V3.5z" /><path d="M14 3.5v4h4M9.5 12h1M9.5 15h1M9.5 18h1" /></>);
export const TrashIcon = I(<><path d="M5 7h14M10 4h4M7 7l1 12.5a1 1 0 001 .9h6a1 1 0 001-.9L17 7" /><path d="M10.5 10.5v6M13.5 10.5v6" /></>);
export const CloseIcon = I(<path d="M6 6l12 12M18 6L6 18" />);
export const InfoIcon = I(<><circle cx="12" cy="12" r="9" /><path d="M12 7.5v5.5M12 16.2h.01" /></>);
export const SignOutIcon = I(<><path d="M10 4H6.5A2.5 2.5 0 004 6.5v11A2.5 2.5 0 006.5 20H10" /><path d="M9 8l-4 4 4 4M5 12h10" /></>);
export const GearIcon = I(<><circle cx="12" cy="12" r="3" /><path d="M19.4 15a1.7 1.7 0 00.3 1.8l.1.1a2 2 0 11-2.8 2.8l-.1-.1a1.7 1.7 0 00-1.8-.3 1.7 1.7 0 00-1 1.5V21a2 2 0 11-4 0v-.1a1.7 1.7 0 00-1.1-1.5 1.7 1.7 0 00-1.8.3l-.1.1a2 2 0 11-2.8-2.8l.1-.1a1.7 1.7 0 00.3-1.8 1.7 1.7 0 00-1.5-1H3a2 2 0 110-4h.1a1.7 1.7 0 001.5-1.1 1.7 1.7 0 00-.3-1.8l-.1-.1a2 2 0 112.8-2.8l.1.1a1.7 1.7 0 001.8.3H9a1.7 1.7 0 001-1.5V3a2 2 0 114 0v.1a1.7 1.7 0 001 1.5 1.7 1.7 0 001.8-.3l.1-.1a2 2 0 112.8 2.8l-.1.1a1.7 1.7 0 00-.3 1.8V9a1.7 1.7 0 001.5 1H21a2 2 0 110 4h-.1a1.7 1.7 0 00-1.5 1z" /></>);
export const PersonIcon = (p) => (
  <svg width="20" height="20" viewBox="0 0 24 24" fill="currentColor" aria-hidden="true" {...p}>
    <circle cx="12" cy="8.5" r="4.5" />
    <path d="M3.5 21.5c.9-4.6 4.2-7.2 8.5-7.2s7.6 2.6 8.5 7.2z" />
  </svg>
);
