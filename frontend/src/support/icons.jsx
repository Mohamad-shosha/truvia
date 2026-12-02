const s = { viewBox: '0 0 24 24', fill: 'none', stroke: 'currentColor', strokeWidth: 1.7, strokeLinecap: 'round', strokeLinejoin: 'round', 'aria-hidden': true };
const I = (paths) => (p) => (
  <svg width="20" height="20" {...s} {...p}>
    {paths}
  </svg>
);

export const ChatIcon = I(<><path d="M4 12a8 7 0 118 7c-1.4 0-2.7-.3-3.8-.8L4 19.5l1.1-3.6A6.6 6.6 0 014 12z" /><path d="M8.5 12h7" /></>);
export const MailIcon = I(<><rect x="3.5" y="5.5" width="17" height="13" rx="2" /><path d="M4 7l8 6 8-6" /></>);
export const PhoneIcon = I(<path d="M6.5 3.5h3l1.5 4-2 1.3a10 10 0 005.2 5.2l1.3-2 4 1.5v3a2 2 0 01-2.2 2A16.5 16.5 0 014.5 5.7a2 2 0 012-2.2z" />);
export const HelpIcon = I(<><circle cx="12" cy="12" r="9" /><path d="M9.5 9.5a2.5 2.5 0 114 2c-.9.6-1.5 1.1-1.5 2.2" /><path d="M12 17h.01" /></>);
export const TicketIcon = I(<><path d="M4 5.5h16v10H9.5L5 19v-3.5H4z" /><path d="M8.5 9.5h7M8.5 12.5h4" /></>);
export const SendIcon = I(<><path d="M21 3L10 14" /><path d="M21 3l-6.5 18-4.5-7-7-4.5L21 3z" /></>);
export const ClipIcon = I(<path d="M20 11.5l-8.2 8.2a5 5 0 01-7.1-7.1l8.5-8.5a3.3 3.3 0 014.7 4.7l-8.5 8.5a1.7 1.7 0 01-2.4-2.4l7.8-7.8" />);
export const CloseIcon = I(<path d="M6 6l12 12M18 6L6 18" />);
export const ChevronIcon = I(<path d="M6 9l6 6 6-6" />);
export const SparkIcon = I(<><path d="M12 4l1.5 4.5L18 10l-4.5 1.5L12 16l-1.5-4.5L6 10l4.5-1.5L12 4z" /><path d="M18 15l.7 1.8 1.8.7-1.8.7L18 20l-.7-1.8-1.8-.7 1.8-.7L18 15zM6 15l.5 1.2 1.2.5-1.2.5L6 18.4l-.5-1.2-1.2-.5 1.2-.5L6 15z" /></>);
export const SearchIcon = I(<><circle cx="11" cy="11" r="6.5" /><path d="M16 16l4.5 4.5" /></>);
