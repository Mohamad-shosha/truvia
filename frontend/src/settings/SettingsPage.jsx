import { useCallback, useEffect, useMemo, useState } from 'react';
import { useSearchParams } from 'react-router-dom';
import { useAuth } from '../context/AuthContext';
import { usePreferences } from '../context/PreferencesContext';
import { accountService } from '../services/accountService';
import ProfileTab, { profileDraft, validateProfile } from './ProfileTab';
import SecurityTab from './SecurityTab';
import PreferencesTab from './PreferencesTab';
import NotificationsTab from './NotificationsTab';
import AiTab from './AiTab';
import '../styles/settings.css';

const TABS = [
  { key: 'profile', label: 'Profile' },
  { key: 'security', label: 'Security' },
  { key: 'preferences', label: 'Preferences' },
  { key: 'notifications', label: 'Notifications' },
  { key: 'ai', label: 'AI Assistant' },
];

const same = (a, b) => JSON.stringify(a) === JSON.stringify(b);

/** Settings page (design: Setting_Profile / Security / Preferences / Notifications / AI Assistant). */
export default function SettingsPage() {
  const [params, setParams] = useSearchParams();
  const tab = TABS.some((t) => t.key === params.get('tab')) ? params.get('tab') : 'profile';
  const { updateUser } = useAuth();
  const { prefs, loaded, savePrefs } = usePreferences();

  const [account, setAccount] = useState({ status: 'loading', data: null, error: '' });
  const [profile, setProfile] = useState(null);
  const [draft, setDraft] = useState(prefs);
  const [saving, setSaving] = useState(false);
  const [notice, setNotice] = useState(null);
  const [showErrors, setShowErrors] = useState(false);

  const loadAccount = useCallback(() => {
    let alive = true;
    setAccount({ status: 'loading', data: null, error: '' });
    accountService
      .getAccount()
      .then((data) => {
        if (!alive) return;
        setAccount({ status: 'ready', data, error: '' });
        setProfile(profileDraft(data));
      })
      .catch((err) => alive && setAccount({ status: 'error', data: null, error: err.message || 'Could not load your profile.' }));
    return () => {
      alive = false;
    };
  }, []);
  useEffect(() => loadAccount(), [loadAccount]);

  // Start editing from the saved preferences once they arrive.
  useEffect(() => {
    if (loaded) setDraft(prefs);
    // eslint-disable-next-line react-hooks/exhaustive-deps
  }, [loaded]);

  const profileDirty = !!account.data && !!profile && !same(profile, profileDraft(account.data));
  const prefsDirty = !same(draft, prefs);
  const dirty = profileDirty || prefsDirty;
  const profileErrors = useMemo(() => (profile ? validateProfile(profile) : {}), [profile]);

  useEffect(() => {
    if (!dirty) return undefined;
    const warn = (e) => {
      e.preventDefault();
      e.returnValue = '';
    };
    window.addEventListener('beforeunload', warn);
    return () => window.removeEventListener('beforeunload', warn);
  }, [dirty]);

  async function save() {
    setNotice(null);
    if (profileDirty && Object.keys(profileErrors).length) {
      setShowErrors(true);
      setParams({ tab: 'profile' });
      setNotice({ kind: 'bad', text: 'Check the highlighted profile fields.' });
      return;
    }
    setSaving(true);
    try {
      if (profileDirty) {
        const saved = await accountService.updateAccount({
          firstName: profile.firstName,
          lastName: profile.lastName,
          phone: profile.phone,
          country: profile.country,
          birthday: profile.birthday || null,
          gender: profile.gender,
        });
        setAccount({ status: 'ready', data: saved, error: '' });
        setProfile(profileDraft(saved));
        updateUser({ fullName: saved.fullName });
      }
      if (prefsDirty) setDraft(await savePrefs(draft));
      setShowErrors(false);
      setNotice({ kind: 'ok', text: 'Your changes have been saved.' });
    } catch (err) {
      setNotice({ kind: 'bad', text: err.message || 'Your changes could not be saved.' });
    } finally {
      setSaving(false);
    }
  }

  const onAccountChange = (data) => {
    setAccount({ status: 'ready', data, error: '' });
    setProfile((p) => ({ ...(p || profileDraft(data)) }));
  };

  return (
    <section className="st-page" aria-labelledby="settings-title">
      <header className="st-head">
        <div>
          <h1 id="settings-title">Settings</h1>
          <p>Manage your account information and preferences.</p>
        </div>
        <button type="button" id="settings-save" className="a-btn a-btn--primary st-save" onClick={save} disabled={!dirty || saving}>
          {saving ? 'Saving…' : 'Save Changes'}
        </button>
      </header>

      <div className="st-tabs" role="tablist" aria-label="Settings sections">
        {TABS.map((t) => (
          <button
            key={t.key}
            type="button"
            role="tab"
            id={`tab-${t.key}`}
            aria-selected={tab === t.key}
            aria-controls={`panel-${t.key}`}
            className="st-tab"
            onClick={() => setParams(t.key === 'profile' ? {} : { tab: t.key })}
          >
            {t.label}
          </button>
        ))}
      </div>

      {notice && (
        <div className={`a-alert ${notice.kind === 'bad' ? 'a-alert--bad' : ''}`} role={notice.kind === 'bad' ? 'alert' : 'status'} id="settings-notice">
          {notice.text}
        </div>
      )}

      <div className="st-panel" role="tabpanel" id={`panel-${tab}`} aria-labelledby={`tab-${tab}`}>
        {tab === 'profile' && (
          <ProfileTab
            account={account}
            profile={profile}
            setProfile={setProfile}
            errors={showErrors ? profileErrors : {}}
            onRetry={loadAccount}
            onAccountChange={onAccountChange}
            onChangePassword={() => setParams({ tab: 'security' })}
          />
        )}
        {tab === 'security' && <SecurityTab account={account.data} onPasswordChanged={loadAccount} />}
        {tab === 'preferences' && <PreferencesTab draft={draft} setDraft={setDraft} />}
        {tab === 'notifications' && <NotificationsTab draft={draft} setDraft={setDraft} email={account.data?.email} />}
        {tab === 'ai' && <AiTab draft={draft} setDraft={setDraft} />}
      </div>
    </section>
  );
}
