import { useState } from 'react';
import { Link, useLocation, useNavigate } from 'react-router-dom';
import { ArrowRight, Eye, EyeOff } from 'lucide-react';
import { PublicLayout } from '../components/layout';
import { AlertBanner, Button, Card, Input } from '../components/ui';
import { useAuth } from '../context/AuthContext';
import { validateLogin } from '../utils/authValidation';

export function LoginPage() {
  const { login, loading } = useAuth();
  const navigate = useNavigate();
  const location = useLocation();
  const redirectTarget = location.state?.from || '/dashboard';

  const [email, setEmail] = useState('');
  const [password, setPassword] = useState('');
  const [showPassword, setShowPassword] = useState(false);
  const [error, setError] = useState(null);
  const [successMsg, setSuccessMsg] = useState(null);
  const [fieldErrors, setFieldErrors] = useState({});

  const handleSubmit = async (e) => {
    e.preventDefault();
    setError(null);
    setSuccessMsg(null);

    const validation = validateLogin({ email, password });
    if (Object.keys(validation).length > 0) {
      setFieldErrors(validation);
      return;
    }
    setFieldErrors({});

    try {
      const profile = await login({ email: email.trim(), password });
      setSuccessMsg(`Signed in as ${profile?.fullName || email.trim()}. Opening workspace...`);
      navigate(redirectTarget, { replace: true });
    } catch (err) {
      setError(err.message || 'Sign in failed');
      if (err.validationErrors) {
        setFieldErrors(err.validationErrors);
      }
    }
  };

  return (
    <PublicLayout>
      <div className="mx-auto flex max-w-md flex-col justify-center px-5 py-12 sm:py-16">
        <Card className="p-6 sm:p-8 shadow-float">
          <div className="mb-6">
            <h1 className="text-2xl font-bold tracking-tight text-ink">Welcome back</h1>
            <p className="mt-1 text-sm text-ink-muted">
              Sign in with your MealRelay email and password.
            </p>
          </div>

          {error && <AlertBanner tone="danger" message={error} className="mb-4" />}
          {successMsg && <AlertBanner tone="success" message={successMsg} className="mb-4" />}

          <form noValidate onSubmit={handleSubmit} className="space-y-4">
            <Input
              id="login-email"
              label="Email address"
              type="email"
              autoComplete="email"
              placeholder="coordinator@organization.org"
              value={email}
              onChange={(e) => setEmail(e.target.value)}
              error={fieldErrors.email}
              required
            />

            <div className="relative">
              <Input
                id="login-password"
                label="Password"
                type={showPassword ? 'text' : 'password'}
                autoComplete="current-password"
                placeholder="Enter your password"
                value={password}
                onChange={(e) => setPassword(e.target.value)}
                error={fieldErrors.password}
                className="pr-10"
                required
              />
              <button
                type="button"
                onClick={() => setShowPassword((prev) => !prev)}
                aria-label={showPassword ? 'Hide password' : 'Show password'}
                className="absolute right-2.5 top-[31px] rounded-lg p-1.5 text-ink-muted hover:bg-subtle hover:text-ink"
              >
                {showPassword ? <EyeOff className="h-4 w-4" /> : <Eye className="h-4 w-4" />}
              </button>
            </div>

            <Button
              type="submit"
              variant="obsidian"
              size="lg"
              loading={loading}
              iconRight={<ArrowRight className="h-4 w-4" />}
              className="w-full"
            >
              {loading ? 'Signing in...' : 'Sign in'}
            </Button>
          </form>

          <div className="mt-6 border-t border-line pt-5 text-center">
            <p className="text-xs text-ink-muted">New to MealRelay? Choose your onboarding path:</p>
            <div className="mt-2.5 flex flex-wrap justify-center gap-2 text-xs font-semibold">
              <Link to="/register/provider" className="rounded-full bg-subtle px-3 py-1 text-ink hover:bg-line">
                Provider
              </Link>
              <Link to="/register/ngo" className="rounded-full bg-subtle px-3 py-1 text-ink hover:bg-line">
                NGO
              </Link>
              <Link to="/register/volunteer" className="rounded-full bg-subtle px-3 py-1 text-ink hover:bg-line">
                Volunteer
              </Link>
            </div>
          </div>
        </Card>
      </div>
    </PublicLayout>
  );
}
