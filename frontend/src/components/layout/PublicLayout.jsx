import { useState } from 'react';
import { Link, NavLink, useLocation } from 'react-router-dom';
import { Menu, X } from 'lucide-react';
import { useAuth } from '../../context/AuthContext';
import { Button } from '../ui';
import { BrandMark } from './BrandMark';

const NAV_LINKS = [
  { label: 'Home', to: '/' },
  { label: 'How it works', to: '/how-it-works' },
  { label: 'About', to: '/about' },
];

export function PublicLayout({ children }) {
  const [mobileMenuOpen, setMobileMenuOpen] = useState(false);
  const { isAuthenticated } = useAuth();
  const location = useLocation();

  return (
    <div className="min-h-screen bg-[#e5e7eb]/60 p-0 sm:p-4 lg:p-6">
      <div className="mx-auto flex min-h-[calc(100vh-3rem)] max-w-7xl flex-col overflow-hidden bg-surface sm:rounded-3xl sm:border sm:border-line sm:shadow-card">
        {/* Reference 2 minimal public topbar */}
        <header className="sticky top-0 z-30 border-b border-line bg-surface/95 px-5 py-3.5 backdrop-blur-sm sm:px-8">
          <div className="flex items-center justify-between gap-4">
            <Link to="/" className="shrink-0">
              <BrandMark />
            </Link>

            <nav className="hidden items-center gap-2 md:flex" aria-label="Public navigation">
              {NAV_LINKS.map((item) => (
                <NavLink
                  key={item.to}
                  to={item.to}
                  end={item.to === '/'}
                  className={({ isActive }) =>
                    `rounded-full px-3.5 py-1.5 text-sm font-medium transition ${
                      isActive ? 'bg-subtle text-ink font-semibold' : 'text-ink-secondary hover:text-ink'
                    }`
                  }
                >
                  {item.label}
                </NavLink>
              ))}
            </nav>

            <div className="hidden items-center gap-3 md:flex">
              {isAuthenticated ? (
                <Link to="/dashboard">
                  <Button variant="obsidian" size="md">
                    Open Workspace
                  </Button>
                </Link>
              ) : (
                <>
                  {location.pathname !== '/login' && (
                    <Link
                      to="/login"
                      className="px-3 py-2 text-sm font-medium text-ink-secondary transition hover:text-ink"
                    >
                      Sign in
                    </Link>
                  )}
                  <Link to="/register">
                    <Button variant="secondary" size="md">
                      Get started
                    </Button>
                  </Link>
                </>
              )}
            </div>

            <button
              type="button"
              onClick={() => setMobileMenuOpen((prev) => !prev)}
              className="inline-flex h-9 w-9 items-center justify-center rounded-xl border border-line text-ink md:hidden"
              aria-label="Toggle navigation menu"
            >
              {mobileMenuOpen ? <X className="h-4 w-4" /> : <Menu className="h-4 w-4" />}
            </button>
          </div>

          {mobileMenuOpen && (
            <div className="mt-3 space-y-1.5 border-t border-line pt-3 md:hidden">
              {NAV_LINKS.map((item) => (
                <NavLink
                  key={item.to}
                  to={item.to}
                  end={item.to === '/'}
                  onClick={() => setMobileMenuOpen(false)}
                  className={({ isActive }) =>
                    `block rounded-xl px-3 py-2 text-sm font-medium ${
                      isActive ? 'bg-subtle text-ink font-semibold' : 'text-ink-secondary hover:bg-subtle hover:text-ink'
                    }`
                  }
                >
                  {item.label}
                </NavLink>
              ))}
              <div className="flex gap-2 pt-2">
                {isAuthenticated ? (
                  <Link to="/dashboard" className="flex-1" onClick={() => setMobileMenuOpen(false)}>
                    <Button variant="obsidian" className="w-full">
                      Open Workspace
                    </Button>
                  </Link>
                ) : (
                  <>
                    <Link to="/login" className="flex-1" onClick={() => setMobileMenuOpen(false)}>
                      <Button variant="secondary" className="w-full">
                        Sign in
                      </Button>
                    </Link>
                    <Link to="/register" className="flex-1" onClick={() => setMobileMenuOpen(false)}>
                      <Button variant="obsidian" className="w-full">
                        Get started
                      </Button>
                    </Link>
                  </>
                )}
              </div>
            </div>
          )}
        </header>

        <main className="dot-grid-canvas flex-1">{children}</main>

        <footer className="border-t border-line bg-surface px-6 py-5 text-xs text-ink-muted sm:px-8">
          <div className="flex flex-wrap items-center justify-between gap-4">
            <span>MealRelay — Surplus Food Rescue &amp; Chain-of-Custody Platform</span>
            <div className="flex flex-wrap items-center gap-4 font-medium text-ink-secondary">
              <Link to="/how-it-works" className="hover:text-ink">
                How it works
              </Link>
              <Link to="/about" className="hover:text-ink">
                About
              </Link>
              <Link to="/login" className="hover:text-ink">
                Sign in
              </Link>
              <Link to="/register" className="hover:text-ink">
                Register
              </Link>
            </div>
          </div>
        </footer>
      </div>
    </div>
  );
}
