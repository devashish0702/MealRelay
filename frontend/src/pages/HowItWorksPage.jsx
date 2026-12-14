import { Link } from 'react-router-dom';
import {
  ArrowRight,
  Building2,
  CheckCircle2,
  ClipboardCheck,
  KeyRound,
  PackagePlus,
  ShieldCheck,
  Truck,
} from 'lucide-react';
import { PublicLayout } from '../components/layout';
import { Badge, Button, Card } from '../components/ui';

const WORKFLOW_STEPS = [
  {
    step: '01',
    title: 'Register & Verify Organization or Courier Profile',
    actor: 'Provider / NGO / Volunteer → Admin',
    icon: ShieldCheck,
    detail:
      'Providers, NGOs, and Volunteers submit permits, service radius, or vehicle capacity. Accounts start in PENDING status until reviewed by a MealRelay Admin.',
  },
  {
    step: '02',
    title: 'Publish Surplus Food With Safety Controls',
    actor: 'Verified Provider',
    icon: PackagePlus,
    detail:
      'Kitchens list meal category, total quantity, pickup deadline, and UTC expiry. Cooked meals require preparation timestamps within 12 hours.',
  },
  {
    step: '03',
    title: 'Discover & Split Partial Claims Safely',
    actor: 'Verified NGO(s)',
    icon: ClipboardCheck,
    detail:
      'Multiple NGOs can claim portions of the same batch concurrently. Row-level PESSIMISTIC_WRITE locks guarantee available quantity never goes negative.',
  },
  {
    step: '04',
    title: 'Dispatch or Self-Accept Volunteer Courier',
    actor: 'Verified Volunteer / NGO',
    icon: Truck,
    detail:
      'Available volunteers accept open tasks or get assigned by the claiming NGO. Active assignments prevent double-booking a volunteer.',
  },
  {
    step: '05',
    title: 'Dual-Step Cryptographic OTP Handoff',
    actor: 'Provider → Volunteer → NGO',
    icon: KeyRound,
    detail:
      'Providers issue a one-time BCrypt-hashed Pickup OTP verified at kitchen pickup. Claiming NGOs issue a separate Delivery OTP to confirm drop-off receipt.',
  },
  {
    step: '06',
    title: 'Audit Trail & Completion Rollout',
    actor: 'MealRelay Platform',
    icon: CheckCircle2,
    detail:
      'When all portions of a donation are verified delivered, the parent donation closes as COMPLETED, volunteers return to AVAILABLE, and every transition is logged.',
  },
];

export function HowItWorksPage() {
  return (
    <PublicLayout>
      <section className="px-5 py-12 sm:px-10 sm:py-16">
        <div className="mx-auto max-w-5xl space-y-10">
          <div className="text-center">
            <Badge tone="lime" className="mb-4">
              End-to-End Rescue Chain
            </Badge>
            <h1 className="text-3xl font-bold tracking-tight text-ink sm:text-4xl">
              How MealRelay protects food safety
              <span className="block text-ink-muted">from kitchen handoff to shelter verification</span>
            </h1>
            <p className="mx-auto mt-3 max-w-2xl text-sm text-ink-secondary">
              Every state transition is backed by PostgreSQL transactions, strict role boundaries, and salted OTP hashes.
            </p>
          </div>

          <div className="grid gap-4 md:grid-cols-2 lg:grid-cols-3">
            {WORKFLOW_STEPS.map((item) => {
              const Icon = item.icon;
              return (
                <Card key={item.step} className="flex flex-col justify-between gap-4">
                  <div>
                    <div className="flex items-center justify-between">
                      <div className="flex h-10 w-10 items-center justify-center rounded-xl bg-subtle text-ink">
                        <Icon className="h-5 w-5" />
                      </div>
                      <span className="text-xs font-bold text-ink-muted tabular-nums">STEP {item.step}</span>
                    </div>
                    <h2 className="mt-4 text-base font-semibold text-ink">{item.title}</h2>
                    <p className="mt-1 text-[11px] font-semibold text-limebrand-deep">{item.actor}</p>
                    <p className="mt-2 text-xs leading-relaxed text-ink-secondary">{item.detail}</p>
                  </div>
                </Card>
              );
            })}
          </div>

          <Card variant="highlight" className="flex flex-wrap items-center justify-between gap-4 p-6 sm:p-8">
            <div className="max-w-xl">
              <div className="flex items-center gap-2 text-xs font-semibold uppercase tracking-wider text-white/80">
                <Building2 className="h-4 w-4" />
                <span>Ready to join?</span>
              </div>
              <h3 className="mt-2 text-xl font-bold text-white">Start your verification onboarding today</h3>
              <p className="mt-1 text-xs text-white/90">
                Choose the dedicated registration flow for your Provider kitchen, NGO shelter, or Volunteer role.
              </p>
            </div>
            <div className="flex flex-wrap gap-2.5">
              <Link to="/register/provider">
                <Button variant="obsidian" size="md">
                  Provider Signup
                </Button>
              </Link>
              <Link to="/register/ngo">
                <Button variant="secondary" size="md">
                  NGO Signup
                </Button>
              </Link>
              <Link to="/register/volunteer">
                <Button variant="secondary" size="md" iconRight={<ArrowRight className="h-3.5 w-3.5" />}>
                  Volunteer Signup
                </Button>
              </Link>
            </div>
          </Card>
        </div>
      </section>
    </PublicLayout>
  );
}
