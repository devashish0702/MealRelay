import { Link } from 'react-router-dom';
import { ArrowRight, HeartHandshake, Lock, Scale, Timer } from 'lucide-react';
import { PublicLayout } from '../components/layout';
import { Badge, Button, Card } from '../components/ui';

const PILLARS = [
  {
    icon: HeartHandshake,
    title: 'Zero Edible Surplus Left Behind',
    body: 'Large banquet, hostel, and hotel surpluses often overwhelm a single shelter. MealRelay enables multi-NGO partial claims so big batches split cleanly across nearby shelters.',
  },
  {
    icon: Timer,
    title: 'Time-Critical Food Safety',
    body: 'Surplus food degrades quickly. Strict UTC expiry cutoffs, 12-hour cooked meal limits, and automated background expiry jobs prevent unsafe pickups.',
  },
  {
    icon: Lock,
    title: 'Verifiable Chain of Custody',
    body: 'Pickup and Delivery OTPs are generated via SecureRandom, stored strictly as salted BCrypt hashes, expire automatically, and lock after 5 failed guesses.',
  },
  {
    icon: Scale,
    title: 'Full Audit Accountability',
    body: 'Every approval, claim, assignment, and delivery transition appends an immutable entry in workflow_audit_logs so partner organizations trust every handoff.',
  },
];

export function AboutPage() {
  return (
    <PublicLayout>
      <section className="px-5 py-12 sm:px-10 sm:py-16">
        <div className="mx-auto max-w-4xl space-y-10">
          <div className="text-center">
            <Badge tone="blue" className="mb-4">
              About MealRelay
            </Badge>
            <h1 className="text-3xl font-bold tracking-tight text-ink sm:text-4xl">
              Reliable infrastructure for
              <span className="block text-ink-muted">community food surplus rescue</span>
            </h1>
            <p className="mx-auto mt-3 max-w-2xl text-sm leading-relaxed text-ink-secondary">
              MealRelay replaces ad-hoc phone calls and spreadsheets with a structured modular platform built in
              Java 21, Spring Boot, PostgreSQL, and React.
            </p>
          </div>

          <div className="grid gap-4 sm:grid-cols-2">
            {PILLARS.map((pillar) => {
              const Icon = pillar.icon;
              return (
                <Card key={pillar.title} className="space-y-3">
                  <div className="flex h-10 w-10 items-center justify-center rounded-xl bg-subtle text-ink">
                    <Icon className="h-5 w-5" />
                  </div>
                  <h2 className="text-base font-semibold text-ink">{pillar.title}</h2>
                  <p className="text-xs leading-relaxed text-ink-secondary">{pillar.body}</p>
                </Card>
              );
            })}
          </div>

          <Card className="flex flex-wrap items-center justify-between gap-4">
            <div>
              <h3 className="text-base font-semibold text-ink">Explore the MealRelay workflow or sign up</h3>
              <p className="mt-1 text-xs text-ink-muted">
                Read the 6-step handoff sequence or create a Provider, NGO, or Volunteer account.
              </p>
            </div>
            <div className="flex flex-wrap gap-2.5">
              <Link to="/how-it-works">
                <Button variant="secondary" size="md">
                  How it works
                </Button>
              </Link>
              <Link to="/register">
                <Button variant="obsidian" size="md" iconRight={<ArrowRight className="h-4 w-4" />}>
                  Get started
                </Button>
              </Link>
            </div>
          </Card>
        </div>
      </section>
    </PublicLayout>
  );
}
