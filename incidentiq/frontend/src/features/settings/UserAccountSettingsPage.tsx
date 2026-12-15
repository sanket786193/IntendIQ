import { useState } from 'react';
import { useMutation } from '@tanstack/react-query';
import { Lock, User } from 'lucide-react';
import { useAuth } from '@/context/AuthContext';
import { authApi } from '@/lib/endpoints';
import { ApiError } from '@/lib/apiClient';
import { Card, StatusBadge, formatDateTime } from '@/components/ui/Badges';
import { ErrorPanel, PageHeader } from '@/components/ui/DataState';
import { getStoredTimezone, setStoredTimezone } from '@/shared/utils/format';

const TIMEZONES = [
  'UTC',
  'Asia/Kolkata',
  'Europe/London',
  'America/New_York',
  'America/Los_Angeles',
  'Asia/Tokyo',
];

export function UserAccountSettingsPage() {
  const { user, logout } = useAuth();
  const [timezone, setTimezone] = useState(() => getStoredTimezone() || '');
  const [currentPassword, setCurrentPassword] = useState('');
  const [newPassword, setNewPassword] = useState('');
  const [error, setError] = useState<string | null>(null);

  const changePwdMut = useMutation({
    mutationFn: () => authApi.changePassword({ currentPassword, newPassword }),
    onSuccess: () => void logout(),
    onError: (err) => setError(err instanceof ApiError ? err.message : 'Password change failed'),
  });

  return (
    <div className="space-y-5 max-w-2xl">
      <PageHeader
        title="My Account & Security"
        subtitle="User identity, display timezone preferences & password rotation"
      />

      {error && <ErrorPanel message={error} />}

      <Card className="space-y-4 text-xs">
        <div className="flex items-center justify-between gap-2">
          <div className="flex items-center gap-2.5">
            <div className="rounded-full bg-elevated border border-border p-2 text-fg">
              <User className="h-4 w-4" aria-hidden="true" />
            </div>
            <div>
              <h2 className="text-sm font-semibold">
                {user?.firstName} {user?.lastName}
              </h2>
              <p className="text-muted">{user?.email}</p>
            </div>
          </div>
          {user?.status && <StatusBadge status={user.status} />}
        </div>

        <dl className="grid grid-cols-1 sm:grid-cols-2 gap-2 rounded border border-border bg-canvas p-3">
          <div>
            <dt className="text-muted">Global Roles</dt>
            <dd className="font-mono text-fg mt-0.5">{user?.roles?.join(', ') || 'USER'}</dd>
          </div>
          <div>
            <dt className="text-muted">Member Since</dt>
            <dd className="tabular-nums text-fg mt-0.5">{formatDateTime(user?.createdAt)}</dd>
          </div>
        </dl>

        <label className="block space-y-1 text-muted">
          <span>Display Timezone</span>
          <select
            className="field text-xs"
            value={timezone}
            onChange={(e) => {
              setTimezone(e.target.value);
              setStoredTimezone(e.target.value);
            }}
          >
            <option value="">Device local timezone</option>
            {TIMEZONES.map((z) => (
              <option key={z} value={z}>
                {z}
              </option>
            ))}
          </select>
        </label>
      </Card>

      <Card className="space-y-4">
        <div className="flex items-center gap-2">
          <Lock className="h-4 w-4 text-fg" aria-hidden="true" />
          <h2 className="text-sm font-semibold">Change Password</h2>
        </div>
        <p className="text-xs text-muted">
          Changing your password revokes active refresh sessions and signs you out immediately.
        </p>

        <form
          className="space-y-3 text-xs"
          onSubmit={(e) => {
            e.preventDefault();
            setError(null);
            changePwdMut.mutate();
          }}
        >
          <label className="block space-y-1 text-muted">
            <span>Current password</span>
            <input
              className="field"
              type="password"
              autoComplete="current-password"
              required
              value={currentPassword}
              onChange={(e) => setCurrentPassword(e.target.value)}
            />
          </label>
          <label className="block space-y-1 text-muted">
            <span>New password (min 12 chars, uppercase & digit)</span>
            <input
              className="field"
              type="password"
              autoComplete="new-password"
              required
              minLength={12}
              maxLength={128}
              value={newPassword}
              onChange={(e) => setNewPassword(e.target.value)}
            />
          </label>
          <button type="submit" disabled={changePwdMut.isPending} className="primary">
            {changePwdMut.isPending ? 'Updating...' : 'Change password and sign out'}
          </button>
        </form>
      </Card>
    </div>
  );
}
