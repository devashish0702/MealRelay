import { Link } from 'react-router-dom';
import { ArrowRight, Building2, CheckCircle2, Lock, Truck } from 'lucide-react';
import { PublicLayout } from '../components/layout';
import { AlertBanner, Badge, Button, Card } from '../components/ui';

const REGISTRATION_FLOWS = [
  {
    role: 'PROVIDER',
    title: 'Food Provider',
    subtitle: 'Restaurants, Hotels, Hostels & Canteens',
    to: '/register/provider',
    icon: Building2,
    badge: 'Org + Kitchen Permit',
    highlights: [
      'Register provider organization & subtype',
      'Set operating hours and pickup location',
      'Issue one-time Pickup OTPs once verified',
    ],
  },
  {
    role: 'NGO',
    title: 'NGO / Shelter',
    subtitle: 'Verified Relief & Community Organizations',
    to: '/register/ngo',
    icon: CheckCircle2,
    badge: 'Org + Capacity',
    highlights: [
      'Configure service radius & beneficiary capacity',
      'Discover & claim partial or full food batches',
      'Issue Delivery OTPs to verify shelter drop-offs',
    ],
  },
  {
    role: 'VOLUNTEER',
    title: 'Volunteer Courier',
    subtitle: 'Independent Pickup & Delivery Riders',
    to: '/register/volunteer',
    icon: Truck,
    badge: 'Vehicle + Capacity',
    highlights: [
      'Register vehicle type & carrying capacity (kg)',
      'Toggle AVAILABLE / OFFLINE status on demand',
      'Accept open delivery tasks in your city',
    ],
  },
];

export function RegisterPage() {
  return (
    <PublicLayout>
      <div className="mx-auto max-w-5xl px-5 py-12 sm:px-8 sm:py-16">
        <div className="mb-8 text-center">
          <Badge tone="lime" className="mb-3">
            Role-Specific Onboarding
          </Badge>
          <h1 className="text-3xl font-bold tracking-tight text-ink sm:text-4xl">
            Choose your MealRelay registration flow
          </h1>
          <p className="mx-auto mt-2 max-w-xl text-sm text-ink-secondary">
            Select how you participate in food surplus rescue. Each role collects tailored verification details.
          </p>
        </div>

        <div className="grid gap-4 md:grid-cols-3">
          {REGISTRATION_FLOWS.map((flow) => {
            const Icon = flow.icon;
            return (
              <Card key={flow.role} className="flex flex-col justify-between gap-6 transition hover:shadow-float">
                <div>
                  <div className="flex items-center justify-between gap-2">
                    <div className="flex h-11 w-11 items-center justify-center rounded-xl bg-subtle text-ink">
                      <Icon className="h-5 w-5" />
                    </div>
                    <Badge tone="neutral">{flow.badge}</Badge>
                  </div>
                  <h2 className="mt-4 text-lg font-bold text-ink">{flow.title}</h2>
                  <p className="text-xs font-medium text-ink-muted">{flow.subtitle}</p>
                  <ul className="mt-4 space-y-2 text-xs text-ink-secondary">
                    {flow.highlights.map((line) => (
                      <li key={line} className="flex items-start gap-2">
                        <span className="mt-1 h-1.5 w-1.5 shrink-0 rounded-full bg-limebrand" />
                        <span>{line}</span>
                      </li>
                    ))}
                  </ul>
                </div>

                <Link to={flow.to}>
                  <Button variant="obsidian" className="w-full" iconRight={<ArrowRight className="h-4 w-4" />}>
                    Continue as {flow.title}
                  </Button>
                </Link>
              </Card>
            );
          })}
        </div>

        <AlertBanner
          tone="info"
          title="No Public Admin Signup"
          message="Platform Administrator accounts cannot be created publicly and are provisioned securely by system governance."
          className="mt-6"
        />

        <p className="mt-6 text-center text-xs text-ink-muted">
          Already verified or registered?{' '}
          <Link to="/login" className="font-semibold text-ink hover:underline">
            Sign in instead
          </Link>
        </p>
      </div>
    </PublicLayout>
  );
}
