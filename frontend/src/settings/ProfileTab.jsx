import { useRef, useState } from 'react';
import { usePreferences } from '../context/PreferencesContext';
import { accountService } from '../services/accountService';
import { COUNTRIES } from '../admin/pages/AdminAddUser';
import { roleLabel } from '../utils/format';
import { CameraIcon, ChevronIcon, KeyIcon, LockIcon, PencilIcon, VerifiedIcon } from './icons';
import { UserPhoto } from './shared';
import Spinner from '../components/Spinner';

const GENDERS = ['Male', 'Female', 'Prefer not to say'];
const MAX_PHOTO = 2 * 1024 * 1024;

/** The editable copy of the profile fields. */
export function profileDraft(a) {
  return {
    firstName: a.firstName || '',
    lastName: a.lastName || '',
    birthday: a.birthday || '',
    phone: a.phone || '',
    gender: a.gender || '',
    country: a.country || '',
  };
}

export function validateProfile(p) {
  const e = {};
  if (!p.firstName.trim()) e.firstName = 'First name is required';
  else if (p.firstName.length > 60) e.firstName = 'First name is too long';
  if (p.lastName.length > 60) e.lastName = 'Last name is too long';
  if (p.phone && !/^[0-9+()\-. ]{0,40}$/.test(p.phone)) e.phone = 'Use digits, spaces and + ( ) - . only';
  if (p.birthday && new Date(p.birthday) >= new Date(new Date().toDateString())) e.birthday = 'Birthday must be in the past';
  return e;
}

function daysSince(iso) {
  return iso ? Math.max(0, Math.floor((Date.now() - new Date(iso).getTime()) / 86400000)) : null;
}

/** One bordered box of the Personal Information grid: label, inline input and a pencil (or chevron). */
function Box({ id, label, error, children, select = false }) {
  const ref = useRef(null);
  return (
    <div className={`st-box${error ? ' is-invalid' : ''}`} ref={ref}>
      <label htmlFor={id}>{label}</label>
      {children}
      {select ? (
        <span className="st-box__icon" aria-hidden="true">
          <ChevronIcon />
        </span>
      ) : (
        <button type="button" className="st-box__icon" aria-label={`Edit ${label}`} onClick={() => ref.current?.querySelector('input')?.focus()}>
          <PencilIcon />
        </button>
      )}
      {error && (
        <span className="st-box__err" id={`${id}-error`}>
          {error}
        </span>
      )}
    </div>
  );
}

export default function ProfileTab({ account, profile, setProfile, errors, onRetry, onAccountChange, onChangePassword }) {
  const { avatarUrl, setAvatarBlob } = usePreferences();
  const fileRef = useRef(null);
  const [photoBusy, setPhotoBusy] = useState(false);
  const [photoError, setPhotoError] = useState('');

  if (account.status === 'loading') {
    return (
      <div className="st-card" style={{ display: 'grid', placeItems: 'center' }}>
        <Spinner size={28} label="Loading profile" />
      </div>
    );
  }
  if (account.status === 'error') {
    return (
      <div className="st-card">
        <div className="a-alert a-alert--bad" id="profile-error" role="alert">
          {account.error}
        </div>
        <button type="button" className="a-btn" style={{ marginTop: 16 }} onClick={onRetry}>
          Try again
        </button>
      </div>
    );
  }

  const a = account.data;
  const set = (field) => (e) => setProfile((p) => ({ ...p, [field]: e.target.value }));
  const age = daysSince(a.passwordChangedAt);
  const secure = typeof window !== 'undefined' && window.location.protocol === 'https:';

  async function pickPhoto(e) {
    const file = e.target.files?.[0];
    e.target.value = '';
    if (!file) return;
    setPhotoError('');
    if (!/^image\/(png|jpeg|webp)$/.test(file.type)) {
      setPhotoError('Use a PNG, JPEG or WebP image.');
      return;
    }
    if (file.size > MAX_PHOTO) {
      setPhotoError('The photo must be 2 MB or smaller.');
      return;
    }
    setPhotoBusy(true);
    try {
      const saved = await accountService.uploadAvatar(file);
      setAvatarBlob(file);
      onAccountChange(saved);
    } catch (err) {
      setPhotoError(err.message || 'The photo could not be uploaded.');
    } finally {
      setPhotoBusy(false);
    }
  }

  async function removePhoto() {
    setPhotoError('');
    setPhotoBusy(true);
    try {
      await accountService.removeAvatar();
      setAvatarBlob(null);
      onAccountChange({ ...a, avatarUpdatedAt: null });
    } catch (err) {
      setPhotoError(err.message || 'The photo could not be removed.');
    } finally {
      setPhotoBusy(false);
    }
  }

  return (
    <>
      <div className="st-card st-id">
        <UserPhoto url={avatarUrl} className="st-photo" alt="Your profile photo" />
        {!avatarUrl && <span className="sr-only">No profile photo</span>}
        <div className="st-id__main">
          <div className="st-id__name">
            <span id="profile-name">{a.fullName}</span>
            <span className="st-verified" title="Account provisioned and verified by your administrator">
              <VerifiedIcon /> Verified Enterprise User
            </span>
          </div>
          <div className="st-id__role" id="profile-roles">
            {a.roles.map(roleLabel).join(', ')}
          </div>
          {photoError && (
            <div className="st-box__err" role="alert" style={{ marginTop: 8 }}>
              {photoError}
            </div>
          )}
        </div>
        <span className="st-secure" title={secure ? 'This session uses an encrypted connection' : 'Signed tokens; HttpOnly refresh cookie'}>
          <LockIcon /> {secure ? 'Session Encrypted' : 'Session Secured'}
        </span>
        <div className="st-id__actions">
          <button type="button" className="a-btn a-btn--danger" onClick={removePhoto} disabled={photoBusy || !a.avatarUpdatedAt}>
            Remove Photo
          </button>
          <button type="button" className="a-btn" onClick={() => fileRef.current?.click()} disabled={photoBusy}>
            <CameraIcon /> {photoBusy ? 'Uploading…' : 'Edit Photo'}
          </button>
          <input ref={fileRef} type="file" accept="image/png,image/jpeg,image/webp" hidden onChange={pickPhoto} aria-label="Choose a profile photo" />
        </div>
      </div>

      <div className="st-card">
        <div className="st-card__head">
          <div>
            <h2>Personal Information</h2>
            <p className="st-card__sub">Update your personal details and contact points.</p>
          </div>
        </div>
        <div className="st-grid">
          <Box id="pf-first" label="First Name" error={errors.firstName}>
            <input id="pf-first" value={profile.firstName} onChange={set('firstName')} maxLength={60} autoComplete="given-name" aria-invalid={!!errors.firstName} />
          </Box>
          <Box id="pf-last" label="Last Name" error={errors.lastName}>
            <input id="pf-last" value={profile.lastName} onChange={set('lastName')} maxLength={60} autoComplete="family-name" />
          </Box>
          <Box id="pf-birthday" label="Birthday" error={errors.birthday}>
            <input id="pf-birthday" type="date" value={profile.birthday} onChange={set('birthday')} max={new Date().toISOString().slice(0, 10)} />
          </Box>
          <div className="st-box">
            <span className="st-box__label">Email Address</span>
            <span className="st-box__value" id="profile-email">
              {a.email}
              <VerifiedIcon aria-label="Verified" />
            </span>
          </div>
          <Box id="pf-phone" label="Phone Number" error={errors.phone}>
            <input id="pf-phone" type="tel" value={profile.phone} onChange={set('phone')} maxLength={40} autoComplete="tel" placeholder="Add a phone number" />
          </Box>
          <Box id="pf-gender" label="Gender" select>
            <select id="pf-gender" value={profile.gender} onChange={set('gender')}>
              <option value="">Not specified</option>
              {GENDERS.map((g) => (
                <option key={g}>{g}</option>
              ))}
            </select>
          </Box>
          <Box id="pf-country" label="Country" select>
            <select id="pf-country" value={profile.country} onChange={set('country')}>
              <option value="">Not specified</option>
              {[...new Set([...(profile.country ? [profile.country] : []), ...COUNTRIES])].map((c) => (
                <option key={c}>{c}</option>
              ))}
            </select>
          </Box>
        </div>
      </div>

      <div className="st-card">
        <div className="st-card__head">
          <div>
            <h2>Account</h2>
            <p className="st-card__sub">Authentication credentials and localization preferences.</p>
          </div>
        </div>
        <div className="st-pass">
          <div>
            <strong>Password</strong>
            <div className="st-pass__dots">
              <span aria-hidden="true">••••••••••••••••</span>
              <span className={`st-age${age === null ? ' st-age--warn' : ''}`}>
                {age === null ? 'Set by your administrator' : age === 0 ? 'Last changed today' : `Last changed ${age}d ago`}
              </span>
            </div>
          </div>
          <button type="button" className="st-linkbtn" onClick={onChangePassword}>
            Change
          </button>
        </div>
        <div className="st-banner">
          <KeyIcon />
          <div className="st-banner__main">
            <strong>Sign-in protection enforced</strong>
            <span>Repeated failed sign-ins lock the account for 15 minutes, and a disabled account is signed out everywhere at once.</span>
          </div>
          <span className="st-outline-pill">Active</span>
        </div>
      </div>
    </>
  );
}
