import { useState } from 'react';
import { useForm } from 'react-hook-form';
import { z } from 'zod';
import { zodResolver } from '@hookform/resolvers/zod';
import { Link, useNavigate } from 'react-router-dom';
import { Activity, Eye, EyeOff, Lock, ShieldCheck } from 'lucide-react';
import { useAuth } from '@/context/AuthContext';
import { ApiError } from '@/lib/apiClient';
import { BrandMark } from '@/shared/components/BrandMark';
import { useDocumentMeta } from '@/shared/hooks/useDocumentMeta';

const loginSchema = z.object({
  email: z.string().email('Enter a valid email address'),
  password: z.string().min(1, 'Password is required'),
});

const registerSchema = z.object({
  firstName: z.string().min(1, 'First name is required').max(100),
  lastName: z.string().min(1, 'Last name is required').max(100),
  email: z.string().email('Enter a valid email address'),
  password: z
    .string()
    .min(12, 'Password must be at least 12 characters')
    .max(128, 'Password must be at most 128 characters')
    .regex(/[A-Z]/, 'Must include an uppercase letter')
    .regex(/[0-9]/, 'Must include a number'),
});

type LoginForm = z.infer<typeof loginSchema>;
type RegisterForm = z.infer<typeof registerSchema>;

function AuthAside() {
  return (
    <div className="hidden lg:flex flex-col justify-between bg-sidebar border-r border-border p-10">
      <Link to="/" className="inline-flex w-fit" aria-label="Return to IncidentIQ landing page">
        <BrandMark subtitle="Production Incident Management" />
      </Link>

      <div className="space-y-6 max-w-md">
        <h2 className="text-2xl font-bold tracking-tight text-fg leading-snug">
          Deterministic log detection, grounded AI root cause analysis, and multi-tenant triage.
        </h2>
        <ul className="space-y-3 text-xs text-muted">
          <li className="flex items-start gap-2.5">
            <Activity className="h-4 w-4 text-fg shrink-0 mt-0.5" aria-hidden="true" />
            <span>High-throughput Kafka outbox log ingestion and sliding-window detection rules.</span>
          </li>
          <li className="flex items-start gap-2.5">
            <ShieldCheck className="h-4 w-4 text-emerald-400 shrink-0 mt-0.5" aria-hidden="true" />
            <span>Project-scoped RBAC with evidence-backed hypotheses from pgvector hybrid RAG.</span>
          </li>
          <li className="flex items-start gap-2.5">
            <Lock className="h-4 w-4 text-fg shrink-0 mt-0.5" aria-hidden="true" />
            <span>Bearer JWT access + single-flight refresh rotation without URL token exposure.</span>
          </li>
        </ul>
      </div>

      <p className="text-[11px] text-muted font-mono">
        IncidentIQ Operational Console &bull; Self-hosted SRE Control Plane
      </p>
    </div>
  );
}

export function LoginPage() {
  useDocumentMeta({
    title: 'Sign In — IncidentIQ',
    description: 'Authenticate to your IncidentIQ workspace.',
    robots: 'index,follow',
  });
  const [show, setShow] = useState(false);
  const { login } = useAuth();
  const navigate = useNavigate();
  const [serverError, setServerError] = useState<string | null>(null);
  const {
    register,
    handleSubmit,
    formState: { errors, isSubmitting },
  } = useForm<LoginForm>({ resolver: zodResolver(loginSchema) });

  const onSubmit = async (data: LoginForm) => {
    setServerError(null);
    try {
      await login(data.email.trim(), data.password);
      navigate('/dashboard');
    } catch (err) {
      setServerError(err instanceof ApiError ? err.message : 'Login failed');
    }
  };

  return (
    <div className="min-h-screen grid grid-cols-1 lg:grid-cols-2 bg-canvas">
      <AuthAside />
      <div className="flex items-center justify-center px-4 py-10">
        <div className="w-full max-w-md rounded-xl border border-border bg-surface p-6 shadow-xl space-y-5">
          <div className="flex items-center gap-2.5">
            <div className="h-8 w-8 rounded-md bg-primary flex items-center justify-center text-primary-fg font-bold text-xs lg:hidden">
              IQ
            </div>
            <div>
              <h1 className="text-lg font-bold">Sign in to IncidentIQ</h1>
              <p className="text-xs text-muted">Enter your credentials to open the workspace console</p>
            </div>
          </div>

          {serverError && (
            <div
              role="alert"
              className="rounded-md border border-red-500/40 bg-red-500/10 p-3 text-xs text-red-300"
            >
              {serverError}
            </div>
          )}

          <form onSubmit={handleSubmit(onSubmit)} className="space-y-4" noValidate>
            <div>
              <label htmlFor="login-email" className="block text-xs font-medium text-muted mb-1">
                Email Address
              </label>
              <input
                id="login-email"
                type="email"
                autoComplete="email"
                {...register('email')}
                className="field py-2"
              />
              {errors.email && <p className="mt-1 text-xs text-red-400">{errors.email.message}</p>}
            </div>

            <div>
              <div className="flex items-center justify-between mb-1">
                <label htmlFor="login-password" className="block text-xs font-medium text-muted">
                  Password
                </label>
                <button
                  type="button"
                  className="inline-flex items-center gap-1 text-[11px] text-fg underline-offset-2 hover:underline"
                  aria-pressed={show}
                  onClick={() => setShow((v) => !v)}
                >
                  {show ? <EyeOff className="h-3 w-3" aria-hidden="true" /> : <Eye className="h-3 w-3" aria-hidden="true" />}
                  <span>{show ? 'Hide' : 'Show'} password</span>
                </button>
              </div>
              <input
                id="login-password"
                type={show ? 'text' : 'password'}
                autoComplete="current-password"
                {...register('password')}
                className="field py-2"
              />
              {errors.password && <p className="mt-1 text-xs text-red-400">{errors.password.message}</p>}
            </div>

            <button
              type="submit"
              disabled={isSubmitting}
              className="primary w-full py-2.5 text-sm"
            >
              {isSubmitting ? 'Signing in...' : 'Sign In'}
            </button>
          </form>

          <p className="text-center text-xs text-muted">
            New to IncidentIQ?{' '}
            <Link to="/register" className="text-fg underline underline-offset-2 hover:opacity-80 font-medium">
              Create an account
            </Link>
          </p>
        </div>
      </div>
    </div>
  );
}

export function RegisterPage() {
  const [show, setShow] = useState(false);
  const { register: signup } = useAuth();
  const navigate = useNavigate();
  const [serverError, setServerError] = useState<string | null>(null);
  const {
    register,
    handleSubmit,
    formState: { errors, isSubmitting },
  } = useForm<RegisterForm>({ resolver: zodResolver(registerSchema) });

  const onSubmit = async (data: RegisterForm) => {
    setServerError(null);
    try {
      await signup({ ...data, email: data.email.trim() });
      navigate('/onboarding');
    } catch (err) {
      setServerError(err instanceof ApiError ? err.message : 'Registration failed');
    }
  };

  return (
    <div className="min-h-screen grid grid-cols-1 lg:grid-cols-2 bg-canvas">
      <AuthAside />
      <div className="flex items-center justify-center px-4 py-10">
        <div className="w-full max-w-md rounded-xl border border-border bg-surface p-6 shadow-xl space-y-5">
          <div>
            <h1 className="text-lg font-bold">Create IncidentIQ Account</h1>
            <p className="text-xs text-muted mt-0.5">
              Start monitoring services, telemetry logs, and AI root cause analyses
            </p>
          </div>

          {serverError && (
            <div
              role="alert"
              className="rounded-md border border-red-500/40 bg-red-500/10 p-3 text-xs text-red-300"
            >
              {serverError}
            </div>
          )}

          <form onSubmit={handleSubmit(onSubmit)} className="space-y-3.5" noValidate>
            <div className="grid grid-cols-2 gap-3">
              <div>
                <label htmlFor="reg-first" className="block text-xs font-medium text-muted mb-1">
                  First Name
                </label>
                <input id="reg-first" autoComplete="given-name" {...register('firstName')} className="field py-2" />
                {errors.firstName && <p className="mt-1 text-xs text-red-400">{errors.firstName.message}</p>}
              </div>
              <div>
                <label htmlFor="reg-last" className="block text-xs font-medium text-muted mb-1">
                  Last Name
                </label>
                <input id="reg-last" autoComplete="family-name" {...register('lastName')} className="field py-2" />
                {errors.lastName && <p className="mt-1 text-xs text-red-400">{errors.lastName.message}</p>}
              </div>
            </div>

            <div>
              <label htmlFor="reg-email" className="block text-xs font-medium text-muted mb-1">
                Work Email
              </label>
              <input id="reg-email" type="email" autoComplete="email" {...register('email')} className="field py-2" />
              {errors.email && <p className="mt-1 text-xs text-red-400">{errors.email.message}</p>}
            </div>

            <div>
              <div className="flex items-center justify-between mb-1">
                <label htmlFor="reg-password" className="block text-xs font-medium text-muted">
                  Password (min 12 chars, uppercase + digit)
                </label>
                <button
                  type="button"
                  className="inline-flex items-center gap-1 text-[11px] text-fg underline-offset-2 hover:underline"
                  aria-pressed={show}
                  onClick={() => setShow((v) => !v)}
                >
                  {show ? <EyeOff className="h-3 w-3" aria-hidden="true" /> : <Eye className="h-3 w-3" aria-hidden="true" />}
                  <span>{show ? 'Hide' : 'Show'}</span>
                </button>
              </div>
              <input
                id="reg-password"
                type={show ? 'text' : 'password'}
                autoComplete="new-password"
                {...register('password')}
                className="field py-2"
              />
              {errors.password && <p className="mt-1 text-xs text-red-400">{errors.password.message}</p>}
            </div>

            <button
              type="submit"
              disabled={isSubmitting}
              className="primary w-full py-2.5 text-sm"
            >
              {isSubmitting ? 'Creating account...' : 'Create Account'}
            </button>
          </form>

          <p className="text-center text-xs text-muted">
            Already have an account?{' '}
            <Link to="/login" className="text-fg underline underline-offset-2 hover:opacity-80 font-medium">
              Sign in
            </Link>
          </p>
        </div>
      </div>
    </div>
  );
}
